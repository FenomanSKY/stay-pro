// [Diubah oleh Gemini - 2026-12-06] Mesin MMORPG Quest, EXP, Level, & Daily Target untuk Stay Pro Desktop
use serde::{Deserialize, Serialize};

pub const DEFAULT_DAILY_EXP_TARGET: u32 = 100;
pub const DEFAULT_ACTIVITY_EXP: u32 = 15;
pub const FOCUS_EXP_PER_MINUTE: u32 = 2;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum TaskDifficulty {
    Ringan,
    Sedang,
    Berat,
    Epik,
    Boss,
}

impl TaskDifficulty {
    pub fn from_str_lossy(raw: &str) -> Self {
        match raw.trim().to_ascii_lowercase().as_str() {
            "ringan" | "e" | "easy" => Self::Ringan,
            "berat" | "c" | "hard" => Self::Berat,
            "epik" | "epic" | "b" => Self::Epik,
            "boss" | "s" => Self::Boss,
            _ => Self::Sedang,
        }
    }

    pub fn as_str(&self) -> &'static str {
        match self {
            Self::Ringan => "ringan",
            Self::Sedang => "sedang",
            Self::Berat => "berat",
            Self::Epik => "epik",
            Self::Boss => "boss",
        }
    }

    pub fn rank_code(&self) -> &'static str {
        match self {
            Self::Ringan => "E",
            Self::Sedang => "D",
            Self::Berat => "C",
            Self::Epik => "B",
            Self::Boss => "S",
        }
    }

    pub fn default_exp(&self) -> u32 {
        match self {
            Self::Ringan => 15,
            Self::Sedang => 30,
            Self::Berat => 60,
            Self::Epik => 100,
            Self::Boss => 150,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq, Eq)]
pub struct RpgProfileStatus {
    pub level: u32,
    pub title: String,
    pub rank_badge: String,
    pub total_exp: u32,
    pub level_exp_current: u32,
    pub level_exp_needed: u32,
    pub daily_exp_earned: u32,
    pub daily_task_exp: u32,
    pub daily_activity_exp: u32,
    pub daily_focus_exp: u32,
    pub daily_exp_target: u32,
    pub daily_clear: bool,
    pub daily_rank: String,
}

/// EXP dibutuhkan untuk naik dari `level` ke `level + 1`:
/// Lv 1 -> 100, Lv 2 -> 150, Lv 3 -> 200, dst.
pub fn exp_needed_for_level(level: u32) -> u32 {
    let lv = level.max(1);
    100 + (lv - 1) * 50
}

pub fn title_and_rank_for_level(level: u32) -> (&'static str, &'static str) {
    match level {
        0..=2 => ("Novice", "E"),
        3..=5 => ("Apprentice", "D"),
        6..=9 => ("Ranger", "C"),
        10..=14 => ("Vanguard", "B"),
        15..=21 => ("Paladin", "A"),
        22..=29 => ("Grandmaster", "S"),
        _ => ("Mythic Sovereign", "SS"),
    }
}

pub fn compute_level_progress(total_exp: u32) -> (u32, u32, u32) {
    let mut level = 1u32;
    let mut remaining = total_exp;
    loop {
        let needed = exp_needed_for_level(level);
        if remaining < needed {
            return (level, remaining, needed);
        }
        remaining -= needed;
        level += 1;
    }
}

pub fn daily_rank_label(earned: u32, target: u32) -> &'static str {
    let cap = target.max(1);
    let pct = (earned as f64 / cap as f64) * 100.0;
    if pct >= 100.0 {
        "S · Daily Clear"
    } else if pct >= 70.0 {
        "A · Hampir Tuntas"
    } else if pct >= 35.0 {
        "C · Terjaga"
    } else {
        "E · Pemanasan"
    }
}

pub fn build_rpg_status(
    total_exp: u32,
    daily_task_exp: u32,
    daily_activity_exp: u32,
    daily_focus_exp: u32,
    daily_exp_target: u32,
) -> RpgProfileStatus {
    let target = daily_exp_target.clamp(10, 10_000);
    let daily_earned = daily_task_exp + daily_activity_exp + daily_focus_exp;
    let (level, level_exp_current, level_exp_needed) = compute_level_progress(total_exp);
    let (title, rank_badge) = title_and_rank_for_level(level);

    RpgProfileStatus {
        level,
        title: title.to_string(),
        rank_badge: rank_badge.to_string(),
        total_exp,
        level_exp_current,
        level_exp_needed,
        daily_exp_earned: daily_earned,
        daily_task_exp,
        daily_activity_exp,
        daily_focus_exp,
        daily_exp_target: target,
        daily_clear: daily_earned >= target,
        daily_rank: daily_rank_label(daily_earned, target).to_string(),
    }
}

pub fn clamp_exp_reward(raw: Option<u32>, fallback: u32) -> u32 {
    raw.unwrap_or(fallback).clamp(5, 1000)
}

pub fn focus_exp_reward(target_minutes: u32) -> u32 {
    (target_minutes.clamp(1, 240) * FOCUS_EXP_PER_MINUTE).clamp(5, 300)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_task_difficulty_tiers_and_default_exp() {
        assert_eq!(TaskDifficulty::from_str_lossy("ringan").default_exp(), 15);
        assert_eq!(TaskDifficulty::from_str_lossy("sedang").default_exp(), 30);
        assert_eq!(TaskDifficulty::from_str_lossy("berat").default_exp(), 60);
        assert_eq!(TaskDifficulty::from_str_lossy("epik").default_exp(), 100);
        assert_eq!(TaskDifficulty::from_str_lossy("boss").default_exp(), 150);
        assert_eq!(TaskDifficulty::from_str_lossy("unknown").as_str(), "sedang");
        assert_eq!(TaskDifficulty::Boss.rank_code(), "S");
    }

    #[test]
    fn test_mmorpg_level_curve_and_titles() {
        // 0 XP -> Lv 1 (0/100) Novice
        let s0 = build_rpg_status(0, 0, 0, 0, 100);
        assert_eq!(s0.level, 1);
        assert_eq!(s0.level_exp_current, 0);
        assert_eq!(s0.level_exp_needed, 100);
        assert_eq!(s0.title, "Novice");
        assert!(!s0.daily_clear);

        // 100 XP -> Lv 2 (0/150) Novice
        let s1 = build_rpg_status(100, 100, 0, 0, 100);
        assert_eq!(s1.level, 2);
        assert_eq!(s1.level_exp_current, 0);
        assert_eq!(s1.level_exp_needed, 150);
        assert!(s1.daily_clear);
        assert_eq!(s1.daily_rank, "S · Daily Clear");

        // 100 + 150 + 200 = 450 XP -> Lv 4 (0/250) Apprentice
        let s4 = build_rpg_status(485, 60, 25, 0, 100);
        assert_eq!(s4.level, 4);
        assert_eq!(s4.level_exp_current, 35);
        assert_eq!(s4.level_exp_needed, 250);
        assert_eq!(s4.title, "Apprentice");
        assert_eq!(s4.rank_badge, "D");
        assert_eq!(s4.daily_exp_earned, 85);
        assert_eq!(s4.daily_rank, "A · Hampir Tuntas");
    }

    #[test]
    fn test_focus_exp_reward_scales_cleanly() {
        assert_eq!(focus_exp_reward(15), 30);
        assert_eq!(focus_exp_reward(25), 50);
        assert_eq!(focus_exp_reward(45), 90);
        assert_eq!(focus_exp_reward(240), 300);
    }
}
