// [Diubah oleh Gemini - 2026-12-06] Mesin MMORPG Quest, EXP, Level, & Daily Target (sinkron dengan src-tauri/src/rpg.rs)
import type { RpgProfileStatus, TaskDifficulty } from "./types";

export const DEFAULT_DAILY_EXP_TARGET = 100;
export const DEFAULT_ACTIVITY_EXP = 15;
export const FOCUS_EXP_PER_MINUTE = 2;

export interface DifficultyMeta {
  id: TaskDifficulty;
  rank: string;
  label: string;
  defaultExp: number;
}

export const TASK_DIFFICULTIES: readonly DifficultyMeta[] = [
  { id: "ringan", rank: "E", label: "Ringan", defaultExp: 15 },
  { id: "sedang", rank: "D", label: "Sedang", defaultExp: 30 },
  { id: "berat", rank: "C", label: "Berat", defaultExp: 60 },
  { id: "epik", rank: "B", label: "Epik", defaultExp: 100 },
  { id: "boss", rank: "S", label: "Boss", defaultExp: 150 },
] as const;

export function difficultyMeta(diff: string): DifficultyMeta {
  return (
    TASK_DIFFICULTIES.find((d) => d.id === diff) ??
    TASK_DIFFICULTIES[1]
  );
}

export function expNeededForLevel(level: number): number {
  const lv = Math.max(1, Math.floor(level));
  return 100 + (lv - 1) * 50;
}

export function titleAndRankForLevel(level: number): { title: string; rankBadge: string } {
  if (level <= 2) return { title: "Novice", rankBadge: "E" };
  if (level <= 5) return { title: "Apprentice", rankBadge: "D" };
  if (level <= 9) return { title: "Ranger", rankBadge: "C" };
  if (level <= 14) return { title: "Vanguard", rankBadge: "B" };
  if (level <= 21) return { title: "Paladin", rankBadge: "A" };
  if (level <= 29) return { title: "Grandmaster", rankBadge: "S" };
  return { title: "Mythic Sovereign", rankBadge: "SS" };
}

export function computeLevelProgress(totalExp: number): {
  level: number;
  current: number;
  needed: number;
} {
  let level = 1;
  let remaining = Math.max(0, Math.floor(totalExp));
  while (true) {
    const needed = expNeededForLevel(level);
    if (remaining < needed) {
      return { level, current: remaining, needed };
    }
    remaining -= needed;
    level += 1;
  }
}

export function dailyRankLabel(earned: number, target: number): string {
  const cap = Math.max(1, target);
  const pct = (earned / cap) * 100;
  if (pct >= 100) return "S · Daily Clear";
  if (pct >= 70) return "A · Hampir Tuntas";
  if (pct >= 35) return "C · Terjaga";
  return "E · Pemanasan";
}

export function buildRpgStatus(
  totalExp: number,
  dailyTaskExp: number,
  dailyActivityExp: number,
  dailyFocusExp: number,
  dailyExpTarget: number
): RpgProfileStatus {
  const target = Math.min(10000, Math.max(10, Math.round(dailyExpTarget || DEFAULT_DAILY_EXP_TARGET)));
  const dailyEarned = dailyTaskExp + dailyActivityExp + dailyFocusExp;
  const prog = computeLevelProgress(totalExp);
  const { title, rankBadge } = titleAndRankForLevel(prog.level);

  return {
    level: prog.level,
    title,
    rank_badge: rankBadge,
    total_exp: totalExp,
    level_exp_current: prog.current,
    level_exp_needed: prog.needed,
    daily_exp_earned: dailyEarned,
    daily_task_exp: dailyTaskExp,
    daily_activity_exp: dailyActivityExp,
    daily_focus_exp: dailyFocusExp,
    daily_exp_target: target,
    daily_clear: dailyEarned >= target,
    daily_rank: dailyRankLabel(dailyEarned, target),
  };
}
