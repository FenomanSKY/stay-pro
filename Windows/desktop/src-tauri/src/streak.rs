// [Diubah oleh Gemini - 2026-12-06] Mesin deterministik Skor 3 Level Api & Streak Freeze/Thaw 3 Hari (TDD)
use serde::{Deserialize, Serialize};

pub const DEFAULT_MAX_FROZEN_DAYS: u32 = 3;
pub const DEFAULT_BERAPI_TASK_RATIO: f64 = 0.80;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum FlameLevel {
    BerapiApi,
    ApiSedang,
    AbuGosong,
}

impl FlameLevel {
    pub fn as_str(&self) -> &'static str {
        match self {
            FlameLevel::BerapiApi => "berapi_api",
            FlameLevel::ApiSedang => "api_sedang",
            FlameLevel::AbuGosong => "abu_gosong",
        }
    }

    pub fn from_str_lossy(s: &str) -> Self {
        match s {
            "berapi_api" => FlameLevel::BerapiApi,
            "api_sedang" => FlameLevel::ApiSedang,
            _ => FlameLevel::AbuGosong,
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum StreakState {
    Active,
    Frozen,
    Thawed,
    Reset,
}

impl StreakState {
    pub fn as_str(&self) -> &'static str {
        match self {
            StreakState::Active => "active",
            StreakState::Frozen => "frozen",
            StreakState::Thawed => "thawed",
            StreakState::Reset => "reset",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum MascotState {
    MascotNormal,
    MascotBerapi,
    MascotApiSedang,
    MascotSelesai,
    MascotFocus,
    MascotFrozen1,
    MascotFrozen2,
    MascotFrozen3,
    MascotAbuGosong,
    MascotBosan,
}

impl MascotState {
    pub fn as_str(&self) -> &'static str {
        match self {
            MascotState::MascotNormal => "mascot_normal",
            MascotState::MascotBerapi => "mascot_berapi",
            MascotState::MascotApiSedang => "mascot_api_sedang",
            MascotState::MascotSelesai => "mascot_selesai",
            MascotState::MascotFocus => "mascot_focus",
            MascotState::MascotFrozen1 => "mascot_frozen_1",
            MascotState::MascotFrozen2 => "mascot_frozen_2",
            MascotState::MascotFrozen3 => "mascot_frozen_3",
            MascotState::MascotAbuGosong => "mascot_abu_gosong",
            MascotState::MascotBosan => "mascot_bosan",
        }
    }
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub struct DayMetrics {
    pub total_scroll: u32,
    pub daily_scroll_limit: u32,
    pub tasks_total: u32,
    pub tasks_completed: u32,
    pub focus_sessions_completed: u32,
    pub daily_exp_earned: u32,
    pub daily_exp_target: u32,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub struct StreakSnapshot {
    pub streak_count: u32,
    pub frozen_days: u32,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub struct DayEvaluation {
    pub flame_level: FlameLevel,
    pub streak_state: StreakState,
    pub streak_count: u32,
    pub frozen_days: u32,
    pub mascot_state: MascotState,
}

/// Evaluasi Level Api harian sesuai docs/ARCHITECTURE.md §4.2 + target Daily Quest EXP
pub fn evaluate_flame(metrics: &DayMetrics, berapi_ratio: f64) -> FlameLevel {
    let scroll_ok = metrics.total_scroll <= metrics.daily_scroll_limit;
    let any_task_done = metrics.tasks_completed >= 1;
    let exp_target_met =
        metrics.daily_exp_target > 0 && metrics.daily_exp_earned >= metrics.daily_exp_target;
    let task_target_met = if metrics.tasks_total > 0 {
        let required = ((metrics.tasks_total as f64) * berapi_ratio).ceil() as u32;
        metrics.tasks_completed >= required.max(1) || (any_task_done && exp_target_met)
    } else {
        metrics.focus_sessions_completed >= 1 || exp_target_met
    };

    if scroll_ok && task_target_met {
        FlameLevel::BerapiApi
    } else if scroll_ok || any_task_done || metrics.daily_exp_earned > 0 {
        FlameLevel::ApiSedang
    } else {
        FlameLevel::AbuGosong
    }
}

fn frozen_mascot(days: u32) -> MascotState {
    match days {
        0 | 1 => MascotState::MascotFrozen1,
        2 => MascotState::MascotFrozen2,
        _ => MascotState::MascotFrozen3,
    }
}

/// Transisi Streak & Freeze/Thaw sesuai docs/ARCHITECTURE.md §4.3
pub fn transition_streak(
    prev: StreakSnapshot,
    flame: FlameLevel,
    max_frozen_days: u32,
) -> DayEvaluation {
    let cap = max_frozen_days.max(1);

    if prev.frozen_days == 0 {
        return match flame {
            FlameLevel::BerapiApi => DayEvaluation {
                flame_level: flame,
                streak_state: StreakState::Active,
                streak_count: prev.streak_count + 1,
                frozen_days: 0,
                mascot_state: MascotState::MascotBerapi,
            },
            FlameLevel::ApiSedang => DayEvaluation {
                flame_level: flame,
                streak_state: StreakState::Active,
                streak_count: prev.streak_count + 1,
                frozen_days: 0,
                mascot_state: MascotState::MascotApiSedang,
            },
            FlameLevel::AbuGosong => {
                if prev.streak_count > 0 {
                    DayEvaluation {
                        flame_level: flame,
                        streak_state: StreakState::Frozen,
                        streak_count: prev.streak_count,
                        frozen_days: 1,
                        mascot_state: MascotState::MascotFrozen1,
                    }
                } else {
                    DayEvaluation {
                        flame_level: flame,
                        streak_state: StreakState::Reset,
                        streak_count: 0,
                        frozen_days: 0,
                        mascot_state: MascotState::MascotAbuGosong,
                    }
                }
            }
        };
    }

    // Sedang membeku (1..=cap): hanya Berapi-api yang dapat mencairkan es
    if flame == FlameLevel::BerapiApi {
        return DayEvaluation {
            flame_level: flame,
            streak_state: StreakState::Thawed,
            streak_count: prev.streak_count + 1,
            frozen_days: 0,
            mascot_state: MascotState::MascotBerapi,
        };
    }

    let next_frozen = prev.frozen_days + 1;
    if next_frozen <= cap {
        DayEvaluation {
            flame_level: flame,
            streak_state: StreakState::Frozen,
            streak_count: prev.streak_count,
            frozen_days: next_frozen,
            mascot_state: frozen_mascot(next_frozen),
        }
    } else {
        DayEvaluation {
            flame_level: flame,
            streak_state: StreakState::Reset,
            streak_count: 0,
            frozen_days: 0,
            mascot_state: MascotState::MascotAbuGosong,
        }
    }
}

/// Pemetaan state visual Sora di dashboard live (prioritas: Focus > Selesai > Freeze > Bosan/Api)
pub fn resolve_live_mascot(
    eval: &DayEvaluation,
    focus_active: bool,
    scroll_ratio: f64,
    just_completed_task: bool,
    has_any_activity_today: bool,
) -> MascotState {
    if focus_active {
        return MascotState::MascotFocus;
    }
    if just_completed_task {
        return MascotState::MascotSelesai;
    }
    if eval.frozen_days > 0 {
        return frozen_mascot(eval.frozen_days);
    }
    if !has_any_activity_today && eval.flame_level != FlameLevel::AbuGosong {
        return MascotState::MascotNormal;
    }
    if (0.80..1.0).contains(&scroll_ratio) && eval.flame_level != FlameLevel::BerapiApi {
        return MascotState::MascotBosan;
    }
    eval.mascot_state
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_vector_1_zero_streak_abu_gosong_stays_zero() {
        let res = transition_streak(
            StreakSnapshot { streak_count: 0, frozen_days: 0 },
            FlameLevel::AbuGosong,
            DEFAULT_MAX_FROZEN_DAYS,
        );
        assert_eq!(res.streak_count, 0);
        assert_eq!(res.frozen_days, 0);
        assert_eq!(res.streak_state, StreakState::Reset);
        assert_eq!(res.mascot_state, MascotState::MascotAbuGosong);
    }

    #[test]
    fn test_vector_2_api_sedang_continues_active_streak() {
        let res = transition_streak(
            StreakSnapshot { streak_count: 5, frozen_days: 0 },
            FlameLevel::ApiSedang,
            DEFAULT_MAX_FROZEN_DAYS,
        );
        assert_eq!(res.streak_count, 6);
        assert_eq!(res.frozen_days, 0);
        assert_eq!(res.streak_state, StreakState::Active);
        assert_eq!(res.mascot_state, MascotState::MascotApiSedang);
    }

    #[test]
    fn test_vector_3_abu_gosong_freezes_active_streak_day_1() {
        let res = transition_streak(
            StreakSnapshot { streak_count: 6, frozen_days: 0 },
            FlameLevel::AbuGosong,
            DEFAULT_MAX_FROZEN_DAYS,
        );
        assert_eq!(res.streak_count, 6);
        assert_eq!(res.frozen_days, 1);
        assert_eq!(res.streak_state, StreakState::Frozen);
        assert_eq!(res.mascot_state, MascotState::MascotFrozen1);
    }

    #[test]
    fn test_vector_4_berapi_api_thaws_frozen_streak() {
        let res = transition_streak(
            StreakSnapshot { streak_count: 6, frozen_days: 1 },
            FlameLevel::BerapiApi,
            DEFAULT_MAX_FROZEN_DAYS,
        );
        assert_eq!(res.streak_count, 7);
        assert_eq!(res.frozen_days, 0);
        assert_eq!(res.streak_state, StreakState::Thawed);
        assert_eq!(res.mascot_state, MascotState::MascotBerapi);
    }

    #[test]
    fn test_vector_5_api_sedang_cannot_thaw_frozen_streak() {
        let res = transition_streak(
            StreakSnapshot { streak_count: 6, frozen_days: 2 },
            FlameLevel::ApiSedang,
            DEFAULT_MAX_FROZEN_DAYS,
        );
        assert_eq!(res.streak_count, 6);
        assert_eq!(res.frozen_days, 3);
        assert_eq!(res.streak_state, StreakState::Frozen);
        assert_eq!(res.mascot_state, MascotState::MascotFrozen3);
    }

    #[test]
    fn test_vector_6_berapi_api_on_day_3_saves_and_thaws() {
        let res = transition_streak(
            StreakSnapshot { streak_count: 6, frozen_days: 3 },
            FlameLevel::BerapiApi,
            DEFAULT_MAX_FROZEN_DAYS,
        );
        assert_eq!(res.streak_count, 7);
        assert_eq!(res.frozen_days, 0);
        assert_eq!(res.streak_state, StreakState::Thawed);
        assert_eq!(res.mascot_state, MascotState::MascotBerapi);
    }

    #[test]
    fn test_vector_7_past_3_frozen_days_resets_streak_to_zero() {
        let res = transition_streak(
            StreakSnapshot { streak_count: 6, frozen_days: 3 },
            FlameLevel::AbuGosong,
            DEFAULT_MAX_FROZEN_DAYS,
        );
        assert_eq!(res.streak_count, 0);
        assert_eq!(res.frozen_days, 0);
        assert_eq!(res.streak_state, StreakState::Reset);
        assert_eq!(res.mascot_state, MascotState::MascotAbuGosong);
    }

    #[test]
    fn test_evaluate_flame_rules() {
        // Scroll ok + 4/5 tasks (80%) -> Berapi-api
        assert_eq!(
            evaluate_flame(
                &DayMetrics {
                    total_scroll: 15,
                    daily_scroll_limit: 40,
                    tasks_total: 5,
                    tasks_completed: 4,
                    focus_sessions_completed: 0,
                    daily_exp_earned: 0,
                    daily_exp_target: 0,
                },
                DEFAULT_BERAPI_TASK_RATIO
            ),
            FlameLevel::BerapiApi
        );
        // Scroll ok + 0 tasks + 1 focus session -> Berapi-api
        assert_eq!(
            evaluate_flame(
                &DayMetrics {
                    total_scroll: 0,
                    daily_scroll_limit: 40,
                    tasks_total: 0,
                    tasks_completed: 0,
                    focus_sessions_completed: 1,
                    daily_exp_earned: 0,
                    daily_exp_target: 0,
                },
                DEFAULT_BERAPI_TASK_RATIO
            ),
            FlameLevel::BerapiApi
        );
        // Scroll ok + 1 Boss Quest (150 XP >= 100 XP target) meski baru 1/3 tugas -> Berapi-api
        assert_eq!(
            evaluate_flame(
                &DayMetrics {
                    total_scroll: 12,
                    daily_scroll_limit: 40,
                    tasks_total: 3,
                    tasks_completed: 1,
                    focus_sessions_completed: 0,
                    daily_exp_earned: 150,
                    daily_exp_target: 100,
                },
                DEFAULT_BERAPI_TASK_RATIO
            ),
            FlameLevel::BerapiApi
        );
        // Scroll exceeded + 1 task completed -> Api Sedang
        assert_eq!(
            evaluate_flame(
                &DayMetrics {
                    total_scroll: 65,
                    daily_scroll_limit: 40,
                    tasks_total: 3,
                    tasks_completed: 1,
                    focus_sessions_completed: 0,
                    daily_exp_earned: 30,
                    daily_exp_target: 100,
                },
                DEFAULT_BERAPI_TASK_RATIO
            ),
            FlameLevel::ApiSedang
        );
        // Scroll ok + 0 tasks completed (of 2) -> Api Sedang (did not violate scroll limit)
        assert_eq!(
            evaluate_flame(
                &DayMetrics {
                    total_scroll: 20,
                    daily_scroll_limit: 40,
                    tasks_total: 2,
                    tasks_completed: 0,
                    focus_sessions_completed: 0,
                    daily_exp_earned: 0,
                    daily_exp_target: 100,
                },
                DEFAULT_BERAPI_TASK_RATIO
            ),
            FlameLevel::ApiSedang
        );
        // Scroll exceeded + 0 tasks completed & 0 EXP -> Abu Gosong
        assert_eq!(
            evaluate_flame(
                &DayMetrics {
                    total_scroll: 41,
                    daily_scroll_limit: 40,
                    tasks_total: 2,
                    tasks_completed: 0,
                    focus_sessions_completed: 0,
                    daily_exp_earned: 0,
                    daily_exp_target: 100,
                },
                DEFAULT_BERAPI_TASK_RATIO
            ),
            FlameLevel::AbuGosong
        );
    }

    #[test]
    fn test_resolve_live_mascot_priority() {
        let active_eval = transition_streak(
            StreakSnapshot { streak_count: 3, frozen_days: 0 },
            FlameLevel::ApiSedang,
            DEFAULT_MAX_FROZEN_DAYS,
        );
        assert_eq!(
            resolve_live_mascot(&active_eval, true, 0.2, false, true),
            MascotState::MascotFocus
        );
        assert_eq!(
            resolve_live_mascot(&active_eval, false, 0.2, true, true),
            MascotState::MascotSelesai
        );
        assert_eq!(
            resolve_live_mascot(&active_eval, false, 0.85, false, true),
            MascotState::MascotBosan
        );
        assert_eq!(
            resolve_live_mascot(&active_eval, false, 0.0, false, false),
            MascotState::MascotNormal
        );
    }
}
