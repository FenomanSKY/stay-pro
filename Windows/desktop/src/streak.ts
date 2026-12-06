// [Diubah oleh Gemini - 2026-12-06] Mirror TypeScript mesin deterministik Skor 3 Level Api & Streak Freeze/Thaw (identik dengan Rust src/streak.rs)
import type { FlameLevel, MascotState, StreakState } from "./types";

export const DEFAULT_MAX_FROZEN_DAYS = 3;
export const DEFAULT_BERAPI_TASK_RATIO = 0.8;

export interface DayMetrics {
  total_scroll: number;
  daily_scroll_limit: number;
  tasks_total: number;
  tasks_completed: number;
  focus_sessions_completed: number;
  daily_exp_earned?: number;
  daily_exp_target?: number;
}

export interface StreakSnapshot {
  streak_count: number;
  frozen_days: number;
}

export interface DayEvaluation {
  flame_level: FlameLevel;
  streak_state: StreakState;
  streak_count: number;
  frozen_days: number;
  mascot_state: MascotState;
}

export function evaluateFlame(
  metrics: DayMetrics,
  berapiRatio = DEFAULT_BERAPI_TASK_RATIO
): FlameLevel {
  const scrollOk = metrics.total_scroll <= metrics.daily_scroll_limit;
  const anyTaskDone = metrics.tasks_completed >= 1;
  const expEarned = metrics.daily_exp_earned ?? 0;
  const expTarget = metrics.daily_exp_target ?? 0;
  const expTargetMet = expTarget > 0 && expEarned >= expTarget;
  const taskTargetMet =
    metrics.tasks_total > 0
      ? metrics.tasks_completed >= Math.ceil(metrics.tasks_total * berapiRatio) ||
        (anyTaskDone && expTargetMet)
      : metrics.focus_sessions_completed >= 1 || expTargetMet;

  if (scrollOk && taskTargetMet) return "berapi_api";
  if (scrollOk || anyTaskDone || expEarned > 0) return "api_sedang";
  return "abu_gosong";
}

function frozenMascot(days: number): MascotState {
  if (days <= 1) return "mascot_frozen_1";
  if (days === 2) return "mascot_frozen_2";
  return "mascot_frozen_3";
}

export function transitionStreak(
  prev: StreakSnapshot,
  flame: FlameLevel,
  maxFrozenDays = DEFAULT_MAX_FROZEN_DAYS
): DayEvaluation {
  const cap = Math.max(1, maxFrozenDays);

  if (prev.frozen_days === 0) {
    if (flame === "berapi_api") {
      return {
        flame_level: flame,
        streak_state: "active",
        streak_count: prev.streak_count + 1,
        frozen_days: 0,
        mascot_state: "mascot_berapi",
      };
    }
    if (flame === "api_sedang") {
      return {
        flame_level: flame,
        streak_state: "active",
        streak_count: prev.streak_count + 1,
        frozen_days: 0,
        mascot_state: "mascot_api_sedang",
      };
    }
    if (prev.streak_count > 0) {
      return {
        flame_level: flame,
        streak_state: "frozen",
        streak_count: prev.streak_count,
        frozen_days: 1,
        mascot_state: "mascot_frozen_1",
      };
    }
    return {
      flame_level: flame,
      streak_state: "reset",
      streak_count: 0,
      frozen_days: 0,
      mascot_state: "mascot_abu_gosong",
    };
  }

  // Sedang membeku (1..cap)
  if (flame === "berapi_api") {
    return {
      flame_level: flame,
      streak_state: "thawed",
      streak_count: prev.streak_count + 1,
      frozen_days: 0,
      mascot_state: "mascot_berapi",
    };
  }

  const nextFrozen = prev.frozen_days + 1;
  if (nextFrozen <= cap) {
    return {
      flame_level: flame,
      streak_state: "frozen",
      streak_count: prev.streak_count,
      frozen_days: nextFrozen,
      mascot_state: frozenMascot(nextFrozen),
    };
  }

  return {
    flame_level: flame,
    streak_state: "reset",
    streak_count: 0,
    frozen_days: 0,
    mascot_state: "mascot_abu_gosong",
  };
}
