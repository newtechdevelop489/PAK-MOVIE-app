import { authenticateRequest } from "../_shared/auth.ts";
import { handleCorsPreflight, jsonResponse } from "../_shared/cors.ts";

Deno.serve(async (req: Request) => {
  const preflight = handleCorsPreflight(req);
  if (preflight) return preflight;

  if (req.method !== "POST") {
    return jsonResponse(req, 405, { error: "Method not allowed" });
  }

  try {
    const auth = await authenticateRequest(req);
    if (!auth) {
      return jsonResponse(req, 401, { error: "Authentication required" });
    }

    const body = await req.json();
    const videoAssetId = String(body.videoAssetId ?? "").trim();
    const contentId = String(body.contentId ?? "").trim();
    const viewingProfileId = body.viewingProfileId ? String(body.viewingProfileId).trim() : null;
    const episodeId = body.episodeId ? String(body.episodeId).trim() : null;
    const positionSeconds = Math.max(0, Number(body.positionSeconds ?? 0));
    const durationSeconds = Math.max(0, Number(body.durationSeconds ?? 0));
    const devicePlatform = String(body.devicePlatform ?? "android").slice(0, 32);
    const selectedSubtitleLang = body.selectedSubtitleLang ? String(body.selectedSubtitleLang) : null;
    const selectedAudioLang = body.selectedAudioLang ? String(body.selectedAudioLang) : null;

    if (!videoAssetId || !contentId) {
      return jsonResponse(req, 400, { error: "videoAssetId and contentId are required" });
    }

    if (viewingProfileId) {
      const { data: prof } = await auth.adminClient
        .from("viewing_profiles")
        .select("id, user_id")
        .eq("id", viewingProfileId)
        .maybeSingle();
      if (!prof || prof.user_id !== auth.user.id) {
        return jsonResponse(req, 403, { error: "Invalid viewing profile for progress sync" });
      }
    }

    const progressRatio = durationSeconds > 0
      ? Math.min(1, Math.max(0, positionSeconds / durationSeconds))
      : 0;
    const completed = progressRatio >= 0.92;
    const nowIso = new Date().toISOString();

    let existingQuery = auth.adminClient
      .from("playback_sessions")
      .select("id")
      .eq("user_id", auth.user.id)
      .eq("video_asset_id", videoAssetId);
    existingQuery = viewingProfileId
      ? existingQuery.eq("viewing_profile_id", viewingProfileId)
      : existingQuery.is("viewing_profile_id", null);

    const { data: existing } = await existingQuery.maybeSingle();

    const record = {
      user_id: auth.user.id,
      viewing_profile_id: viewingProfileId,
      video_asset_id: videoAssetId,
      content_id: contentId,
      episode_id: episodeId,
      position_seconds: positionSeconds,
      duration_seconds: durationSeconds,
      progress_ratio: Number(progressRatio.toFixed(4)),
      completed,
      selected_subtitle_lang: selectedSubtitleLang,
      selected_audio_lang: selectedAudioLang,
      device_platform: devicePlatform,
      last_synced_at: nowIso,
    };

    const { error } = existing?.id
      ? await auth.adminClient.from("playback_sessions").update(record).eq("id", existing.id)
      : await auth.adminClient.from("playback_sessions").insert(record);

    if (error) {
      return jsonResponse(req, 500, { error: "Failed to persist playback session" });
    }

    return jsonResponse(req, 200, {
      synced: true,
      viewingProfileId,
      progressRatio: Number(progressRatio.toFixed(4)),
      completed,
      lastWatchedAt: nowIso,
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Progress sync error";
    return jsonResponse(req, 500, { error: message });
  }
});
