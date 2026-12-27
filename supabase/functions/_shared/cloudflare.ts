export interface CloudflareDirectUploadRequest {
  maxDurationSeconds: number;
  creatorUserId: string;
  requireSignedURLs: boolean;
  meta: Record<string, string>;
}

export interface CloudflareDirectUploadResponse {
  uid: string;
  uploadURL: string;
}

export interface CloudflareVideoDetails {
  uid: string;
  readyToStream: boolean;
  status: {
    state: string;
    pctComplete?: string;
    errorReasonCode?: string;
    errorReasonText?: string;
  };
  duration?: number;
  thumbnail?: string;
  preview?: string;
  playback?: {
    hls?: string;
    dash?: string;
  };
  input?: {
    width?: number;
    height?: number;
  };
  meta?: Record<string, unknown>;
}

function getCloudflareCredentials() {
  const accountId = Deno.env.get("CLOUDFLARE_ACCOUNT_ID");
  const apiToken = Deno.env.get("CLOUDFLARE_API_TOKEN");
  if (!accountId || !apiToken) {
    throw new Error("Cloudflare credentials missing: CLOUDFLARE_ACCOUNT_ID or CLOUDFLARE_API_TOKEN");
  }
  return { accountId, apiToken };
}

export async function createDirectCreatorUpload(
  payload: CloudflareDirectUploadRequest,
): Promise<CloudflareDirectUploadResponse> {
  const { accountId, apiToken } = getCloudflareCredentials();

  const response = await fetch(
    `https://api.cloudflare.com/client/v4/accounts/${encodeURIComponent(accountId)}/stream/direct_upload`,
    {
      method: "POST",
      headers: {
        Authorization: `Bearer ${apiToken}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        maxDurationSeconds: payload.maxDurationSeconds,
        creator: payload.creatorUserId,
        requireSignedURLs: payload.requireSignedURLs,
        thumbnailTimestampPct: 0.25,
        meta: payload.meta,
      }),
    },
  );

  const json = await response.json();
  if (!response.ok || !json.success || !json.result?.uid || !json.result?.uploadURL) {
    throw new Error(`Cloudflare direct_upload failed (${response.status})`);
  }

  return {
    uid: json.result.uid,
    uploadURL: json.result.uploadURL,
  };
}

export async function fetchCloudflareVideoDetails(uid: string): Promise<CloudflareVideoDetails> {
  const { accountId, apiToken } = getCloudflareCredentials();

  const response = await fetch(
    `https://api.cloudflare.com/client/v4/accounts/${encodeURIComponent(accountId)}/stream/${encodeURIComponent(uid)}`,
    {
      method: "GET",
      headers: {
        Authorization: `Bearer ${apiToken}`,
      },
    },
  );

  const json = await response.json();
  if (!response.ok || !json.success || !json.result) {
    throw new Error(`Cloudflare stream fetch failed (${response.status})`);
  }
  return json.result as CloudflareVideoDetails;
}

export async function issueCloudflarePlaybackToken(
  uid: string,
  expiresInSeconds = 3600,
): Promise<string> {
  const { accountId, apiToken } = getCloudflareCredentials();
  const exp = Math.floor(Date.now() / 1000) + expiresInSeconds;

  const response = await fetch(
    `https://api.cloudflare.com/client/v4/accounts/${encodeURIComponent(accountId)}/stream/${encodeURIComponent(uid)}/token`,
    {
      method: "POST",
      headers: {
        Authorization: `Bearer ${apiToken}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        exp,
        downloadable: false,
      }),
    },
  );

  const json = await response.json();
  if (!response.ok || !json.success || !json.result?.token) {
    throw new Error(`Cloudflare signed playback token error (${response.status})`);
  }
  return json.result.token as string;
}

export async function verifyCloudflareWebhookSignature(
  rawBody: string,
  signatureHeader: string | null,
): Promise<boolean> {
  const secret = Deno.env.get("CLOUDFLARE_WEBHOOK_SECRET");
  if (!secret || !signatureHeader) return false;

  const parts = Object.fromEntries(
    signatureHeader.split(",").map((part) => {
      const [k, v] = part.trim().split("=");
      return [k, v];
    }),
  );
  const timestamp = parts["time"];
  const sigHex = parts["sig1"];
  if (!timestamp || !sigHex) return false;

  const key = await crypto.subtle.importKey(
    "raw",
    new TextEncoder().encode(secret),
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"],
  );

  const signedPayload = `${timestamp}.${rawBody}`;
  const mac = await crypto.subtle.sign("HMAC", key, new TextEncoder().encode(signedPayload));
  const computedHex = Array.from(new Uint8Array(mac))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");

  if (computedHex.length !== sigHex.length) return false;
  let diff = 0;
  for (let i = 0; i < computedHex.length; i++) {
    diff |= computedHex.charCodeAt(i) ^ sigHex.charCodeAt(i);
  }
  return diff === 0;
}
