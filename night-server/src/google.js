import crypto from "node:crypto";

const SCOPE = "https://www.googleapis.com/auth/youtube.force-ssl";
let cache = { token: null, exp: 0 };

export async function accessToken() {
  if (cache.token && Date.now() < cache.exp - 60000) {
    return cache.token;
  }

  const {
    GOOGLE_CLIENT_ID: id,
    GOOGLE_CLIENT_SECRET: secret,
    GOOGLE_REFRESH_TOKEN: rt
  } = process.env;

  if (!id || !secret || !rt) {
    throw new Error("GOOGLE_NOT_CONFIGURED");
  }

  const r = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: {
      "Content-Type": "application/x-www-form-urlencoded"
    },
    body: new URLSearchParams({
      client_id: id,
      client_secret: secret,
      refresh_token: rt,
      grant_type: "refresh_token"
    })
  });

  const d = await r.json().catch(() => ({}));

  if (!r.ok) {
    throw new Error(d.error_description || "google_token_error");
  }

  cache = {
    token: d.access_token,
    exp: Date.now() + Number(d.expires_in || 3000) * 1000
  };

  return cache.token;
}

export async function yt(path, {
  method = "GET",
  query = {},
  body
} = {}) {
  const url = new URL(`https://www.googleapis.com/youtube/v3/${path}`);

  for (const [k, v] of Object.entries(query)) {
    url.searchParams.set(k, String(v));
  }

  const r = await fetch(url, {
    method,
    headers: {
      Authorization: `Bearer ${await accessToken()}`,
      ...(body ? { "Content-Type": "application/json" } : {})
    },
    body: body ? JSON.stringify(body) : undefined,
    signal: AbortSignal.timeout(20000)
  });

  if (r.status === 204) return {};

  const d = await r.json().catch(() => ({}));

  if (!r.ok) {
    throw new Error(d?.error?.message || "youtube_error");
  }

  return d;
}

export async function ytPublicSearch(q) {
  const key = process.env.YOUTUBE_API_KEY;

  if (!key) {
    throw new Error("YOUTUBE_NOT_CONFIGURED");
  }

  const url = new URL("https://www.googleapis.com/youtube/v3/search");

  url.search = new URLSearchParams({
    part: "snippet",
    type: "video",
    maxResults: "8",
    q,
    key
  });

  const r = await fetch(url, {
    signal: AbortSignal.timeout(20000)
  });

  const d = await r.json().catch(() => ({}));

  if (!r.ok) {
    throw new Error(d?.error?.message || "youtube_api_error");
  }

  return (d.items || []).map(i => ({
    videoId: i.id?.videoId,
    title: i.snippet?.title,
    channel: i.snippet?.channelTitle,
    url: `https://www.youtube.com/watch?v=${i.id?.videoId}`
  }));
}

const sign = ts =>
  crypto.createHmac("sha256", process.env.APP_TOKEN || "x")
    .update(ts)
    .digest("hex");

export function makeState() {
  const ts = String(Date.now());
  return `${ts}.${sign(ts)}`;
}

export function checkState(s = "") {
  const [ts, sig] = String(s).split(".");
  const issuedAt = Number(ts);

  if (
    !ts ||
    !sig ||
    !Number.isFinite(issuedAt) ||
    issuedAt > Date.now() + 60000 ||
    Date.now() - issuedAt > 10 * 60000
  ) {
    return false;
  }

  const exp = sign(ts);

  return sig.length === exp.length &&
    crypto.timingSafeEqual(Buffer.from(sig), Buffer.from(exp));
}

export function authUrl() {
  const { GOOGLE_CLIENT_ID, GOOGLE_REDIRECT_URI } = process.env;

  if (!GOOGLE_CLIENT_ID || !GOOGLE_REDIRECT_URI) {
    throw new Error("GOOGLE_NOT_CONFIGURED");
  }

  const u = new URL("https://accounts.google.com/o/oauth2/v2/auth");

  u.search = new URLSearchParams({
    client_id: GOOGLE_CLIENT_ID,
    redirect_uri: GOOGLE_REDIRECT_URI,
    response_type: "code",
    scope: SCOPE,
    access_type: "offline",
    prompt: "consent",
    state: makeState()
  });

  return u.toString();
}

export async function exchangeCode(code) {
  const {
    GOOGLE_CLIENT_ID,
    GOOGLE_CLIENT_SECRET,
    GOOGLE_REDIRECT_URI
  } = process.env;

  const r = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: {
      "Content-Type": "application/x-www-form-urlencoded"
    },
    body: new URLSearchParams({
      code,
      client_id: GOOGLE_CLIENT_ID,
      client_secret: GOOGLE_CLIENT_SECRET,
      redirect_uri: GOOGLE_REDIRECT_URI,
      grant_type: "authorization_code"
    })
  });

  const d = await r.json().catch(() => ({}));

  if (!r.ok) {
    throw new Error(d.error_description || "oauth_exchange_failed");
  }

  return d;
}
