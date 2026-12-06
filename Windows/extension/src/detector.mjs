// [Diubah oleh Gemini - 2026-12-06] Modul murni deteksi platform URL, pelacak video unik anti bolak-balik (per hari), & antrean offline Extension MV3

export const SCROLL_DEBOUNCE_MS = 650;
export const MAX_SEEN_VIDEOS_PER_DAY = 500;

/**
 * Mengembalikan platform hanya jika URL berada di feed short-form video
 * (tidak menghitung YouTube reguler atau DM/profil Instagram biasa).
 */
export function detectPlatformFromUrl(rawUrl) {
  try {
    const u = new URL(rawUrl);
    const host = u.hostname.toLowerCase();
    const path = u.pathname.toLowerCase();

    if (host.endsWith("youtube.com")) {
      return path.startsWith("/shorts") ? "yt_shorts" : null;
    }
    if (host === "tiktok.com" || host.endsWith(".tiktok.com")) {
      // Abaikan halaman login/pengaturan/upload non-feed
      if (path.startsWith("/login") || path.startsWith("/upload") || path.startsWith("/settings")) {
        return null;
      }
      return "tiktok";
    }
    if (host.endsWith("instagram.com")) {
      return path.startsWith("/reels") || path.startsWith("/reel/") ? "ig_reels" : null;
    }
    return null;
  } catch {
    return null;
  }
}

export function extractVideoKey(rawUrl, fallbackDomKey = "") {
  try {
    const u = new URL(rawUrl);
    const host = u.hostname.toLowerCase();
    const path = u.pathname;
    if (host.endsWith("youtube.com") && path.startsWith("/shorts/")) {
      const id = path.split("/")[2];
      return id ? `yt:${id}` : fallbackDomKey ? `yt:${fallbackDomKey}` : "";
    }
    if (host.endsWith("instagram.com") && (path.startsWith("/reel/") || path.startsWith("/reels/"))) {
      const seg = path.split("/")[2];
      return seg ? `ig:${seg}` : fallbackDomKey ? `ig:${fallbackDomKey}` : "";
    }
    if (host === "tiktok.com" || host.endsWith(".tiktok.com")) {
      const vidMatch = path.match(/\/(?:video|v)\/(\d+)/i);
      if (vidMatch && vidMatch[1]) {
        return `tt:${vidMatch[1]}`;
      }
      if (fallbackDomKey) {
        return fallbackDomKey.startsWith("tt:") ? fallbackDomKey : `tt:${fallbackDomKey}`;
      }
      return path && path !== "/" ? `tt:${path}` : "";
    }
  } catch {
    // fallback
  }
  return fallbackDomKey;
}

export function toUtcBucketHour(date = new Date()) {
  const d = new Date(date.getTime());
  d.setUTCMinutes(0, 0, 0);
  return d.toISOString().replace(".000Z", "Z");
}

function toLocalDateIso(nowMs) {
  const d = new Date(nowMs);
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, "0");
  const day = String(d.getDate()).padStart(2, "0");
  return `${y}-${m}-${day}`;
}

export class ScrollDebouncer {
  constructor(cooldownMs = SCROLL_DEBOUNCE_MS, maxSeen = MAX_SEEN_VIDEOS_PER_DAY) {
    this.cooldownMs = cooldownMs;
    this.maxSeen = maxSeen;
    this.lastAcceptedAt = 0;
    this.lastVideoKey = "";
    this.activeDateIso = "";
    this.seenVideos = new Set();
  }

  /**
   * Mengevaluasi perpindahan video unik per hari:
   * - "initial_seen": video pertama saat membuka feed (dicatat tanpa menambah hitungan scroll).
   * - "counted": video baru unik & melewati jeda cooldown -> dihitung +1.
   * - "duplicate_video": video sudah pernah dilihat/discroll (bolak-balik) -> TIDAK dihitung (+0).
   * - "cooldown": perpindahan masih di bawah batas jeda 650 ms -> diabaikan.
   * - "empty_key": belum ada identitas video yang valid.
   */
  evaluate(videoKey, nowMs = Date.now(), dateIso = toLocalDateIso(nowMs)) {
    const clean = String(videoKey || "").trim();
    if (!clean) return "empty_key";

    if (dateIso !== this.activeDateIso) {
      this.activeDateIso = dateIso;
      this.seenVideos.clear();
      this.lastAcceptedAt = 0;
      this.lastVideoKey = "";
    }

    if (this.seenVideos.has(clean)) {
      this.lastVideoKey = clean;
      return "duplicate_video";
    }

    if (this.seenVideos.size === 0) {
      this._remember(clean);
      this.lastVideoKey = clean;
      this.lastAcceptedAt = nowMs;
      return "initial_seen";
    }

    if (this.lastAcceptedAt > 0 && nowMs - this.lastAcceptedAt < this.cooldownMs) {
      return "cooldown";
    }

    this._remember(clean);
    this.lastVideoKey = clean;
    this.lastAcceptedAt = nowMs;
    return "counted";
  }

  shouldCount(videoKey, nowMs = Date.now(), dateIso = toLocalDateIso(nowMs)) {
    return this.evaluate(videoKey, nowMs, dateIso) === "counted";
  }

  seenCount() {
    return this.seenVideos.size;
  }

  _remember(key) {
    if (this.seenVideos.size >= this.maxSeen) {
      const oldest = this.seenVideos.values().next().value;
      if (oldest !== undefined) this.seenVideos.delete(oldest);
    }
    this.seenVideos.add(key);
  }
}

export function mergeOfflineQueue(queue, event) {
  const next = Array.isArray(queue) ? queue.map((x) => ({ ...x })) : [];
  const idx = next.findIndex(
    (x) => x.platform === event.platform && x.bucket_hour === event.bucket_hour
  );
  if (idx >= 0) {
    next[idx].delta_scroll += event.delta_scroll;
    next[idx].delta_sec += event.delta_sec;
  } else {
    next.push({
      platform: event.platform,
      bucket_hour: event.bucket_hour,
      delta_scroll: event.delta_scroll,
      delta_sec: event.delta_sec,
    });
  }
  return next;
}
