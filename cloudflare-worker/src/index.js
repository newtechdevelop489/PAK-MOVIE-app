/**
 * ZindaPakWatch Supplementary Free-Tier Cloud Layer (Cloudflare Workers).
 *
 * Strictly lightweight, stateless, zero-database, zero-cost edge helper.
 * Primary source of truth remains Firebase (gen-lang-client-0787676577).
 * Do NOT use this worker for video transcoding, large file streaming, or storing secrets.
 */
const CORS_HEADERS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Methods": "GET, HEAD, OPTIONS",
  "Access-Control-Allow-Headers": "Content-Type",
  "Content-Type": "application/json; charset=utf-8",
  "Cache-Control": "no-store"
};

export default {
  async fetch(request, env) {
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }

    const url = new URL(request.url);
    const path = url.pathname.replace(/\/+$/, "") || "/";
    const colo = request.cf?.colo || "GLOBAL";
    const country = request.cf?.country || "XX";
    const nowIso = new Date().toISOString();

    if (request.method !== "GET" && request.method !== "HEAD") {
      return new Response(
        JSON.stringify({ ok: false, error: "Method not allowed on free edge helper." }),
        { status: 405, headers: CORS_HEADERS }
      );
    }

    if (path === "/" || path === "/health") {
      return new Response(
        JSON.stringify({
          ok: true,
          service: "zindapakwatch-free-edge",
          status: "operational",
          tier: "cloudflare_workers_free",
          primaryBackend: "firebase",
          edgePop: colo,
          country,
          timestamp: nowIso
        }),
        { status: 200, headers: CORS_HEADERS }
      );
    }

    if (path === "/cluster-status") {
      return new Response(
        JSON.stringify({
          ok: true,
          role: "supplementary_cloud_health",
          edgePop: colo,
          readOnly: true,
          notes: "Lightweight health & coordination layer only; accounts and media remain on primary backend.",
          timestamp: nowIso
        }),
        { status: 200, headers: CORS_HEADERS }
      );
    }

    if (path === "/edge-info") {
      return new Response(
        JSON.stringify({
          ok: true,
          colo,
          country,
          timestamp: nowIso
        }),
        { status: 200, headers: CORS_HEADERS }
      );
    }

    return new Response(
      JSON.stringify({ ok: false, error: "Not found", path }),
      { status: 404, headers: CORS_HEADERS }
    );
  }
};
