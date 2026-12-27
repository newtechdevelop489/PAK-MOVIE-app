import { authenticateRequest, createServiceClient } from "../_shared/auth.ts";
import {
  fetchCloudflareVideoDetails,
  verifyCloudflareWebhookSignature,
} from "../_shared/cloudflare.ts";
import { handleCorsPreflight, jsonResponse } from "../_shared/cors.ts";

Deno.serve(async (req: Request) => {
  const preflight = handleCorsPreflight(req);
  if (preflight) return preflight;

  if (req.method !== "POST") {
    return jsonResponse(req, 405, { error: "Method not allowed" });
  }

  try {
    const rawBody = await req.text();
    const signature = req.headers.get("webhook-signature");

    let uid = "";
    let service = createServiceClient();

    if (signature) {
      const valid = await verifyCloudflareWebhookSignature(rawBody, signature);
      if (!valid) {
        return jsonResponse(req, 401, { error: "Invalid Cloudflare webhook signature" });
      }
      const parsed = JSON.parse(rawBody);
      uid = String(parsed.uid ?? "").trim();
    } else {
      const auth = await authenticateRequest(req);
      if (!auth || auth.role !== "admin") {
        return jsonResponse(req, 403, { error: "Administrator or signed webhook required" });
      }
      service = auth.adminClient;
      const parsed = JSON.parse(rawBody);
      uid = String(parsed.cloudflareUid ?? "").trim();
    }

    if (!uid) {
      return jsonResponse(req, 400, { error: "cloudflareUid is required" });
    }

    const details = await fetchCloudflareVideoDetails(uid);
    const cfState = details.status?.state ?? "queued";
    const pct = Number(details.status?.pctComplete ?? (details.readyToStream ? 100 : 0));

    const mappedAssetStatus = details.readyToStream
      ? "ready"
      : cfState === "error"
      ? "error"
      : cfState === "inprogress"
      ? "encoding"
      : "queued";

    const { data: asset } = await service
      .from("video_assets")
      .update({
        status: mappedAssetStatus,
        hls_manifest_url: details.playback?.hls ?? null,
        dash_manifest_url: details.playback?.dash ?? null,
        thumbnail_url: details.thumbnail ?? null,
        preview_gif_url: details.preview ?? null,
        duration_seconds: details.duration ?? 0,
        updated_at: new Date().toISOString(),
      })
      .eq("cloudflare_uid", uid)
      .select("id")
      .maybeSingle();

    if (!asset) {
      return jsonResponse(req, 404, { error: "Matching video_assets record not found" });
    }

    await service
      .from("video_uploads")
      .update({ state: details.readyToStream ? "uploaded" : "uploading", updated_at: new Date().toISOString() })
      .eq("video_asset_id", asset.id);

    await service.from("video_processing_status").upsert(
      {
        video_asset_id: asset.id,
        state: details.readyToStream ? "ready" : cfState === "error" ? "error" : "inprogress",
        pct_complete: pct,
        ready_to_stream: details.readyToStream,
        error_code: details.status?.errorReasonCode ?? null,
        error_reason: details.status?.errorReasonText ?? null,
        last_webhook_at: new Date().toISOString(),
        updated_at: new Date().toISOString(),
      },
      { onConflict: "video_asset_id" },
    );

    await service.from("video_metadata").upsert(
      {
        video_asset_id: asset.id,
        input_width: details.input?.width ?? null,
        input_height: details.input?.height ?? null,
        raw_provider_payload: details,
        updated_at: new Date().toISOString(),
      },
      { onConflict: "video_asset_id" },
    );

    return jsonResponse(req, 200, {
      videoAssetId: asset.id,
      status: mappedAssetStatus,
      readyToStream: details.readyToStream,
      pctComplete: pct,
    });
  } catch (err) {
    const message = err instanceof Error ? err.message : "Metadata synchronization error";
    return jsonResponse(req, 500, { error: message });
  }
});
