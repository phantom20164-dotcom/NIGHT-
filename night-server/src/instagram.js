// Official Instagram API (Instagram Login)
// Sirf Professional (Business/Creator) account ke liye.

const GRAPH = "https://graph.instagram.com/v21.0";

async function ig(path, {
  method = "GET",
  params = {}
} = {}) {
  const token = process.env.INSTAGRAM_ACCESS_TOKEN;

  if (!token) {
    throw new Error("INSTAGRAM_NOT_CONFIGURED");
  }

  const url = new URL(`${GRAPH}/${path}`);

  for (const [k, v] of Object.entries(params)) {
    url.searchParams.set(k, String(v));
  }

  url.searchParams.set("access_token", token);

  const r = await fetch(url, {
    method,
    signal: AbortSignal.timeout(30000)
  });

  const d = await r.json().catch(() => ({}));

  if (!r.ok) {
    throw new Error(d?.error?.message || "instagram_error");
  }

  return d;
}

export const profile = () =>
  ig("me", {
    params: {
      fields: "id,username,account_type,media_count,followers_count,follows_count"
    }
  });

export const recentPosts = async () => {
  const d = await ig("me/media", {
    params: {
      fields: "id,caption,media_type,permalink,timestamp,like_count,comments_count",
      limit: 8
    }
  });

  return d.data || [];
};

export const postComments = async mediaId => {
  const d = await ig(`${mediaId}/comments`, {
    params: {
      fields: "id,text,username,timestamp",
      limit: 15
    }
  });

  return d.data || [];
};

export const replyToComment = (commentId, message) =>
  ig(`${commentId}/replies`, {
    method: "POST",
    params: { message }
  });

export async function publishPhoto(imageUrl, caption) {
  const c = await ig("me/media", {
    method: "POST",
    params: {
      image_url: imageUrl,
      caption
    }
  });

  return ig("me/media_publish", {
    method: "POST",
    params: {
      creation_id: c.id
    }
  });
}
