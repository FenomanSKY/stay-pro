// [Diubah oleh Gemini - 2026-12-07] Unit test detector URL, domain distraksi kustom, debounce 650 ms, & antrean offline Extension Stay Pro
import test from "node:test";
import assert from "node:assert/strict";
import {
  detectPlatformFromUrl,
  extractVideoKey,
  matchCustomBlockedDomain,
  mergeOfflineQueue,
  normalizeDomain,
  ScrollDebouncer,
  shouldBlockPage,
} from "../src/detector.mjs";

test("detectPlatformFromUrl membedakan Shorts/Reels/TikTok (termasuk m.tiktok & root tiktok) dari halaman reguler", () => {
  assert.equal(detectPlatformFromUrl("https://www.youtube.com/shorts/abc123XYZ"), "yt_shorts");
  assert.equal(detectPlatformFromUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ"), null);
  assert.equal(detectPlatformFromUrl("https://www.youtube.com/"), null);

  assert.equal(detectPlatformFromUrl("https://www.instagram.com/reels/Cu8xyz123/"), "ig_reels");
  assert.equal(detectPlatformFromUrl("https://www.instagram.com/reel/Cu8xyz123/"), "ig_reels");
  assert.equal(detectPlatformFromUrl("https://www.instagram.com/direct/inbox/"), null);

  assert.equal(detectPlatformFromUrl("https://www.tiktok.com/@creator/video/728192"), "tiktok");
  assert.equal(detectPlatformFromUrl("https://tiktok.com/foryou"), "tiktok");
  assert.equal(detectPlatformFromUrl("https://m.tiktok.com/v/728192.html"), "tiktok");
  assert.equal(detectPlatformFromUrl("https://www.tiktok.com/login"), null);
});

test("ScrollDebouncer menghitung per video unik dan mengabaikan scroll bolak-balik ke video lama", () => {
  const deb = new ScrollDebouncer(650);
  // Video pertama yang terbuka saat masuk feed ditandai dilihat tanpa menambah scroll
  assert.equal(deb.evaluate("tt:7001", 1000, "2026-12-06"), "initial_seen");
  // Video baru #2 -> terhitung (+1)
  assert.equal(deb.evaluate("tt:7002", 2000, "2026-12-06"), "counted");
  // Video baru #3 terlalu cepat (< 650ms) -> cooldown
  assert.equal(deb.evaluate("tt:7003", 2300, "2026-12-06"), "cooldown");
  // Video baru #3 setelah cooldown -> terhitung (+1)
  assert.equal(deb.evaluate("tt:7003", 2800, "2026-12-06"), "counted");
  // Bolak-balik scroll ke atas ke video #2 dan #1 -> TIDAK dihitung!
  assert.equal(deb.evaluate("tt:7002", 4000, "2026-12-06"), "duplicate_video");
  assert.equal(deb.evaluate("tt:7001", 5000, "2026-12-06"), "duplicate_video");
  // Scroll turun lagi melewati #2 dan #3 -> tetap TIDAK dihitung!
  assert.equal(deb.evaluate("tt:7002", 6000, "2026-12-06"), "duplicate_video");
  assert.equal(deb.evaluate("tt:7003", 7000, "2026-12-06"), "duplicate_video");
  // Lanjut ke video baru #4 -> terhitung (+1)
  assert.equal(deb.evaluate("tt:7004", 8000, "2026-12-06"), "counted");
  assert.equal(deb.seenCount(), 4);

  // Ganti hari -> daftar video unik reset
  assert.equal(deb.evaluate("tt:7001", 9000, "2026-12-07"), "initial_seen");
  assert.equal(deb.evaluate("tt:7002", 10000, "2026-12-07"), "counted");
});

test("extractVideoKey mengekstrak ID video TikTok yang stabil dari URL meski query berubah", () => {
  assert.equal(
    extractVideoKey("https://www.tiktok.com/@user123/video/7412345678901234567?is_from_webapp=1"),
    "tt:7412345678901234567"
  );
  assert.equal(
    extractVideoKey("https://www.tiktok.com/@user123/video/7412345678901234567?sender_device=pc"),
    "tt:7412345678901234567"
  );
  assert.equal(
    extractVideoKey("https://www.tiktok.com/", "dom:creatorA|caption-lucu"),
    "tt:dom:creatorA|caption-lucu"
  );
});

test("mergeOfflineQueue menggabungkan bucket platform + jam yang sama tanpa duplikasi", () => {
  let q = [];
  q = mergeOfflineQueue(q, {
    platform: "yt_shorts",
    bucket_hour: "2026-12-06T03:00:00Z",
    delta_scroll: 1,
    delta_sec: 12,
  });
  q = mergeOfflineQueue(q, {
    platform: "yt_shorts",
    bucket_hour: "2026-12-06T03:00:00Z",
    delta_scroll: 2,
    delta_sec: 18,
  });
  q = mergeOfflineQueue(q, {
    platform: "tiktok",
    bucket_hour: "2026-12-06T03:00:00Z",
    delta_scroll: 1,
    delta_sec: 9,
  });
  assert.equal(q.length, 2);
  assert.equal(q[0].delta_scroll, 3);
  assert.equal(q[0].delta_sec, 30);
  assert.equal(extractVideoKey("https://www.youtube.com/shorts/xyz99"), "yt:xyz99");
});

test("normalizeDomain & matchCustomBlockedDomain membersihkan URL dan cocok dengan subdomain", () => {
  assert.equal(normalizeDomain("https://www.Reddit.com/r/all?sort=top"), "reddit.com");
  assert.equal(normalizeDomain("  X.COM/home "), "x.com");
  assert.equal(normalizeDomain("localhost:3000"), null);
  assert.equal(normalizeDomain("tidak valid"), null);

  const blocked = ["x.com", "reddit.com", "twitch.tv"];
  assert.equal(matchCustomBlockedDomain("https://old.reddit.com/r/programming", blocked), "reddit.com");
  assert.equal(matchCustomBlockedDomain("https://x.com/explore", blocked), "x.com");
  assert.equal(matchCustomBlockedDomain("https://notx.com/feed", blocked), null);
  assert.equal(matchCustomBlockedDomain("https://docs.github.com/en", blocked), null);
});

test("shouldBlockPage memblokir situs distraksi kustom saat Focus Mode atau kuota habis saja", () => {
  const custom = ["x.com", "reddit.com"];
  // Belum fokus & belum blocked -> situs kustom dibiarkan normal
  assert.deepEqual(
    shouldBlockPage(null, "https://x.com/home", {
      focus_mode_active: false,
      alert_level: "none",
      custom_blocked_domains: custom,
    }),
    { blocked: false, reason: null, matchedDomain: null }
  );
  // Focus Mode aktif -> x.com langsung diblokir
  assert.deepEqual(
    shouldBlockPage(null, "https://www.x.com/home", {
      focus_mode_active: true,
      alert_level: "blocked",
      custom_blocked_domains: custom,
    }),
    { blocked: true, reason: "custom_focus", matchedDomain: "x.com" }
  );
  // Kuota harian habis -> old.reddit.com ikut diblokir
  assert.deepEqual(
    shouldBlockPage(null, "https://old.reddit.com/r/indonesiabisa", {
      focus_mode_active: false,
      alert_level: "blocked",
      custom_blocked_domains: custom,
    }),
    { blocked: true, reason: "custom_limit", matchedDomain: "reddit.com" }
  );
  // Platform short-form saat kuota habis -> alasan feed_limit
  assert.deepEqual(
    shouldBlockPage("tiktok", "https://www.tiktok.com/foryou", {
      focus_mode_active: false,
      alert_level: "blocked",
      custom_blocked_domains: custom,
    }),
    { blocked: true, reason: "feed_limit", matchedDomain: null }
  );
});
