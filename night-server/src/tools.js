import * as G from "./google.js";
import * as IG from "./instagram.js";

const S = description => ({ type: "string", description });
const fn = (name, description, properties = {}, required = []) => ({
  type: "function",
  function: {
    name,
    description,
    parameters: {
      type: "object",
      properties,
      required,
      additionalProperties: false
    }
  }
});

const text = (v, max = 1000) => String(v || "").trim().slice(0, max);
const id = v => {
  const value = text(v, 200);
  if (!/^[\w.-]+$/.test(value)) throw new Error("invalid_id");
  return value;
};

const REG = {
  youtube_search: {
    kind: "read",
    def: fn("youtube_search", "YouTube par video khojo.", { query: S("search query") }, ["query"]),
    run: async a => G.ytPublicSearch(text(a.query, 200))
  },

  youtube_my_channel: {
    kind: "read",
    def: fn("youtube_my_channel", "Owner ke YouTube channel ki jaankari."),
    run: () => G.yt("channels", {
      query: { part: "snippet,statistics", mine: true }
    })
  },

  youtube_my_videos: {
    kind: "read",
    def: fn("youtube_my_videos", "Owner ke recent uploaded videos."),
    run: async () => {
      const c = await G.yt("channels", {
        query: { part: "contentDetails", mine: true }
      });
      const playlist = c.items?.[0]?.contentDetails?.relatedPlaylists?.uploads;
      if (!playlist) return [];
      const d = await G.yt("playlistItems", {
        query: { part: "snippet", playlistId: playlist, maxResults: 10 }
      });
      return d.items || [];
    }
  },

  youtube_video_comments: {
    kind: "read",
    def: fn("youtube_video_comments", "YouTube video ke comments.", {
      video_id: S("video id")
    }, ["video_id"]),
    run: a => G.yt("commentThreads", {
      query: {
        part: "snippet",
        videoId: id(a.video_id),
        maxResults: 15
      }
    })
  },

  instagram_profile: {
    kind: "read",
    def: fn("instagram_profile", "Owner ke Instagram account ki jaankari aur followers."),
    run: () => IG.profile()
  },

  instagram_recent_posts: {
    kind: "read",
    def: fn("instagram_recent_posts", "Owner ke taaza Instagram posts, likes aur comments count ke saath."),
    run: () => IG.recentPosts()
  },

  instagram_post_comments: {
    kind: "read",
    def: fn("instagram_post_comments", "Kisi Instagram post ke comments.", {
      media_id: S("post ka media id")
    }, ["media_id"]),
    run: a => IG.postComments(id(a.media_id))
  },

  youtube_comment: {
    kind: "server_write",
    def: fn("youtube_comment", "Kisi YouTube video par comment likho.", {
      video_id: S("video id"),
      text: S("comment ka text")
    }, ["video_id", "text"]),
    run: async a => {
      await G.yt("commentThreads", {
        method: "POST",
        query: { part: "snippet" },
        body: {
          snippet: {
            videoId: id(a.video_id),
            topLevelComment: {
              snippet: { textOriginal: text(a.text, 1000) }
            }
          }
        }
      });
      return { ok: true, summary: "YouTube comment post ho gaya." };
    }
  },

  youtube_reply_comment: {
    kind: "server_write",
    def: fn("youtube_reply_comment", "YouTube comment ka jawab do.", {
      comment_id: S("comment id"),
      text: S("jawab")
    }, ["comment_id", "text"]),
    run: async a => {
      await G.yt("comments", {
        method: "POST",
        query: { part: "snippet" },
        body: {
          snippet: {
            parentId: id(a.comment_id),
            textOriginal: text(a.text, 1000)
          }
        }
      });
      return { ok: true, summary: "Comment ka jawab post ho gaya." };
    }
  },

  youtube_like_video: {
    kind: "server_write",
    def: fn("youtube_like_video", "YouTube video ko like karo.", {
      video_id: S("video id")
    }, ["video_id"]),
    run: async a => {
      await G.yt("videos/rate", {
        method: "POST",
        query: { id: id(a.video_id), rating: "like" }
      });
      return { ok: true, summary: "Video like ho gaya." };
    }
  },

  instagram_reply_comment: {
    kind: "server_write",
    def: fn("instagram_reply_comment", "Instagram comment ka jawab do.", {
      comment_id: S("comment id"),
      message: S("jawab")
    }, ["comment_id", "message"]),
    run: async a => {
      await IG.replyToComment(id(a.comment_id), text(a.message, 2000));
      return { ok: true, summary: "Instagram par jawab post ho gaya." };
    }
  },

  instagram_publish_photo: {
    kind: "server_write",
    def: fn("instagram_publish_photo", "Instagram par photo post karo (photo ka public https link chahiye).", {
      image_url: S("public https image URL"),
      caption: S("caption")
    }, ["image_url", "caption"]),
    run: async a => {
      const url = text(a.image_url, 1000);
      if (!/^https:\/\//i.test(url)) {
        throw new Error("image_url_must_be_https");
      }
      await IG.publishPhoto(url, text(a.caption, 2000));
      return { ok: true, summary: "Instagram par photo post ho gayi." };
    }
  },

  open_app: {
    kind: "device",
    def: fn("open_app", "Phone me koi app kholo.", {
      app_name: S("app ka naam, jaise YouTube, WhatsApp")
    }, ["app_name"])
  },

  call_contact: {
    kind: "device",
    def: fn("call_contact", "Kisi contact ya number ko call lagao.", {
      name_or_number: S("contact ka naam ya phone number")
    }, ["name_or_number"])
  },

  send_whatsapp: {
    kind: "device",
    def: fn("send_whatsapp", "WhatsApp me message taiyar karo; user khud bhejta hai.", {
      to: S("contact naam ya number (khali ho to chooser khulega)"),
      message: S("message")
    }, ["message"])
  },

  send_sms: {
    kind: "device",
    def: fn("send_sms", "SMS taiyar karo; user khud bhejta hai.", {
      to: S("contact naam ya number"),
      message: S("message")
    }, ["to", "message"])
  },

  open_youtube: {
    kind: "device",
    def: fn("open_youtube", "YouTube app me khoj kholo.", {
      query: S("khoj")
    }, ["query"])
  },

  set_alarm: {
    kind: "device",
    def: fn("set_alarm", "Phone me alarm lagao.", {
      hour: { type: "integer", description: "0-23" },
      minute: { type: "integer", description: "0-59" },
      label: S("alarm ka naam")
    }, ["hour", "minute"])
  }
};

export const TOOL_DEFS = Object.values(REG).map(t => t.def);
export const getTool = name => (Object.hasOwn(REG, name) ? REG[name] : null);
