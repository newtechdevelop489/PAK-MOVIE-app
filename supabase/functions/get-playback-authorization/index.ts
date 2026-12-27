import { authenticateRequest, createServiceClient } from "../_shared/auth.ts";
import { issueCloudflarePlaybackToken } from "../_shared/cloudflare.ts";
import { handleCorsPreflight, jsonResponse } from "../_shared/cors.ts";

const AGE_RANK: Record<string, number> = {
  "G": 1,
  "PG": 2,
  "TV-PG": 2,
  "PG-13": 3,
  "TV-14": 3,
  "16+": 4,
  "18+": 5,
  "TV-MA": 5,
};

function isAllowedForProfile(
  contentAgeRating: string | null | undefined,
  isKidsSafe: boolean | null | undefined,
  profile: { is_kids?: boolean; max_age_rating?: string } | null,
): boolean {
  if (!profile) return true;
  if (profile.is_kids) {
    if (isKidsSafe === true) return true;
    const contentRank = AGE_RANK[contentAgeRating ?? "PG-13"] ?? 3;
    return contentRank <= AGE_RANK["TV-PG"];
  }
  const contentRank = AGE_RANK[contentAgeRating ?? "PG-13"] ?? 3;
  const maxRank = AGE_RANK[profile.max_age_rating ?? "TV-MA"] ?? 5;
  return contentRank <= maxRank;
}

Deno.serve(async (req: Request) => {
  const preflight = handleCorsPreflight(req);
  if (preflight) return preflight;

  if (req.method !== "POST") {
    return jsonResponse(req, 405, { error: "Method not allowed" });
  }

  try {
    const body = await req.json();
    const videoAssetId = String(body.videoAssetId ?? "").trim();
    const viewingProfileId = body.viewingProfileId ? String(body.viewingProfileId).trim() : null;
    if (!videoAssetId) {
      return jsonResponse(req, 400, { error: "videoAssetId is required" });
    }

    const auth = await authenticateRequest(req);
    const service = auth?.adminClient ?? createServiceClient();

    // Validate viewing profile ownership & age restrictions if viewingProfileId is provided
    let activeProfile: { id: string; user_id: string; is_kids: boolean; max_age_rating: string } | null = null;
    if (viewingProfileId) {
      if (!auth) {
        return jsonResponse(req, 401, { error: "Authentication required for profile playback" });
      }
      const { data: prof, error: profErr } = await service
        .from("viewing_profiles")
        .select("id, user_id, is_kids, max_age_rating")
        .eq("id", viewingProfileId)
        .maybeSingle();
      if (profErr || !prof || prof.user_id !== auth.user.id) {
        return jsonResponse(req, 403, { error: "Invalid or unauthorized viewing profile" });
      }
      activeProfile = prof;
    }

    const { data: asset, error: assetErr } = await service
      .from("video_assets")
      .select(`
        id,
        content_id,
        season_id,
        episode_id,
        cloudflare_uid,
        status,
        hls_manifest_url,
        thumbnail_url,
        duration_seconds,
        requires_signed_tokens,
        rights_verified,
        intro_start_seconds,
        intro_end_seconds,
        credits_start_seconds,
        age_rating,
        is_kids_safe,
        content:content_id (id, title, category, age_rating, is_published, rights_verified),
        episode:episode_id (id, season_id, episode_number, title, duration_seconds, intro_start_seconds, intro_end_seconds, credits_start_seconds),
        video_access_permissions (visibility, allowed_roles, requires_signed_playback)
      `)
      .eq("id", videoAssetId)
      .maybeSingle();

    if (assetErr || !asset) {
      return jsonResponse(req, 404, { error: "Video asset not found" });
    }

    const perms = Array.isArray(asset.video_access_permissions)
      ? asset.video_access_permissions[0]
      : asset.video_access_permissions;
    const visibility = perms?.visibility ?? "authenticated";
    const contentRecord = Array.isArray(asset.content) ? asset.content[0] : asset.content;
    const episodeRecord = Array.isArray(asset.episode) ? asset.episode[0] : asset.episode;

    const isAdmin = auth?.role === "admin";
    if (!isAdmin) {
      if (
        asset.status !== "ready" ||
        !asset.rights_verified ||
        !contentRecord?.is_published ||
        !contentRecord?.rights_verified
      ) {
        return jsonResponse(req, 403, { error: "Video is not cleared for public playback" });
      }
      if (visibility === "admin_only" || visibility === "restricted") {
        return jsonResponse(req, 403, { error: "Restricted access" });
      }
      if (visibility === "authenticated" && !auth) {
        return jsonResponse(req, 401, { error: "Sign-in required to play this title" });
      }
      const effectiveRating = contentRecord?.age_rating ?? asset.age_rating;
      if (!isAllowedForProfile(effectiveRating, asset.is_kids_safe, activeProfile)) {
        return jsonResponse(req, 403, {
          error: `Restricted by viewing profile maturity setting (${effectiveRating})`,
        });
      }
    }

    const subdomain = Deno.env.get("CLOUDFLARE_STREAM_CUSTOMER_SUBDOMAIN") ?? "videodelivery.net";
    const useSignedToken = Boolean(asset.requires_signed_tokens || perms?.requires_signed_playback);

    let hlsUrl = asset.hls_manifest_url as string | null;
    let playbackToken: string | null = null;

    if (useSignedToken) {
      playbackToken = await issueCloudflarePlaybackToken(asset.cloudflare_uid, 3600);
      hlsUrl = `https://${subdomain}/${playbackToken}/manifest/video.m3u8`;
    } else if (!hlsUrl) {
      hlsUrl = `https://${subdomain}/${asset.cloudflare_uid}/manifest/video.m3u8`;
    }

    const resumeQuery = auth
      ? (() => {
          let q = service
            .from("playback_sessions")
            .select("position_seconds, progress_ratio, selected_subtitle_lang, selected_audio_lang")
            .eq("user_id", auth.user.id)
            .eq("video_asset_id", videoAssetId);
          q = viewingProfileId ? q.eq("viewing_profile_id", viewingProfileId) : q.is("viewing_profile_id", null);
          return q.maybeSingle();
        })()
      : Promise.resolve({ data: null });

    const seriesEpisodesQuery = contentRecord?.category === "series"
      ? service
          .from("episodes")
          .select(`
            id,
            season_id,
            episode_number,
            title,
            duration_seconds,
            intro_start_seconds,
            intro_end_seconds,
            credits_start_seconds,
            seasons!inner(season_number, title),
            video_assets!inner(id, status)
          `)
          .eq("content_id", asset.content_id)
          .eq("is_published", true)
          .order("episode_number", { ascending: true })
      : Promise.resolve({ data: [] });

    const [{ data: subtitles }, { data: audioTracks }, { data: session }, { data: seriesEpisodes }] =
      await Promise.all([
        service
          .from("subtitles")
          .select("id, language_code, label, vtt_url, is_default")
          .eq("video_asset_id", videoAssetId),
        service
          .from("audio_tracks")
          .select("id, language_code, label, codec, channels, is_default")
          .eq("video_asset_id", videoAssetId),
        resumeQuery,
        seriesEpisodesQuery,
      ]);

    const introStart = episodeRecord?.intro_start_seconds ?? asset.intro_start_seconds ?? null;
    const introEnd = episodeRecord?.intro_end_seconds ?? asset.intro_end_seconds ?? null;
    const creditsStart = episodeRecord?.credits_start_seconds ?? asset.credits_start_seconds ?? null;

    const skipSegments =
      introStart !== null || creditsStart !== null
        ? {
            introStartSeconds: introStart,
            introEndSeconds: introEnd,
            creditsStartSeconds: creditsStart,
          }
        : null;

    return jsonResponse(req, 200, {
      videoAssetId: asset.id,
      hlsManifestUrl: hlsUrl,
      playbackTokenExpiresInSeconds: playbackToken ? 3600 : null,
      thumbnailUrl: asset.thumbnail_url,
      durationSeconds: asset.duration_seconds,
      ageRating: contentRecord?.age_rating ?? asset.age_rating ?? "PG-13",
      skipSegments,
      subtitles: subtitles ?? [],
      audioTracks: audioTracks ?? [],
      resumeSession: session ?? null,
      seriesEpisodes: seriesEpisodes ?? [],
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Playback authorization error";
    return jsonResponse(req, 500, { error: message });
  }
});
