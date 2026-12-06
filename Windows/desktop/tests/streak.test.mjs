// [Diubah oleh Gemini - 2026-12-06] Unit test Node untuk 7 test vector resmi Streak Freeze/Thaw Stay Pro
import test from "node:test";
import assert from "node:assert/strict";
import { evaluateFlame, transitionStreak } from "../src/streak.ts";

test("Vector 1: streak 0 + abu_gosong tetap 0 (reset)", () => {
  const r = transitionStreak({ streak_count: 0, frozen_days: 0 }, "abu_gosong", 3);
  assert.deepEqual(r, {
    flame_level: "abu_gosong",
    streak_state: "reset",
    streak_count: 0,
    frozen_days: 0,
    mascot_state: "mascot_abu_gosong",
  });
});

test("Vector 2: api_sedang tetap melanjutkan streak normal", () => {
  const r = transitionStreak({ streak_count: 5, frozen_days: 0 }, "api_sedang", 3);
  assert.equal(r.streak_count, 6);
  assert.equal(r.frozen_days, 0);
  assert.equal(r.streak_state, "active");
  assert.equal(r.mascot_state, "mascot_api_sedang");
});

test("Vector 3: abu_gosong saat streak aktif membekukan tanggal (1/3)", () => {
  const r = transitionStreak({ streak_count: 6, frozen_days: 0 }, "abu_gosong", 3);
  assert.equal(r.streak_count, 6);
  assert.equal(r.frozen_days, 1);
  assert.equal(r.streak_state, "frozen");
  assert.equal(r.mascot_state, "mascot_frozen_1");
});

test("Vector 4: berapi_api mencairkan es dan melanjutkan streak", () => {
  const r = transitionStreak({ streak_count: 6, frozen_days: 1 }, "berapi_api", 3);
  assert.equal(r.streak_count, 7);
  assert.equal(r.frozen_days, 0);
  assert.equal(r.streak_state, "thawed");
  assert.equal(r.mascot_state, "mascot_berapi");
});

test("Vector 5: api_sedang tidak mencairkan hari beku (lanjut ke 3/3)", () => {
  const r = transitionStreak({ streak_count: 6, frozen_days: 2 }, "api_sedang", 3);
  assert.equal(r.streak_count, 6);
  assert.equal(r.frozen_days, 3);
  assert.equal(r.streak_state, "frozen");
  assert.equal(r.mascot_state, "mascot_frozen_3");
});

test("Vector 6: berapi_api di hari beku 3/3 menyelamatkan streak", () => {
  const r = transitionStreak({ streak_count: 6, frozen_days: 3 }, "berapi_api", 3);
  assert.equal(r.streak_count, 7);
  assert.equal(r.frozen_days, 0);
  assert.equal(r.streak_state, "thawed");
  assert.equal(r.mascot_state, "mascot_berapi");
});

test("Vector 7: lewat batas 3 hari beku mereset streak ke 0", () => {
  const r = transitionStreak({ streak_count: 6, frozen_days: 3 }, "abu_gosong", 3);
  assert.equal(r.streak_count, 0);
  assert.equal(r.frozen_days, 0);
  assert.equal(r.streak_state, "reset");
  assert.equal(r.mascot_state, "mascot_abu_gosong");
});

test("Evaluasi 3 Level Api sesuai aturan batas scroll & tugas", () => {
  assert.equal(
    evaluateFlame({ total_scroll: 10, daily_scroll_limit: 40, tasks_total: 4, tasks_completed: 4, focus_sessions_completed: 0 }),
    "berapi_api"
  );
  assert.equal(
    evaluateFlame({ total_scroll: 55, daily_scroll_limit: 40, tasks_total: 3, tasks_completed: 1, focus_sessions_completed: 0 }),
    "api_sedang"
  );
  assert.equal(
    evaluateFlame({ total_scroll: 45, daily_scroll_limit: 40, tasks_total: 2, tasks_completed: 0, focus_sessions_completed: 0 }),
    "abu_gosong"
  );
});
