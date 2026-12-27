import { authenticateRequest } from "../_shared/auth.ts";
import { createDirectCreatorUpload } from "../_shared/cloudflare.ts";
import { handleCorsPreflight, jsonResponse } from "../_shared/cors.ts";

const VALID_CATEGORIES = new Set(["movie", "series", "episode", "documentary", "short"]);
const VALID_OWNERSHIP = new Set([
  "original_zpw",
  "licensed_exclusive",
  "licensed_non_exclusive",
  "public_domain_cleared",
]);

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
    if (auth.role !== "admin") {
      return jsonResponse(req, 403, { error: "Administrator privileges required for uploads" });
    }

    const body = await req.json();
    const contentId = String(body.contentId ?? "").trim();
    const seasonId = body.seasonId ? String(body.seasonId).trim() : null;
    const episodeId = body.episodeId ? String(body.episodeId).trim() : null;
    const assetCategory = String(body.assetCategory ?? "").trim();
    const filename = String(body.filename ?? "upload.mp4").trim();
    const maxDurationSeconds = Math.min(Math.max(Number(body.maxDurationSeconds ?? 14400), 10), 21600);

    // Part 6: Content Ownership & Distribution Rights enforcement
    const ownershipType = String(body.ownershipType ?? "original_zpw").trim();
    const rightsHolder = String(body.rightsHolder ?? "").trim();
    const rightsVerified = body.rightsVerified === true;

    if (!contentId || !VALID_CATEGORIES.has(assetCategory)) {
      return jsonResponse(req, 400, { error: "Valid contentId and assetCategory are required" });
    }
    if (!VALID_OWNERSHIP.has(ownershipType) || !rightsHolder || !rightsVerified) {
      return jsonResponse(req, 403, {
        error: "Content ownership and streaming distribution rights must be verified before upload",
      });
    }

    const cfUpload = await createDirectCreatorUpload({
      maxDurationSeconds,
      creatorUserId: auth.user.id,
      requireSignedURLs: true,
      meta: {
        contentId,
        assetCategory,
        ownershipType,
        rightsHolder,
        filename,
      },
    });

    const { data: asset, error: assetErr } = await auth.adminClient
      .from("video_assets")
      .insert({
        content_id: contentId,
        season_id: seasonId,
        episode_id: episodeId,
        asset_category: assetCategory,
        cloudflare_uid: cfUpload.uid,
        status: "pending_upload",
        requires_signed_tokens: true,
        ownership_type: ownershipType,
        rights_holder: rightsHolder,
        rights_verified: true,
        created_by: auth.user.id,
      })
      .select("id")
      .single();

    if (assetErr || !asset) {
      return jsonResponse(req, 500, { error: "Failed to persist video asset record" });
    }

    const expiresAt = new Date(Date.now() + 30 * 60 * 1000).toISOString();
    await auth.adminClient.from("video_uploads").insert({
      video_asset_id: asset.id,
      uploaded_by: auth.user.id,
      cloudflare_uid: cfUpload.uid,
      expected_filename: filename,
      max_duration_seconds: maxDurationSeconds,
      rights_attested: true,
      upload_expires_at: expiresAt,
      state: "url_issued",
    });

    await auth.adminClient.from("video_processing_status").insert({
      video_asset_id: asset.id,
      state: "pending_upload",
      pct_complete: 0,
      ready_to_stream: false,
    });

    await auth.adminClient.from("video_access_permissions").insert({
      video_asset_id: asset.id,
      visibility: "authenticated",
      allowed_roles: ["viewer", "admin"],
      requires_signed_playback: true,
    });

    return jsonResponse(req, 200, {
      videoAssetId: asset.id,
      cloudflareUid: cfUpload.uid,
      uploadUrl: cfUpload.uploadURL,
      expiresAt,
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Upload initialization error";
    return jsonResponse(req, 500, { error: message });
  }
});
