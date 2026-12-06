// [Diubah oleh Gemini - 2026-12-06] Unit test detector URL, debounce 650 ms, & antrean offline Extension Stay Pro
import test from "node:test";
import assert from "node:assert/strict";
import {
  detectPlatformFromUrl,
  extractVideoKey,
  mergeOfflineQueue,
  ScrollDebouncer,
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
