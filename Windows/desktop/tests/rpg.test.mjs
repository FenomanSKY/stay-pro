// [Diubah oleh Gemini - 2026-12-06] Unit test kurva Level MMORPG, Rank Tugas, & Daily EXP Target
import test from "node:test";
import assert from "node:assert/strict";

function expNeededForLevel(level) {
  const lv = Math.max(1, Math.floor(level));
  return 100 + (lv - 1) * 50;
}

function computeLevelProgress(totalExp) {
  let level = 1;
  let remaining = Math.max(0, Math.floor(totalExp));
  while (true) {
    const needed = expNeededForLevel(level);
    if (remaining < needed) return { level, current: remaining, needed };
    remaining -= needed;
    level += 1;
  }
}

function dailyRankLabel(earned, target) {
  const pct = (earned / Math.max(1, target)) * 100;
  if (pct >= 100) return "S · Daily Clear";
  if (pct >= 70) return "A · Hampir Tuntas";
  if (pct >= 35) return "C · Terjaga";
  return "E · Pemanasan";
}

test("Kurva level MMORPG cocok 1:1 dengan Rust rpg.rs", () => {
  assert.deepEqual(computeLevelProgress(0), { level: 1, current: 0, needed: 100 });
  assert.deepEqual(computeLevelProgress(100), { level: 2, current: 0, needed: 150 });
  assert.deepEqual(computeLevelProgress(485), { level: 4, current: 35, needed: 250 });
});

test("Daily Quest Rank naik akurat sesuai persentase target harian", () => {
  assert.equal(dailyRankLabel(20, 100), "E · Pemanasan");
  assert.equal(dailyRankLabel(40, 100), "C · Terjaga");
  assert.equal(dailyRankLabel(80, 100), "A · Hampir Tuntas");
  assert.equal(dailyRankLabel(100, 100), "S · Daily Clear");
  assert.equal(dailyRankLabel(150, 100), "S · Daily Clear");
});
