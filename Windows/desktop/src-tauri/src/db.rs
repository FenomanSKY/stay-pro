// [Diubah oleh Gemini - 2026-12-07] Penyimpanan lokal SQLite (local-first + sistem MMORPG Quest & EXP + Custom Blocked Domains + Extension Heartbeat) untuk Stay Pro Desktop Windows
use crate::gdrive::CloudFileInfo;
use crate::rpg::{
    build_rpg_status, clamp_exp_reward, focus_exp_reward, RpgProfileStatus, TaskDifficulty,
    DEFAULT_ACTIVITY_EXP, DEFAULT_DAILY_EXP_TARGET,
};
use crate::streak::{
    evaluate_flame, resolve_live_mascot, transition_streak, DayEvaluation, DayMetrics, MascotState,
    StreakSnapshot, DEFAULT_BERAPI_TASK_RATIO, DEFAULT_MAX_FROZEN_DAYS,
};
use chrono::{DateTime, Datelike, Duration, Local, NaiveDate, Timelike, Utc};
use rusqlite::{params, Connection, OptionalExtension};
use serde::{Deserialize, Serialize};
use std::path::{Path, PathBuf};
use uuid::Uuid;

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ActivitySuggestion {
    pub id: String,
    pub title: String,
    pub category: String,
    pub exp_reward: u32,
    pub times_chosen: u32,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct TaskItem {
    pub id: String,
    pub title: String,
    pub notes: Option<String>,
    pub scheduled_date: String,
    pub difficulty: String,
    pub exp_reward: u32,
    pub is_priority: bool,
    pub is_completed: bool,
    pub completed_at: Option<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct XpActionResult {
    pub is_completed: bool,
    pub exp_delta: i32,
    pub leveled_up: bool,
    pub new_level: u32,
    pub new_title: String,
    pub new_rank: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct FocusSession {
    pub id: String,
    pub task_id: Option<String>,
    pub target_minutes: u32,
    pub status: String,
    pub started_at: String,
    pub ended_at: Option<String>,
    pub remaining_sec: i64,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct DailyHistoryEntry {
    pub score_date: String,
    pub total_scroll: u32,
    pub android_scroll: u32,
    pub windows_scroll: u32,
    pub tasks_completed: u32,
    pub tasks_total: u32,
    pub daily_exp_earned: u32,
    pub daily_exp_target: u32,
    pub flame_level: String,
    pub streak_state: String,
    pub streak_count: u32,
    pub frozen_days: u32,
    pub mascot_state: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ScrollBreakdown {
    pub total: u32,
    pub windows: u32,
    pub android: u32,
    pub tiktok: u32,
    pub yt_shorts: u32,
    pub ig_reels: u32,
    pub other: u32,
    pub duration_sec: u32,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct PublicSettings {
    pub device_id: String,
    pub device_name: String,
    pub local_token: String,
    pub loopback_port: u16,
    pub daily_scroll_limit: u32,
    pub daily_exp_target: u32,
    pub max_frozen_days: u32,
    pub mascot_name: String,
    pub gdrive_connected: bool,
    pub gdrive_email: String,
    pub gdrive_name: String,
    pub gdrive_client_id: String,
    pub gdrive_client_configured: bool,
    pub gdrive_embedded_client: bool,
    pub onboarding_completed: bool,
    pub last_sync_at: Option<String>,
    pub custom_blocked_domains: Vec<String>,
    pub extension_connected: bool,
    pub extension_last_seen_at: Option<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct StorageSummary {
    pub local_db_path: String,
    pub local_db_size_kb: u64,
    pub tasks_count: u32,
    pub notes_count: u32,
    pub xp_entries_count: u32,
    pub cloud_files: Vec<CloudFileInfo>,
    pub synced_devices: Vec<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ScrollBucketRecord {
    pub platform: String,
    pub bucket_hour: String,
    pub scroll_count: u32,
    pub duration_sec: u32,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct DeviceScrollSnapshot {
    pub schema_version: u32,
    pub device_id: String,
    pub device_name: String,
    pub os_type: String,
    pub updated_at: String,
    pub buckets: Vec<ScrollBucketRecord>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SyncTaskRecord {
    pub id: String,
    pub title: String,
    pub notes: Option<String>,
    pub scheduled_date: String,
    pub difficulty: String,
    pub exp_reward: u32,
    pub is_priority: bool,
    pub is_completed: bool,
    pub completed_at: Option<String>,
    pub created_at: String,
    pub updated_at: String,
    pub deleted_at: Option<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SyncNoteRecord {
    pub note_date: String,
    pub content: String,
    pub updated_at: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SyncSuggestionRecord {
    pub id: String,
    pub title: String,
    pub category: String,
    pub exp_reward: u32,
    pub times_chosen: u32,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SyncXpRecord {
    pub id: String,
    pub source_type: String,
    pub source_id: String,
    pub title: String,
    pub exp_amount: u32,
    pub earned_date: String,
    pub created_at: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SharedStateSnapshot {
    pub schema_version: u32,
    pub updated_at: String,
    pub daily_scroll_limit: u32,
    pub daily_exp_target: u32,
    pub settings_updated_at: String,
    pub tasks: Vec<SyncTaskRecord>,
    pub daily_notes: Vec<SyncNoteRecord>,
    pub activity_suggestions: Vec<SyncSuggestionRecord>,
    pub xp_ledger: Vec<SyncXpRecord>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ExtensionStateResponse {
    pub today_total_scroll: u32,
    pub windows_scroll: u32,
    pub android_scroll: u32,
    pub tiktok_scroll: u32,
    pub yt_shorts_scroll: u32,
    pub ig_reels_scroll: u32,
    pub daily_limit: u32,
    pub focus_mode_active: bool,
    pub focus_remaining_sec: i64,
    pub alert_level: String,
    pub mascot_state: String,
    pub rpg_level: u32,
    pub rpg_title: String,
    pub daily_exp_earned: u32,
    pub daily_exp_target: u32,
    pub custom_blocked_domains: Vec<String>,
    pub suggested_activity: Option<ActivitySuggestion>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct CalendarDaySummary {
    pub date: String,
    pub day_of_month: u32,
    pub is_today: bool,
    pub is_future: bool,
    pub flame_level: Option<String>,
    pub streak_state: Option<String>,
    pub mascot_state: Option<String>,
    pub total_scroll: u32,
    pub windows_scroll: u32,
    pub android_scroll: u32,
    pub frozen_days: u32,
    pub tasks_total: u32,
    pub tasks_completed: u32,
    pub daily_exp_earned: u32,
    pub daily_exp_target: u32,
    pub has_priority_task: bool,
    pub first_task_title: Option<String>,
    pub note_preview: Option<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct CalendarMonthPayload {
    pub year: i32,
    pub month: u32,
    pub days_in_month: u32,
    pub first_weekday_mon0: u32,
    pub days: Vec<CalendarDaySummary>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct DayDetailPayload {
    pub date: String,
    pub is_today: bool,
    pub is_future: bool,
    pub score: Option<DailyHistoryEntry>,
    pub tasks: Vec<TaskItem>,
    pub note: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct UpcomingItem {
    pub date: String,
    pub kind: String,
    pub id: String,
    pub title: String,
    pub difficulty: String,
    pub exp_reward: u32,
    pub is_priority: bool,
    pub is_completed: bool,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct DashboardPayload {
    pub today_date: String,
    pub mascot_state: String,
    pub mascot_microcopy: String,
    pub flame_level: String,
    pub streak_state: String,
    pub streak_count: u32,
    pub frozen_days: u32,
    pub alert_level: String,
    pub rpg: RpgProfileStatus,
    pub scroll: ScrollBreakdown,
    pub tasks: Vec<TaskItem>,
    pub today_note: String,
    pub upcoming: Vec<UpcomingItem>,
    pub active_focus: Option<FocusSession>,
    pub suggestions: Vec<ActivitySuggestion>,
    pub highlighted_suggestion: Option<ActivitySuggestion>,
    pub history_14d: Vec<DailyHistoryEntry>,
    pub storage: StorageSummary,
    pub settings: PublicSettings,
}

pub struct Database {
    conn: Connection,
    loopback_port: u16,
    db_path: Option<PathBuf>,
}

impl Database {
    pub fn open_path(path: &Path, loopback_port: u16) -> Result<Self, String> {
        if let Some(parent) = path.parent() {
            std::fs::create_dir_all(parent).map_err(|e| format!("create_dir_all: {e}"))?;
        }
        let conn = Connection::open(path).map_err(|e| format!("sqlite open: {e}"))?;
        let db = Self {
            conn,
            loopback_port,
            db_path: Some(path.to_path_buf()),
        };
        db.init()?;
        Ok(db)
    }

    pub fn open_in_memory(loopback_port: u16) -> Result<Self, String> {
        let conn = Connection::open_in_memory().map_err(|e| format!("sqlite mem: {e}"))?;
        let db = Self {
            conn,
            loopback_port,
            db_path: None,
        };
        db.init()?;
        Ok(db)
    }

    fn init(&self) -> Result<(), String> {
        self.conn
            .execute_batch(
                "
                PRAGMA journal_mode = WAL;
                PRAGMA foreign_keys = ON;

                CREATE TABLE IF NOT EXISTS app_settings (
                    key   TEXT PRIMARY KEY,
                    value TEXT NOT NULL
                );

                CREATE TABLE IF NOT EXISTS local_scroll_buckets (
                    platform     TEXT NOT NULL,
                    bucket_hour  TEXT NOT NULL,
                    scroll_count INTEGER NOT NULL DEFAULT 0,
                    duration_sec INTEGER NOT NULL DEFAULT 0,
                    dirty        INTEGER NOT NULL DEFAULT 1,
                    updated_at   TEXT NOT NULL,
                    PRIMARY KEY (platform, bucket_hour)
                );

                CREATE TABLE IF NOT EXISTS tasks (
                    id             TEXT PRIMARY KEY,
                    title          TEXT NOT NULL,
                    notes          TEXT,
                    scheduled_date TEXT NOT NULL,
                    difficulty     TEXT NOT NULL DEFAULT 'sedang',
                    exp_reward     INTEGER NOT NULL DEFAULT 30,
                    is_priority    INTEGER NOT NULL DEFAULT 0,
                    is_completed   INTEGER NOT NULL DEFAULT 0,
                    completed_at   TEXT,
                    created_at     TEXT NOT NULL,
                    updated_at     TEXT NOT NULL DEFAULT '',
                    deleted_at     TEXT,
                    dirty          INTEGER NOT NULL DEFAULT 1
                );

                CREATE TABLE IF NOT EXISTS focus_sessions (
                    id             TEXT PRIMARY KEY,
                    task_id        TEXT,
                    target_minutes INTEGER NOT NULL,
                    status         TEXT NOT NULL,
                    started_at     TEXT NOT NULL,
                    ended_at       TEXT,
                    dirty          INTEGER NOT NULL DEFAULT 1
                );

                CREATE TABLE IF NOT EXISTS activity_suggestions (
                    id           TEXT PRIMARY KEY,
                    title        TEXT NOT NULL,
                    category     TEXT NOT NULL,
                    exp_reward   INTEGER NOT NULL DEFAULT 15,
                    is_active    INTEGER NOT NULL DEFAULT 1,
                    times_chosen INTEGER NOT NULL DEFAULT 0
                );

                CREATE TABLE IF NOT EXISTS daily_notes (
                    note_date   TEXT PRIMARY KEY,
                    content     TEXT NOT NULL,
                    updated_at  TEXT NOT NULL,
                    dirty       INTEGER NOT NULL DEFAULT 1
                );

                CREATE TABLE IF NOT EXISTS xp_ledger (
                    id          TEXT PRIMARY KEY,
                    source_type TEXT NOT NULL,
                    source_id   TEXT NOT NULL,
                    title       TEXT NOT NULL,
                    exp_amount  INTEGER NOT NULL,
                    earned_date TEXT NOT NULL,
                    created_at  TEXT NOT NULL
                );
                CREATE INDEX IF NOT EXISTS idx_xp_ledger_date ON xp_ledger(earned_date);
                CREATE INDEX IF NOT EXISTS idx_xp_ledger_source ON xp_ledger(source_type, source_id);

                CREATE TABLE IF NOT EXISTS daily_scores (
                    score_date               TEXT PRIMARY KEY,
                    total_scroll             INTEGER NOT NULL DEFAULT 0,
                    android_scroll           INTEGER NOT NULL DEFAULT 0,
                    windows_scroll           INTEGER NOT NULL DEFAULT 0,
                    daily_scroll_limit       INTEGER NOT NULL DEFAULT 40,
                    tasks_total              INTEGER NOT NULL DEFAULT 0,
                    tasks_completed          INTEGER NOT NULL DEFAULT 0,
                    focus_sessions_completed INTEGER NOT NULL DEFAULT 0,
                    daily_exp_earned         INTEGER NOT NULL DEFAULT 0,
                    daily_exp_target         INTEGER NOT NULL DEFAULT 100,
                    flame_level              TEXT NOT NULL,
                    streak_state             TEXT NOT NULL,
                    streak_count             INTEGER NOT NULL DEFAULT 0,
                    frozen_days_consecutive  INTEGER NOT NULL DEFAULT 0,
                    mascot_state             TEXT NOT NULL,
                    updated_at               TEXT NOT NULL
                );
                ",
            )
            .map_err(|e| format!("sqlite init: {e}"))?;

        self.migrate_columns()?;
        self.seed_defaults()?;
        Ok(())
    }

    fn ensure_column(&self, table: &str, column: &str, ddl: &str) -> Result<(), String> {
        let mut stmt = self
            .conn
            .prepare(&format!("PRAGMA table_info({table})"))
            .map_err(|e| format!("pragma {table}: {e}"))?;
        let exists = stmt
            .query_map([], |r| r.get::<_, String>(1))
            .map_err(|e| format!("pragma query {table}: {e}"))?
            .flatten()
            .any(|name| name == column);
        if !exists {
            self.conn
                .execute(&format!("ALTER TABLE {table} ADD COLUMN {ddl}"), [])
                .map_err(|e| format!("alter {table}.{column}: {e}"))?;
        }
        Ok(())
    }

    fn migrate_columns(&self) -> Result<(), String> {
        self.ensure_column("tasks", "difficulty", "difficulty TEXT NOT NULL DEFAULT 'sedang'")?;
        self.ensure_column("tasks", "exp_reward", "exp_reward INTEGER NOT NULL DEFAULT 30")?;
        self.ensure_column("tasks", "updated_at", "updated_at TEXT NOT NULL DEFAULT ''")?;
        self.ensure_column("tasks", "deleted_at", "deleted_at TEXT")?;
        self.ensure_column(
            "activity_suggestions",
            "exp_reward",
            "exp_reward INTEGER NOT NULL DEFAULT 15",
        )?;
        self.ensure_column(
            "daily_scores",
            "daily_exp_earned",
            "daily_exp_earned INTEGER NOT NULL DEFAULT 0",
        )?;
        self.ensure_column(
            "daily_scores",
            "daily_exp_target",
            "daily_exp_target INTEGER NOT NULL DEFAULT 100",
        )?;
        let _ = self.conn.execute(
            "UPDATE tasks SET updated_at = created_at WHERE updated_at = ''",
            [],
        );
        Ok(())
    }

    fn seed_defaults(&self) -> Result<(), String> {
        let device_id = Uuid::new_v4().to_string();
        let token = format!("{}{}", Uuid::new_v4().simple(), Uuid::new_v4().simple());
        let host = std::env::var("COMPUTERNAME").unwrap_or_else(|_| "Windows-PC".to_string());

        let defaults = [
            ("device_id", device_id.as_str()),
            ("device_name", host.as_str()),
            ("local_token", &token[..32]),
            ("daily_scroll_limit", "40"),
            ("daily_exp_target", "100"),
            ("max_frozen_days", "3"),
            ("mascot_name", "Sora"),
            ("settings_updated_at", ""),
            ("gdrive_client_id", ""),
            ("gdrive_client_secret", ""),
            ("gdrive_access_token", ""),
            ("gdrive_refresh_token", ""),
            ("gdrive_token_expiry", ""),
            ("gdrive_email", ""),
            ("gdrive_name", ""),
            ("gdrive_connected_at", ""),
            ("gdrive_cloud_files_json", "[]"),
            ("gdrive_synced_devices_json", "[]"),
            ("onboarding_completed", "0"),
            ("remote_android_scroll_today", "0"),
            ("remote_android_scroll_date", ""),
            ("last_sync_at", ""),
        ];

        for (k, v) in defaults {
            self.conn
                .execute(
                    "INSERT OR IGNORE INTO app_settings (key, value) VALUES (?1, ?2)",
                    params![k, v],
                )
                .map_err(|e| format!("seed setting {k}: {e}"))?;
        }

        let count: i64 = self
            .conn
            .query_row("SELECT COUNT(*) FROM activity_suggestions", [], |r| r.get(0))
            .unwrap_or(0);
        if count == 0 {
            let starters = [
                ("Push-up atau peregangan ringan selama 5 menit", "fisik", 15u32),
                ("Jalan keluar menghirup udara segar 10 menit tanpa HP", "fisik", 25u32),
                ("Baca 5 halaman buku atau catatan belajar", "belajar", 20u32),
                ("Minum segelas air & rapikan meja kerja", "istirahat", 10u32),
                ("Latihan satu hobi baru selama 15 menit", "hobi", 30u32),
                ("Tulis 3 prioritas utama untuk 2 jam ke depan", "belajar", 20u32),
            ];
            for (title, cat, exp) in starters {
                self.conn
                    .execute(
                        "INSERT INTO activity_suggestions (id, title, category, exp_reward) VALUES (?1, ?2, ?3, ?4)",
                        params![Uuid::new_v4().to_string(), title, cat, exp],
                    )
                    .map_err(|e| format!("seed suggestion: {e}"))?;
            }
        }
        Ok(())
    }

    pub fn get_setting(&self, key: &str) -> String {
        self.conn
            .query_row(
                "SELECT value FROM app_settings WHERE key = ?1",
                params![key],
                |r| r.get(0),
            )
            .unwrap_or_default()
    }

    pub fn set_setting(&self, key: &str, value: &str) -> Result<(), String> {
        self.conn
            .execute(
                "INSERT INTO app_settings (key, value) VALUES (?1, ?2)
                 ON CONFLICT(key) DO UPDATE SET value = excluded.value",
                params![key, value],
            )
            .map_err(|e| format!("set_setting {key}: {e}"))?;
        Ok(())
    }

    pub fn local_token(&self) -> String {
        self.get_setting("local_token")
    }

    pub fn daily_scroll_limit(&self) -> u32 {
        self.get_setting("daily_scroll_limit").parse().unwrap_or(40)
    }

    pub fn daily_exp_target(&self) -> u32 {
        self.get_setting("daily_exp_target")
            .parse()
            .unwrap_or(DEFAULT_DAILY_EXP_TARGET)
            .clamp(10, 10_000)
    }

    pub fn max_frozen_days(&self) -> u32 {
        self.get_setting("max_frozen_days")
            .parse()
            .unwrap_or(DEFAULT_MAX_FROZEN_DAYS)
            .clamp(1, 7)
    }

    pub fn total_exp(&self) -> u32 {
        self.conn
            .query_row("SELECT COALESCE(SUM(exp_amount), 0) FROM xp_ledger", [], |r| {
                r.get::<_, i64>(0)
            })
            .unwrap_or(0)
            .max(0) as u32
    }

    pub fn daily_exp_breakdown(&self, date: &str) -> (u32, u32, u32) {
        let mut stmt = match self.conn.prepare(
            "SELECT source_type, COALESCE(SUM(exp_amount), 0)
             FROM xp_ledger
             WHERE earned_date = ?1
             GROUP BY source_type",
        ) {
            Ok(s) => s,
            Err(_) => return (0, 0, 0),
        };
        let mut task_exp = 0u32;
        let mut activity_exp = 0u32;
        let mut focus_exp = 0u32;
        if let Ok(rows) = stmt.query_map(params![date], |r| {
            Ok((r.get::<_, String>(0)?, r.get::<_, i64>(1)?))
        }) {
            for row in rows.flatten() {
                let val = row.1.max(0) as u32;
                match row.0.as_str() {
                    "task" => task_exp += val,
                    "activity" => activity_exp += val,
                    "focus" => focus_exp += val,
                    _ => {}
                }
            }
        }
        (task_exp, activity_exp, focus_exp)
    }

    pub fn get_rpg_status(&self) -> RpgProfileStatus {
        let today = Self::today_local_date();
        let (task_exp, activity_exp, focus_exp) = self.daily_exp_breakdown(&today);
        build_rpg_status(
            self.total_exp(),
            task_exp,
            activity_exp,
            focus_exp,
            self.daily_exp_target(),
        )
    }

    fn record_xp_entry(
        &self,
        source_type: &str,
        source_id: &str,
        title: &str,
        exp_amount: u32,
        earned_date: &str,
    ) -> Result<(), String> {
        let id = Uuid::new_v4().to_string();
        let now = Utc::now().to_rfc3339();
        self.conn
            .execute(
                "INSERT INTO xp_ledger (id, source_type, source_id, title, exp_amount, earned_date, created_at)
                 VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7)",
                params![id, source_type, source_id, title, exp_amount, earned_date, now],
            )
            .map_err(|e| format!("record_xp_entry: {e}"))?;
        Ok(())
    }

    fn delete_xp_for_source(&self, source_type: &str, source_id: &str) -> Result<(), String> {
        self.conn
            .execute(
                "DELETE FROM xp_ledger WHERE source_type = ?1 AND source_id = ?2",
                params![source_type, source_id],
            )
            .map_err(|e| format!("delete_xp_for_source: {e}"))?;
        Ok(())
    }

    pub fn today_local_date() -> String {
        Local::now().format("%Y-%m-%d").to_string()
    }

    pub fn normalize_bucket_hour(input: Option<&str>) -> String {
        let dt = input
            .and_then(|s| DateTime::parse_from_rfc3339(s).ok())
            .map(|d| d.with_timezone(&Utc))
            .unwrap_or_else(Utc::now);
        dt.with_minute(0)
            .and_then(|d| d.with_second(0))
            .and_then(|d| d.with_nanosecond(0))
            .unwrap_or(dt)
            .format("%Y-%m-%dT%H:00:00Z")
            .to_string()
    }

    pub fn normalize_platform(raw: &str) -> &'static str {
        match raw.trim().to_ascii_lowercase().as_str() {
            "tiktok" => "tiktok",
            "yt_shorts" | "youtube_shorts" | "shorts" => "yt_shorts",
            "ig_reels" | "instagram_reels" | "reels" => "ig_reels",
            _ => "other",
        }
    }

    pub fn record_scroll(
        &self,
        platform: &str,
        delta_scroll: u32,
        delta_sec: u32,
        bucket_hour: Option<&str>,
    ) -> Result<ExtensionStateResponse, String> {
        let plat = Self::normalize_platform(platform);
        let bucket = Self::normalize_bucket_hour(bucket_hour);
        let now_iso = Utc::now().to_rfc3339();

        self.conn
            .execute(
                "INSERT INTO local_scroll_buckets (platform, bucket_hour, scroll_count, duration_sec, dirty, updated_at)
                 VALUES (?1, ?2, ?3, ?4, 1, ?5)
                 ON CONFLICT(platform, bucket_hour) DO UPDATE SET
                   scroll_count = scroll_count + excluded.scroll_count,
                   duration_sec = duration_sec + excluded.duration_sec,
                   dirty = 1,
                   updated_at = excluded.updated_at",
                params![plat, bucket, delta_scroll, delta_sec, now_iso],
            )
            .map_err(|e| format!("record_scroll: {e}"))?;

        let today = Self::today_local_date();
        self.recompute_day(&today)?;
        self.get_extension_state()
    }

    pub fn set_remote_android_scroll_today(&self, android_scroll: u32) -> Result<(), String> {
        let today = Self::today_local_date();
        self.set_setting("remote_android_scroll_today", &android_scroll.to_string())?;
        self.set_setting("remote_android_scroll_date", &today)?;
        self.recompute_day(&today)?;
        Ok(())
    }

    pub fn get_today_scroll_breakdown(&self) -> Result<ScrollBreakdown, String> {
        let today_local = Local::now().date_naive();
        let start_local = today_local
            .and_hms_opt(0, 0, 0)
            .unwrap()
            .and_local_timezone(Local)
            .earliest()
            .map(|d| d.with_timezone(&Utc))
            .unwrap_or_else(|| Utc::now() - Duration::hours(24));
        let end_local = start_local + Duration::hours(24);
        let start_str = start_local.format("%Y-%m-%dT%H:00:00Z").to_string();
        let end_str = end_local.format("%Y-%m-%dT%H:00:00Z").to_string();

        let mut stmt = self
            .conn
            .prepare(
                "SELECT platform, COALESCE(SUM(scroll_count), 0), COALESCE(SUM(duration_sec), 0)
                 FROM local_scroll_buckets
                 WHERE bucket_hour >= ?1 AND bucket_hour < ?2
                 GROUP BY platform",
            )
            .map_err(|e| format!("scroll_breakdown: {e}"))?;

        let mut tiktok = 0u32;
        let mut yt_shorts = 0u32;
        let mut ig_reels = 0u32;
        let mut other = 0u32;
        let mut duration_sec = 0u32;

        let rows = stmt
            .query_map(params![start_str, end_str], |r| {
                Ok((
                    r.get::<_, String>(0)?,
                    r.get::<_, u32>(1)?,
                    r.get::<_, u32>(2)?,
                ))
            })
            .map_err(|e| format!("scroll_breakdown query: {e}"))?;

        for row in rows.flatten() {
            match row.0.as_str() {
                "tiktok" => tiktok += row.1,
                "yt_shorts" => yt_shorts += row.1,
                "ig_reels" => ig_reels += row.1,
                _ => other += row.1,
            }
            duration_sec += row.2;
        }

        let windows = tiktok + yt_shorts + ig_reels + other;
        let today_str = Self::today_local_date();
        let android = if self.get_setting("remote_android_scroll_date") == today_str {
            self.get_setting("remote_android_scroll_today")
                .parse()
                .unwrap_or(0)
        } else {
            0
        };

        Ok(ScrollBreakdown {
            total: windows + android,
            windows,
            android,
            tiktok,
            yt_shorts,
            ig_reels,
            other,
            duration_sec,
        })
    }

    pub fn add_task(
        &self,
        title: &str,
        is_priority: bool,
        scheduled_date: Option<&str>,
        difficulty: Option<&str>,
        exp_reward: Option<u32>,
    ) -> Result<TaskItem, String> {
        let trimmed = title.trim();
        if trimmed.is_empty() {
            return Err("Judul tugas tidak boleh kosong".to_string());
        }
        let id = Uuid::new_v4().to_string();
        let date = scheduled_date
            .map(|s| s.to_string())
            .unwrap_or_else(Self::today_local_date);
        let diff_enum = difficulty
            .map(TaskDifficulty::from_str_lossy)
            .unwrap_or(TaskDifficulty::Sedang);
        let diff_str = diff_enum.as_str().to_string();
        let reward = clamp_exp_reward(exp_reward, diff_enum.default_exp());
        let now = Utc::now().to_rfc3339();

        self.conn
            .execute(
                "INSERT INTO tasks (id, title, scheduled_date, difficulty, exp_reward, is_priority, is_completed, created_at, updated_at, deleted_at, dirty)
                 VALUES (?1, ?2, ?3, ?4, ?5, ?6, 0, ?7, ?7, NULL, 1)",
                params![id, trimmed, date, diff_str, reward, i32::from(is_priority), now],
            )
            .map_err(|e| format!("add_task: {e}"))?;

        if date <= Self::today_local_date() {
            self.recompute_day(&date)?;
        }
        Ok(TaskItem {
            id,
            title: trimmed.to_string(),
            notes: None,
            scheduled_date: date,
            difficulty: diff_str,
            exp_reward: reward,
            is_priority,
            is_completed: false,
            completed_at: None,
        })
    }

    pub fn toggle_task(&self, id: &str) -> Result<XpActionResult, String> {
        let row: Option<(i32, String, String, u32)> = self
            .conn
            .query_row(
                "SELECT is_completed, scheduled_date, title, exp_reward FROM tasks WHERE id = ?1",
                params![id],
                |r| Ok((r.get(0)?, r.get(1)?, r.get(2)?, r.get(3)?)),
            )
            .optional()
            .map_err(|e| format!("toggle_task lookup: {e}"))?;

        let Some((current, date, title, exp_reward)) = row else {
            return Err("Tugas tidak ditemukan".to_string());
        };
        let prev_level = self.get_rpg_status().level;
        let next = if current == 0 { 1 } else { 0 };
        let now_iso = Utc::now().to_rfc3339();
        let completed_at = if next == 1 {
            Some(now_iso.clone())
        } else {
            None
        };
        self.conn
            .execute(
                "UPDATE tasks SET is_completed = ?1, completed_at = ?2, updated_at = ?3, dirty = 1 WHERE id = ?4",
                params![next, completed_at, now_iso, id],
            )
            .map_err(|e| format!("toggle_task update: {e}"))?;

        let today = Self::today_local_date();
        // Selalu bersihkan entri lama dulu agar mustahil terjadi double-claim XP
        self.delete_xp_for_source("task", id)?;
        let exp_delta = if next == 1 {
            self.record_xp_entry("task", id, &title, exp_reward, &today)?;
            exp_reward as i32
        } else {
            -(exp_reward as i32)
        };

        if date <= today {
            self.recompute_day(&date)?;
        }
        if date != today {
            self.recompute_day(&today)?;
        }

        let after = self.get_rpg_status();
        Ok(XpActionResult {
            is_completed: next == 1,
            exp_delta,
            leveled_up: after.level > prev_level,
            new_level: after.level,
            new_title: after.title,
            new_rank: after.rank_badge,
        })
    }

    pub fn delete_task(&self, id: &str) -> Result<(), String> {
        let date: Option<String> = self
            .conn
            .query_row(
                "SELECT scheduled_date FROM tasks WHERE id = ?1",
                params![id],
                |r| r.get(0),
            )
            .optional()
            .map_err(|e| format!("delete_task lookup: {e}"))?;

        let now_iso = Utc::now().to_rfc3339();
        self.delete_xp_for_source("task", id)?;
        self.conn
            .execute(
                "UPDATE tasks SET deleted_at = ?1, updated_at = ?1, is_completed = 0, completed_at = NULL, dirty = 1 WHERE id = ?2",
                params![now_iso, id],
            )
            .map_err(|e| format!("delete_task: {e}"))?;

        let today = Self::today_local_date();
        if let Some(d) = date {
            if d <= today {
                self.recompute_day(&d)?;
            }
        }
        self.recompute_day(&today)?;
        Ok(())
    }

    pub fn list_tasks_for_date(&self, date: &str) -> Result<Vec<TaskItem>, String> {
        let mut stmt = self
            .conn
            .prepare(
                "SELECT id, title, notes, scheduled_date, difficulty, exp_reward, is_priority, is_completed, completed_at
                 FROM tasks
                 WHERE scheduled_date = ?1 AND deleted_at IS NULL
                 ORDER BY is_completed ASC, is_priority DESC, exp_reward DESC, created_at ASC",
            )
            .map_err(|e| format!("list_tasks: {e}"))?;

        let rows = stmt
            .query_map(params![date], |r| {
                Ok(TaskItem {
                    id: r.get(0)?,
                    title: r.get(1)?,
                    notes: r.get(2)?,
                    scheduled_date: r.get(3)?,
                    difficulty: r.get(4)?,
                    exp_reward: r.get(5)?,
                    is_priority: r.get::<_, i32>(6)? != 0,
                    is_completed: r.get::<_, i32>(7)? != 0,
                    completed_at: r.get(8)?,
                })
            })
            .map_err(|e| format!("list_tasks query: {e}"))?;

        Ok(rows.flatten().collect())
    }

    pub fn start_focus(&self, target_minutes: u32, task_id: Option<String>) -> Result<FocusSession, String> {
        let mins = target_minutes.clamp(1, 240);
        let now = Utc::now().to_rfc3339();
        // Close any stale active focus session first
        self.conn
            .execute(
                "UPDATE focus_sessions SET status = 'aborted', ended_at = ?1, dirty = 1 WHERE status = 'active'",
                params![now],
            )
            .map_err(|e| format!("abort previous focus: {e}"))?;

        let id = Uuid::new_v4().to_string();
        self.conn
            .execute(
                "INSERT INTO focus_sessions (id, task_id, target_minutes, status, started_at, dirty)
                 VALUES (?1, ?2, ?3, 'active', ?4, 1)",
                params![id, task_id, mins, now],
            )
            .map_err(|e| format!("start_focus: {e}"))?;

        Ok(FocusSession {
            id,
            task_id,
            target_minutes: mins,
            status: "active".to_string(),
            started_at: now,
            ended_at: None,
            remaining_sec: i64::from(mins) * 60,
        })
    }

    pub fn finish_focus(&self, completed: bool) -> Result<XpActionResult, String> {
        let prev_level = self.get_rpg_status().level;
        let active: Option<(String, u32)> = self
            .conn
            .query_row(
                "SELECT id, target_minutes FROM focus_sessions WHERE status = 'active' ORDER BY started_at DESC LIMIT 1",
                [],
                |r| Ok((r.get(0)?, r.get(1)?)),
            )
            .optional()
            .map_err(|e| format!("finish_focus lookup: {e}"))?;

        let now = Utc::now().to_rfc3339();
        let status = if completed { "completed" } else { "aborted" };
        self.conn
            .execute(
                "UPDATE focus_sessions SET status = ?1, ended_at = ?2, dirty = 1 WHERE status = 'active'",
                params![status, now],
            )
            .map_err(|e| format!("finish_focus: {e}"))?;

        let today = Self::today_local_date();
        let mut exp_delta = 0i32;
        if completed {
            if let Some((sid, mins)) = active {
                let reward = focus_exp_reward(mins);
                self.delete_xp_for_source("focus", &sid)?;
                self.record_xp_entry(
                    "focus",
                    &sid,
                    &format!("Sesi fokus {mins} menit"),
                    reward,
                    &today,
                )?;
                exp_delta = reward as i32;
            }
        }

        self.recompute_day(&today)?;
        let after = self.get_rpg_status();
        Ok(XpActionResult {
            is_completed: completed,
            exp_delta,
            leveled_up: after.level > prev_level,
            new_level: after.level,
            new_title: after.title,
            new_rank: after.rank_badge,
        })
    }

    pub fn get_active_focus(&self) -> Result<Option<FocusSession>, String> {
        let row: Option<FocusSession> = self
            .conn
            .query_row(
                "SELECT id, task_id, target_minutes, status, started_at, ended_at
                 FROM focus_sessions
                 WHERE status = 'active'
                 ORDER BY started_at DESC
                 LIMIT 1",
                [],
                |r| {
                    Ok(FocusSession {
                        id: r.get(0)?,
                        task_id: r.get(1)?,
                        target_minutes: r.get(2)?,
                        status: r.get(3)?,
                        started_at: r.get(4)?,
                        ended_at: r.get(5)?,
                        remaining_sec: 0,
                    })
                },
            )
            .optional()
            .map_err(|e| format!("get_active_focus: {e}"))?;

        let Some(mut session) = row else {
            return Ok(None);
        };

        let elapsed = DateTime::parse_from_rfc3339(&session.started_at)
            .map(|dt| (Utc::now() - dt.with_timezone(&Utc)).num_seconds())
            .unwrap_or(0);
        let remaining = (i64::from(session.target_minutes) * 60) - elapsed;

        if remaining <= 0 {
            self.finish_focus(true)?;
            return Ok(None);
        }

        session.remaining_sec = remaining;
        Ok(Some(session))
    }

    pub fn list_suggestions(&self) -> Result<Vec<ActivitySuggestion>, String> {
        let mut stmt = self
            .conn
            .prepare(
                "SELECT id, title, category, exp_reward, times_chosen
                 FROM activity_suggestions
                 WHERE is_active = 1
                 ORDER BY exp_reward DESC, times_chosen ASC, title ASC",
            )
            .map_err(|e| format!("list_suggestions: {e}"))?;

        let rows = stmt
            .query_map([], |r| {
                Ok(ActivitySuggestion {
                    id: r.get(0)?,
                    title: r.get(1)?,
                    category: r.get(2)?,
                    exp_reward: r.get(3)?,
                    times_chosen: r.get(4)?,
                })
            })
            .map_err(|e| format!("list_suggestions query: {e}"))?;

        Ok(rows.flatten().collect())
    }

    pub fn add_suggestion(
        &self,
        title: &str,
        category: &str,
        exp_reward: Option<u32>,
    ) -> Result<ActivitySuggestion, String> {
        let trimmed = title.trim();
        if trimmed.is_empty() {
            return Err("Aktivitas tidak boleh kosong".to_string());
        }
        let cat = match category {
            "fisik" | "belajar" | "hobi" | "sosial" | "istirahat" => category,
            _ => "lainnya",
        };
        let reward = clamp_exp_reward(exp_reward, DEFAULT_ACTIVITY_EXP);
        let id = Uuid::new_v4().to_string();
        self.conn
            .execute(
                "INSERT INTO activity_suggestions (id, title, category, exp_reward) VALUES (?1, ?2, ?3, ?4)",
                params![id, trimmed, cat, reward],
            )
            .map_err(|e| format!("add_suggestion: {e}"))?;
        Ok(ActivitySuggestion {
            id,
            title: trimmed.to_string(),
            category: cat.to_string(),
            exp_reward: reward,
            times_chosen: 0,
        })
    }

    pub fn choose_suggestion(&self, id: &str) -> Result<XpActionResult, String> {
        let found: Option<(String, u32)> = self
            .conn
            .query_row(
                "SELECT title, exp_reward FROM activity_suggestions WHERE id = ?1",
                params![id],
                |r| Ok((r.get(0)?, r.get(1)?)),
            )
            .optional()
            .map_err(|e| format!("choose_suggestion lookup: {e}"))?;

        let Some((title, reward)) = found else {
            return Err("Aktivitas tidak ditemukan".to_string());
        };
        let prev_level = self.get_rpg_status().level;
        self.conn
            .execute(
                "UPDATE activity_suggestions SET times_chosen = times_chosen + 1 WHERE id = ?1",
                params![id],
            )
            .map_err(|e| format!("choose_suggestion: {e}"))?;

        let today = Self::today_local_date();
        self.record_xp_entry("activity", id, &title, reward, &today)?;
        self.recompute_day(&today)?;

        let after = self.get_rpg_status();
        Ok(XpActionResult {
            is_completed: true,
            exp_delta: reward as i32,
            leveled_up: after.level > prev_level,
            new_level: after.level,
            new_title: after.title,
            new_rank: after.rank_badge,
        })
    }

    pub fn pick_suggestion(&self) -> Option<ActivitySuggestion> {
        let list = self.list_suggestions().ok()?;
        if list.is_empty() {
            return None;
        }
        let idx = (Utc::now().timestamp().unsigned_abs() as usize) % list.len();
        list.get(idx).cloned()
    }

    pub fn recompute_day(&self, score_date: &str) -> Result<DayEvaluation, String> {
        let today = Self::today_local_date();
        let scroll = if score_date == today {
            self.get_today_scroll_breakdown()?
        } else {
            ScrollBreakdown {
                total: 0,
                windows: 0,
                android: 0,
                tiktok: 0,
                yt_shorts: 0,
                ig_reels: 0,
                other: 0,
                duration_sec: 0,
            }
        };

        let (tasks_total, tasks_completed): (u32, u32) = self
            .conn
            .query_row(
                "SELECT COUNT(*), COALESCE(SUM(CASE WHEN is_completed = 1 THEN 1 ELSE 0 END), 0)
                 FROM tasks WHERE scheduled_date = ?1 AND deleted_at IS NULL",
                params![score_date],
                |r| Ok((r.get(0)?, r.get(1)?)),
            )
            .unwrap_or((0, 0));

        let focus_completed: u32 = self
            .conn
            .query_row(
                "SELECT COUNT(*) FROM focus_sessions
                 WHERE status = 'completed' AND substr(started_at, 1, 10) = ?1",
                params![score_date],
                |r| r.get(0),
            )
            .unwrap_or(0);

        let limit = self.daily_scroll_limit();
        let max_frozen = self.max_frozen_days();
        let exp_target = self.daily_exp_target();
        let (task_exp, activity_exp, focus_exp) = self.daily_exp_breakdown(score_date);
        let daily_exp_earned = task_exp + activity_exp + focus_exp;

        let prev_snapshot = self.previous_day_snapshot(score_date);
        let metrics = DayMetrics {
            total_scroll: scroll.total,
            daily_scroll_limit: limit,
            tasks_total,
            tasks_completed,
            focus_sessions_completed: focus_completed,
            daily_exp_earned,
            daily_exp_target: exp_target,
        };
        let flame = evaluate_flame(&metrics, DEFAULT_BERAPI_TASK_RATIO);
        let eval = transition_streak(prev_snapshot, flame, max_frozen);

        self.conn
            .execute(
                "INSERT INTO daily_scores (
                    score_date, total_scroll, android_scroll, windows_scroll, daily_scroll_limit,
                    tasks_total, tasks_completed, focus_sessions_completed,
                    daily_exp_earned, daily_exp_target,
                    flame_level, streak_state, streak_count, frozen_days_consecutive, mascot_state, updated_at
                 ) VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, ?9, ?10, ?11, ?12, ?13, ?14, ?15, ?16)
                 ON CONFLICT(score_date) DO UPDATE SET
                    total_scroll = excluded.total_scroll,
                    android_scroll = excluded.android_scroll,
                    windows_scroll = excluded.windows_scroll,
                    daily_scroll_limit = excluded.daily_scroll_limit,
                    tasks_total = excluded.tasks_total,
                    tasks_completed = excluded.tasks_completed,
                    focus_sessions_completed = excluded.focus_sessions_completed,
                    daily_exp_earned = excluded.daily_exp_earned,
                    daily_exp_target = excluded.daily_exp_target,
                    flame_level = excluded.flame_level,
                    streak_state = excluded.streak_state,
                    streak_count = excluded.streak_count,
                    frozen_days_consecutive = excluded.frozen_days_consecutive,
                    mascot_state = excluded.mascot_state,
                    updated_at = excluded.updated_at",
                params![
                    score_date,
                    scroll.total,
                    scroll.android,
                    scroll.windows,
                    limit,
                    tasks_total,
                    tasks_completed,
                    focus_completed,
                    daily_exp_earned,
                    exp_target,
                    eval.flame_level.as_str(),
                    eval.streak_state.as_str(),
                    eval.streak_count,
                    eval.frozen_days,
                    eval.mascot_state.as_str(),
                    Utc::now().to_rfc3339(),
                ],
            )
            .map_err(|e| format!("save daily_scores: {e}"))?;

        Ok(eval)
    }

    fn previous_day_snapshot(&self, score_date: &str) -> StreakSnapshot {
        let Some(date) = NaiveDate::parse_from_str(score_date, "%Y-%m-%d").ok() else {
            return StreakSnapshot { streak_count: 0, frozen_days: 0 };
        };
        let prev_date = (date - Duration::days(1)).format("%Y-%m-%d").to_string();
        self.conn
            .query_row(
                "SELECT streak_count, frozen_days_consecutive FROM daily_scores WHERE score_date = ?1",
                params![prev_date],
                |r| {
                    Ok(StreakSnapshot {
                        streak_count: r.get(0)?,
                        frozen_days: r.get(1)?,
                    })
                },
            )
            .unwrap_or(StreakSnapshot {
                streak_count: 0,
                frozen_days: 0,
            })
    }

    pub fn compute_alert_level(total_scroll: u32, daily_limit: u32, focus_active: bool) -> &'static str {
        if focus_active {
            return "blocked";
        }
        if daily_limit == 0 {
            return if total_scroll > 0 { "blocked" } else { "none" };
        }
        if total_scroll >= daily_limit {
            "blocked"
        } else if (total_scroll as f64) / (daily_limit as f64) >= 0.80 {
            "warn_80"
        } else {
            "none"
        }
    }

    pub fn get_extension_state(&self) -> Result<ExtensionStateResponse, String> {
        let today = Self::today_local_date();
        let eval = self.recompute_day(&today)?;
        let scroll = self.get_today_scroll_breakdown()?;
        let limit = self.daily_scroll_limit();
        let active_focus = self.get_active_focus()?;
        let focus_active = active_focus.is_some();
        let focus_remaining_sec = active_focus.as_ref().map(|f| f.remaining_sec).unwrap_or(0);
        let alert_level = Self::compute_alert_level(scroll.total, limit, focus_active);
        let scroll_ratio = if limit > 0 {
            scroll.total as f64 / limit as f64
        } else {
            1.0
        };
        let live_mascot = resolve_live_mascot(
            &eval,
            focus_active,
            scroll_ratio,
            false,
            scroll.total > 0 || focus_active,
        );
        let rpg = self.get_rpg_status();

        Ok(ExtensionStateResponse {
            today_total_scroll: scroll.total,
            windows_scroll: scroll.windows,
            android_scroll: scroll.android,
            tiktok_scroll: scroll.tiktok,
            yt_shorts_scroll: scroll.yt_shorts,
            ig_reels_scroll: scroll.ig_reels,
            daily_limit: limit,
            focus_mode_active: focus_active,
            focus_remaining_sec,
            alert_level: alert_level.to_string(),
            mascot_state: live_mascot.as_str().to_string(),
            rpg_level: rpg.level,
            rpg_title: rpg.title,
            daily_exp_earned: rpg.daily_exp_earned,
            daily_exp_target: rpg.daily_exp_target,
            custom_blocked_domains: self.get_custom_blocked_domains(),
            suggested_activity: self.pick_suggestion(),
        })
    }

    pub fn get_dashboard(&self, just_completed_task: bool) -> Result<DashboardPayload, String> {
        let today = Self::today_local_date();
        let eval = self.recompute_day(&today)?;
        let scroll = self.get_today_scroll_breakdown()?;
        let limit = self.daily_scroll_limit();
        let tasks = self.list_tasks_for_date(&today)?;
        let active_focus = self.get_active_focus()?;
        let focus_active = active_focus.is_some();
        let alert_level = Self::compute_alert_level(scroll.total, limit, focus_active);
        let scroll_ratio = if limit > 0 {
            scroll.total as f64 / limit as f64
        } else {
            1.0
        };
        let any_activity =
            scroll.total > 0 || tasks.iter().any(|t| t.is_completed) || focus_active;
        let mascot = resolve_live_mascot(
            &eval,
            focus_active,
            scroll_ratio,
            just_completed_task,
            any_activity,
        );

        let scroll_exceeded = limit > 0 && scroll.total > limit;
        let microcopy = mascot_microcopy(mascot, eval.streak_count, eval.frozen_days, scroll_exceeded);
        let rpg = self.get_rpg_status();
        let suggestions = self.list_suggestions()?;
        let highlighted_suggestion = self.pick_suggestion();
        let history_14d = self.get_history(14)?;
        let today_note = self.get_day_note(&today)?;
        let upcoming = self.list_upcoming_items(10)?;

        Ok(DashboardPayload {
            today_date: today,
            mascot_state: mascot.as_str().to_string(),
            mascot_microcopy: microcopy,
            flame_level: eval.flame_level.as_str().to_string(),
            streak_state: eval.streak_state.as_str().to_string(),
            streak_count: eval.streak_count,
            frozen_days: eval.frozen_days,
            alert_level: alert_level.to_string(),
            rpg,
            scroll,
            tasks,
            today_note,
            upcoming,
            active_focus,
            suggestions,
            highlighted_suggestion,
            history_14d,
            storage: self.get_storage_summary(),
            settings: self.public_settings(),
        })
    }

    pub fn get_day_note(&self, note_date: &str) -> Result<String, String> {
        let found: Option<String> = self
            .conn
            .query_row(
                "SELECT content FROM daily_notes WHERE note_date = ?1",
                params![note_date],
                |r| r.get(0),
            )
            .optional()
            .map_err(|e| format!("get_day_note: {e}"))?;
        Ok(found.unwrap_or_default())
    }

    pub fn save_day_note(&self, note_date: &str, content: &str) -> Result<String, String> {
        if NaiveDate::parse_from_str(note_date, "%Y-%m-%d").is_err() {
            return Err("Format tanggal harus YYYY-MM-DD".to_string());
        }
        let trimmed = content.trim();
        if trimmed.is_empty() {
            self.conn
                .execute("DELETE FROM daily_notes WHERE note_date = ?1", params![note_date])
                .map_err(|e| format!("delete_day_note: {e}"))?;
            return Ok(String::new());
        }
        let now = Utc::now().to_rfc3339();
        self.conn
            .execute(
                "INSERT INTO daily_notes (note_date, content, updated_at, dirty)
                 VALUES (?1, ?2, ?3, 1)
                 ON CONFLICT(note_date) DO UPDATE SET
                   content = excluded.content,
                   updated_at = excluded.updated_at,
                   dirty = 1",
                params![note_date, trimmed, now],
            )
            .map_err(|e| format!("save_day_note: {e}"))?;
        Ok(trimmed.to_string())
    }

    pub fn get_score_for_date(&self, score_date: &str) -> Option<DailyHistoryEntry> {
        self.conn
            .query_row(
                "SELECT score_date, total_scroll, android_scroll, windows_scroll,
                        tasks_completed, tasks_total, daily_exp_earned, daily_exp_target,
                        flame_level, streak_state, streak_count, frozen_days_consecutive, mascot_state
                 FROM daily_scores WHERE score_date = ?1",
                params![score_date],
                |r| {
                    Ok(DailyHistoryEntry {
                        score_date: r.get(0)?,
                        total_scroll: r.get(1)?,
                        android_scroll: r.get(2)?,
                        windows_scroll: r.get(3)?,
                        tasks_completed: r.get(4)?,
                        tasks_total: r.get(5)?,
                        daily_exp_earned: r.get(6)?,
                        daily_exp_target: r.get(7)?,
                        flame_level: r.get(8)?,
                        streak_state: r.get(9)?,
                        streak_count: r.get(10)?,
                        frozen_days: r.get(11)?,
                        mascot_state: r.get(12)?,
                    })
                },
            )
            .ok()
    }

    pub fn get_day_detail(&self, date: &str) -> Result<DayDetailPayload, String> {
        if NaiveDate::parse_from_str(date, "%Y-%m-%d").is_err() {
            return Err("Format tanggal harus YYYY-MM-DD".to_string());
        }
        let today = Self::today_local_date();
        let is_today = date == today;
        let is_future = date > today.as_str();
        if is_today {
            let _ = self.recompute_day(&today);
        }
        let score = self.get_score_for_date(date);
        let tasks = self.list_tasks_for_date(date)?;
        let note = self.get_day_note(date)?;
        Ok(DayDetailPayload {
            date: date.to_string(),
            is_today,
            is_future,
            score,
            tasks,
            note,
        })
    }

    pub fn get_calendar_month(&self, year: i32, month: u32) -> Result<CalendarMonthPayload, String> {
        let first_day = NaiveDate::from_ymd_opt(year, month, 1)
            .ok_or_else(|| format!("Bulan tidak valid: {year}-{month}"))?;
        let next_month = if month == 12 {
            NaiveDate::from_ymd_opt(year + 1, 1, 1)
        } else {
            NaiveDate::from_ymd_opt(year, month + 1, 1)
        }
        .ok_or_else(|| "Gagal menghitung akhir bulan".to_string())?;
        let days_in_month = (next_month - first_day).num_days() as u32;
        let first_weekday_mon0 = first_day.weekday().num_days_from_monday();

        let today = Self::today_local_date();
        let start_str = format!("{year:04}-{month:02}-01");
        let end_str = format!("{year:04}-{month:02}-{days_in_month:02}");
        if today >= start_str && today <= end_str {
            let _ = self.recompute_day(&today);
        }

        let mut days = Vec::with_capacity(days_in_month as usize);
        for d in 1..=days_in_month {
            let date_str = format!("{year:04}-{month:02}-{d:02}");
            let score = self.get_score_for_date(&date_str);
            let tasks = self.list_tasks_for_date(&date_str)?;
            let note = self.get_day_note(&date_str)?;

            let tasks_total = tasks.len() as u32;
            let tasks_completed = tasks.iter().filter(|t| t.is_completed).count() as u32;
            let has_priority_task = tasks.iter().any(|t| t.is_priority && !t.is_completed);
            let first_task_title = tasks
                .iter()
                .find(|t| !t.is_completed)
                .or_else(|| tasks.first())
                .map(|t| t.title.clone());
            let note_preview = if note.is_empty() {
                None
            } else {
                let first_line = note.lines().next().unwrap_or("").trim();
                Some(first_line.chars().take(42).collect())
            };

            let (
                flame_level,
                streak_state,
                mascot_state,
                total_scroll,
                windows_scroll,
                android_scroll,
                frozen_days,
                daily_exp_earned,
                daily_exp_target,
            ) = if let Some(s) = score {
                (
                    Some(s.flame_level),
                    Some(s.streak_state),
                    Some(s.mascot_state),
                    s.total_scroll,
                    s.windows_scroll,
                    s.android_scroll,
                    s.frozen_days,
                    s.daily_exp_earned,
                    s.daily_exp_target,
                )
            } else {
                (None, None, None, 0, 0, 0, 0, 0, self.daily_exp_target())
            };

            days.push(CalendarDaySummary {
                is_today: date_str == today,
                is_future: date_str > today,
                date: date_str,
                day_of_month: d,
                flame_level,
                streak_state,
                mascot_state,
                total_scroll,
                windows_scroll,
                android_scroll,
                frozen_days,
                tasks_total,
                tasks_completed,
                daily_exp_earned,
                daily_exp_target,
                has_priority_task,
                first_task_title,
                note_preview,
            });
        }

        Ok(CalendarMonthPayload {
            year,
            month,
            days_in_month,
            first_weekday_mon0,
            days,
        })
    }

    pub fn list_upcoming_items(&self, limit: usize) -> Result<Vec<UpcomingItem>, String> {
        let today = Self::today_local_date();
        let mut items = Vec::new();

        let mut t_stmt = self
            .conn
            .prepare(
                "SELECT id, title, scheduled_date, difficulty, exp_reward, is_priority, is_completed
                 FROM tasks
                 WHERE scheduled_date > ?1 AND deleted_at IS NULL
                 ORDER BY scheduled_date ASC, is_priority DESC, exp_reward DESC, created_at ASC
                 LIMIT ?2",
            )
            .map_err(|e| format!("upcoming tasks: {e}"))?;

        let t_rows = t_stmt
            .query_map(params![today, limit as i64], |r| {
                Ok(UpcomingItem {
                    id: r.get(0)?,
                    title: r.get(1)?,
                    date: r.get(2)?,
                    difficulty: r.get(3)?,
                    exp_reward: r.get(4)?,
                    is_priority: r.get::<_, i32>(5)? != 0,
                    is_completed: r.get::<_, i32>(6)? != 0,
                    kind: "task".to_string(),
                })
            })
            .map_err(|e| format!("upcoming tasks query: {e}"))?;
        items.extend(t_rows.flatten());

        let mut n_stmt = self
            .conn
            .prepare(
                "SELECT note_date, content
                 FROM daily_notes
                 WHERE note_date > ?1
                 ORDER BY note_date ASC
                 LIMIT ?2",
            )
            .map_err(|e| format!("upcoming notes: {e}"))?;

        let n_rows = n_stmt
            .query_map(params![today, limit as i64], |r| {
                let d: String = r.get(0)?;
                let c: String = r.get(1)?;
                let first_line: String = c.lines().next().unwrap_or("").trim().chars().take(120).collect();
                Ok(UpcomingItem {
                    id: format!("note-{d}"),
                    title: first_line,
                    date: d,
                    difficulty: String::new(),
                    exp_reward: 0,
                    is_priority: false,
                    is_completed: false,
                    kind: "note".to_string(),
                })
            })
            .map_err(|e| format!("upcoming notes query: {e}"))?;
        items.extend(n_rows.flatten());

        items.sort_by(|a, b| a.date.cmp(&b.date).then_with(|| a.kind.cmp(&b.kind)));
        items.truncate(limit);
        Ok(items)
    }

    pub fn get_history(&self, days: usize) -> Result<Vec<DailyHistoryEntry>, String> {
        let mut stmt = self
            .conn
            .prepare(
                "SELECT score_date, total_scroll, android_scroll, windows_scroll,
                        tasks_completed, tasks_total, daily_exp_earned, daily_exp_target,
                        flame_level, streak_state, streak_count, frozen_days_consecutive, mascot_state
                 FROM daily_scores
                 ORDER BY score_date DESC
                 LIMIT ?1",
            )
            .map_err(|e| format!("get_history: {e}"))?;

        let rows = stmt
            .query_map(params![days as i64], |r| {
                Ok(DailyHistoryEntry {
                    score_date: r.get(0)?,
                    total_scroll: r.get(1)?,
                    android_scroll: r.get(2)?,
                    windows_scroll: r.get(3)?,
                    tasks_completed: r.get(4)?,
                    tasks_total: r.get(5)?,
                    daily_exp_earned: r.get(6)?,
                    daily_exp_target: r.get(7)?,
                    flame_level: r.get(8)?,
                    streak_state: r.get(9)?,
                    streak_count: r.get(10)?,
                    frozen_days: r.get(11)?,
                    mascot_state: r.get(12)?,
                })
            })
            .map_err(|e| format!("get_history query: {e}"))?;

        let mut list: Vec<DailyHistoryEntry> = rows.flatten().collect();
        list.reverse();
        Ok(list)
    }

    pub fn get_custom_blocked_domains(&self) -> Vec<String> {
        let raw = self.get_setting("custom_blocked_domains_json");
        let parsed: Vec<String> = serde_json::from_str(&raw).unwrap_or_default();
        let mut out = Vec::new();
        for item in parsed {
            if let Some(clean) = normalize_domain(&item) {
                if !out.contains(&clean) && out.len() < 30 {
                    out.push(clean);
                }
            }
        }
        out
    }

    pub fn set_custom_blocked_domains(&self, raw_domains: &[String]) -> Result<Vec<String>, String> {
        let mut out = Vec::new();
        for item in raw_domains {
            if let Some(clean) = normalize_domain(item) {
                if !out.contains(&clean) && out.len() < 30 {
                    out.push(clean);
                }
            }
        }
        let json = serde_json::to_string(&out).map_err(|e| format!("serialize domains: {e}"))?;
        self.set_setting("custom_blocked_domains_json", &json)?;
        Ok(out)
    }

    pub fn record_extension_heartbeat(&self) {
        let _ = self.set_setting("extension_last_seen_at", &Utc::now().to_rfc3339());
    }

    fn extension_connection_status(&self) -> (bool, Option<String>) {
        let raw = self.get_setting("extension_last_seen_at");
        if raw.trim().is_empty() {
            return (false, None);
        }
        let connected = DateTime::parse_from_rfc3339(&raw)
            .map(|dt| (Utc::now() - dt.with_timezone(&Utc)).num_seconds() <= 120)
            .unwrap_or(false);
        (connected, Some(raw))
    }

    pub fn public_settings(&self) -> PublicSettings {
        let last_sync = self.get_setting("last_sync_at");
        let saved_cid = self.get_setting("gdrive_client_id");
        let embedded = crate::gdrive::embedded_google_client_id().is_some();
        let connected = !self.get_setting("gdrive_refresh_token").is_empty()
            || !self.get_setting("gdrive_access_token").is_empty();
        let tasks_active: i64 = self
            .conn
            .query_row("SELECT COUNT(*) FROM tasks WHERE deleted_at IS NULL", [], |r| r.get(0))
            .unwrap_or(0);
        let onboarding_completed = self.get_setting("onboarding_completed") == "1"
            || connected
            || tasks_active > 0;
        let (extension_connected, extension_last_seen_at) = self.extension_connection_status();
        PublicSettings {
            device_id: self.get_setting("device_id"),
            device_name: self.get_setting("device_name"),
            local_token: self.get_setting("local_token"),
            loopback_port: self.loopback_port,
            daily_scroll_limit: self.daily_scroll_limit(),
            daily_exp_target: self.daily_exp_target(),
            max_frozen_days: self.max_frozen_days(),
            mascot_name: self.get_setting("mascot_name"),
            gdrive_connected: connected,
            gdrive_email: self.get_setting("gdrive_email"),
            gdrive_name: self.get_setting("gdrive_name"),
            gdrive_client_id: saved_cid.clone(),
            gdrive_client_configured: !saved_cid.trim().is_empty() || embedded,
            gdrive_embedded_client: embedded,
            onboarding_completed,
            last_sync_at: if last_sync.is_empty() { None } else { Some(last_sync) },
            custom_blocked_domains: self.get_custom_blocked_domains(),
            extension_connected,
            extension_last_seen_at,
        }
    }

    pub fn get_storage_summary(&self) -> StorageSummary {
        let (local_db_path, local_db_size_kb) = match &self.db_path {
            Some(p) => {
                let bytes = std::fs::metadata(p).map(|m| m.len()).unwrap_or(0);
                (p.to_string_lossy().to_string(), bytes.div_ceil(1024))
            }
            None => (":memory:".to_string(), 0),
        };
        let tasks_count: u32 = self
            .conn
            .query_row("SELECT COUNT(*) FROM tasks WHERE deleted_at IS NULL", [], |r| r.get(0))
            .unwrap_or(0);
        let notes_count: u32 = self
            .conn
            .query_row("SELECT COUNT(*) FROM daily_notes", [], |r| r.get(0))
            .unwrap_or(0);
        let xp_entries_count: u32 = self
            .conn
            .query_row("SELECT COUNT(*) FROM xp_ledger", [], |r| r.get(0))
            .unwrap_or(0);
        let cloud_files: Vec<CloudFileInfo> =
            serde_json::from_str(&self.get_setting("gdrive_cloud_files_json")).unwrap_or_default();
        let synced_devices: Vec<String> =
            serde_json::from_str(&self.get_setting("gdrive_synced_devices_json")).unwrap_or_default();

        StorageSummary {
            local_db_path,
            local_db_size_kb,
            tasks_count,
            notes_count,
            xp_entries_count,
            cloud_files,
            synced_devices,
        }
    }

    pub fn export_local_backup_json(&self) -> Result<String, String> {
        let snap = self.export_shared_state()?;
        serde_json::to_string_pretty(&snap).map_err(|e| format!("export backup json: {e}"))
    }

    pub fn import_local_backup_json(&self, raw_json: &str) -> Result<String, String> {
        let remote: SharedStateSnapshot =
            serde_json::from_str(raw_json).map_err(|e| format!("Berkas cadangan JSON tidak valid: {e}"))?;
        let local = self.export_shared_state()?;
        let merged = crate::gdrive::merge_shared_state(&local, &remote);
        self.apply_merged_shared_state(&merged)?;
        let active_tasks = merged.tasks.iter().filter(|t| t.deleted_at.is_none()).count();
        Ok(format!(
            "Cadangan dipulihkan ({active_tasks} quest, {} catatan, {} riwayat XP).",
            merged.daily_notes.len(),
            merged.xp_ledger.len()
        ))
    }

    pub fn export_device_scroll_snapshot(&self) -> Result<DeviceScrollSnapshot, String> {
        let cutoff = (Utc::now() - Duration::days(14))
            .format("%Y-%m-%dT%H:00:00Z")
            .to_string();
        let mut stmt = self
            .conn
            .prepare(
                "SELECT platform, bucket_hour, scroll_count, duration_sec
                 FROM local_scroll_buckets
                 WHERE bucket_hour >= ?1
                 ORDER BY bucket_hour ASC",
            )
            .map_err(|e| format!("export_buckets: {e}"))?;
        let rows = stmt
            .query_map(params![cutoff], |r| {
                Ok(ScrollBucketRecord {
                    platform: r.get(0)?,
                    bucket_hour: r.get(1)?,
                    scroll_count: r.get(2)?,
                    duration_sec: r.get(3)?,
                })
            })
            .map_err(|e| format!("export_buckets query: {e}"))?;

        Ok(DeviceScrollSnapshot {
            schema_version: 1,
            device_id: self.get_setting("device_id"),
            device_name: self.get_setting("device_name"),
            os_type: "windows".to_string(),
            updated_at: Utc::now().to_rfc3339(),
            buckets: rows.flatten().collect(),
        })
    }

    pub fn export_shared_state(&self) -> Result<SharedStateSnapshot, String> {
        let mut t_stmt = self
            .conn
            .prepare(
                "SELECT id, title, notes, scheduled_date, difficulty, exp_reward,
                        is_priority, is_completed, completed_at, created_at, updated_at, deleted_at
                 FROM tasks",
            )
            .map_err(|e| format!("export_tasks: {e}"))?;
        let tasks: Vec<SyncTaskRecord> = t_stmt
            .query_map([], |r| {
                Ok(SyncTaskRecord {
                    id: r.get(0)?,
                    title: r.get(1)?,
                    notes: r.get(2)?,
                    scheduled_date: r.get(3)?,
                    difficulty: r.get(4)?,
                    exp_reward: r.get(5)?,
                    is_priority: r.get::<_, i32>(6)? != 0,
                    is_completed: r.get::<_, i32>(7)? != 0,
                    completed_at: r.get(8)?,
                    created_at: r.get(9)?,
                    updated_at: r.get(10)?,
                    deleted_at: r.get(11)?,
                })
            })
            .map_err(|e| format!("export_tasks query: {e}"))?
            .flatten()
            .collect();

        let mut n_stmt = self
            .conn
            .prepare("SELECT note_date, content, updated_at FROM daily_notes")
            .map_err(|e| format!("export_notes: {e}"))?;
        let daily_notes: Vec<SyncNoteRecord> = n_stmt
            .query_map([], |r| {
                Ok(SyncNoteRecord {
                    note_date: r.get(0)?,
                    content: r.get(1)?,
                    updated_at: r.get(2)?,
                })
            })
            .map_err(|e| format!("export_notes query: {e}"))?
            .flatten()
            .collect();

        let mut s_stmt = self
            .conn
            .prepare(
                "SELECT id, title, category, exp_reward, times_chosen
                 FROM activity_suggestions WHERE is_active = 1",
            )
            .map_err(|e| format!("export_suggestions: {e}"))?;
        let activity_suggestions: Vec<SyncSuggestionRecord> = s_stmt
            .query_map([], |r| {
                Ok(SyncSuggestionRecord {
                    id: r.get(0)?,
                    title: r.get(1)?,
                    category: r.get(2)?,
                    exp_reward: r.get(3)?,
                    times_chosen: r.get(4)?,
                })
            })
            .map_err(|e| format!("export_suggestions query: {e}"))?
            .flatten()
            .collect();

        let mut x_stmt = self
            .conn
            .prepare(
                "SELECT id, source_type, source_id, title, exp_amount, earned_date, created_at
                 FROM xp_ledger",
            )
            .map_err(|e| format!("export_xp: {e}"))?;
        let xp_ledger: Vec<SyncXpRecord> = x_stmt
            .query_map([], |r| {
                Ok(SyncXpRecord {
                    id: r.get(0)?,
                    source_type: r.get(1)?,
                    source_id: r.get(2)?,
                    title: r.get(3)?,
                    exp_amount: r.get(4)?,
                    earned_date: r.get(5)?,
                    created_at: r.get(6)?,
                })
            })
            .map_err(|e| format!("export_xp query: {e}"))?
            .flatten()
            .collect();

        Ok(SharedStateSnapshot {
            schema_version: 1,
            updated_at: Utc::now().to_rfc3339(),
            daily_scroll_limit: self.daily_scroll_limit(),
            daily_exp_target: self.daily_exp_target(),
            settings_updated_at: self.get_setting("settings_updated_at"),
            tasks,
            daily_notes,
            activity_suggestions,
            xp_ledger,
        })
    }

    pub fn apply_merged_shared_state(&self, merged: &SharedStateSnapshot) -> Result<(), String> {
        self.set_setting("daily_scroll_limit", &merged.daily_scroll_limit.to_string())?;
        self.set_setting(
            "daily_exp_target",
            &merged.daily_exp_target.clamp(10, 10_000).to_string(),
        )?;
        if !merged.settings_updated_at.is_empty() {
            self.set_setting("settings_updated_at", &merged.settings_updated_at)?;
        }

        for t in &merged.tasks {
            self.conn
                .execute(
                    "INSERT INTO tasks (
                        id, title, notes, scheduled_date, difficulty, exp_reward,
                        is_priority, is_completed, completed_at, created_at, updated_at, deleted_at, dirty
                     ) VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, ?9, ?10, ?11, ?12, 0)
                     ON CONFLICT(id) DO UPDATE SET
                        title = excluded.title,
                        notes = excluded.notes,
                        scheduled_date = excluded.scheduled_date,
                        difficulty = excluded.difficulty,
                        exp_reward = excluded.exp_reward,
                        is_priority = excluded.is_priority,
                        is_completed = excluded.is_completed,
                        completed_at = excluded.completed_at,
                        updated_at = excluded.updated_at,
                        deleted_at = excluded.deleted_at,
                        dirty = 0",
                    params![
                        t.id,
                        t.title,
                        t.notes,
                        t.scheduled_date,
                        t.difficulty,
                        t.exp_reward,
                        i32::from(t.is_priority),
                        i32::from(t.is_completed),
                        t.completed_at,
                        t.created_at,
                        t.updated_at,
                        t.deleted_at,
                    ],
                )
                .map_err(|e| format!("apply_task: {e}"))?;
        }

        for n in &merged.daily_notes {
            self.conn
                .execute(
                    "INSERT INTO daily_notes (note_date, content, updated_at, dirty)
                     VALUES (?1, ?2, ?3, 0)
                     ON CONFLICT(note_date) DO UPDATE SET
                        content = excluded.content,
                        updated_at = excluded.updated_at,
                        dirty = 0",
                    params![n.note_date, n.content, n.updated_at],
                )
                .map_err(|e| format!("apply_note: {e}"))?;
        }

        // Replace active suggestions cleanly with deduplicated merged set
        self.conn
            .execute("DELETE FROM activity_suggestions", [])
            .map_err(|e| format!("clear_suggestions: {e}"))?;
        for s in &merged.activity_suggestions {
            self.conn
                .execute(
                    "INSERT INTO activity_suggestions (id, title, category, exp_reward, is_active, times_chosen)
                     VALUES (?1, ?2, ?3, ?4, 1, ?5)",
                    params![s.id, s.title, s.category, s.exp_reward, s.times_chosen],
                )
                .map_err(|e| format!("apply_suggestion: {e}"))?;
        }

        // Replace xp_ledger cleanly with deduplicated anti-exploit merged set
        self.conn
            .execute("DELETE FROM xp_ledger", [])
            .map_err(|e| format!("clear_xp_ledger: {e}"))?;
        for x in &merged.xp_ledger {
            self.conn
                .execute(
                    "INSERT INTO xp_ledger (id, source_type, source_id, title, exp_amount, earned_date, created_at)
                     VALUES (?1, ?2, ?3, ?4, ?5, ?6, ?7)",
                    params![
                        x.id,
                        x.source_type,
                        x.source_id,
                        x.title,
                        x.exp_amount,
                        x.earned_date,
                        x.created_at,
                    ],
                )
                .map_err(|e| format!("apply_xp_ledger: {e}"))?;
        }

        let today = Self::today_local_date();
        self.recompute_day(&today)?;
        Ok(())
    }

    pub fn today_score_row(&self) -> Option<DailyHistoryEntry> {
        let today = Self::today_local_date();
        self.get_score_for_date(&today)
    }

    /// Helper khusus pengujian untuk menanam riwayat hari kemarin
    #[cfg(test)]
    pub fn seed_score_for_date(
        &self,
        date: &str,
        flame: crate::streak::FlameLevel,
        streak_count: u32,
        frozen_days: u32,
    ) {
        self.conn
            .execute(
                "INSERT OR REPLACE INTO daily_scores (
                    score_date, total_scroll, android_scroll, windows_scroll, daily_scroll_limit,
                    tasks_total, tasks_completed, focus_sessions_completed,
                    flame_level, streak_state, streak_count, frozen_days_consecutive, mascot_state, updated_at
                 ) VALUES (?1, 0, 0, 0, 40, 1, 1, 0, ?2, 'active', ?3, ?4, 'mascot_berapi', ?5)",
                params![date, flame.as_str(), streak_count, frozen_days, Utc::now().to_rfc3339()],
            )
            .unwrap();
    }
}

pub fn normalize_domain(raw: &str) -> Option<String> {
    let mut s = raw.trim().to_ascii_lowercase();
    if s.is_empty() {
        return None;
    }
    if let Some(pos) = s.find("://") {
        s = s[pos + 3..].to_string();
    }
    if let Some(pos) = s.find(['/', '?', '#']) {
        s.truncate(pos);
    }
    if let Some(pos) = s.find(':') {
        s.truncate(pos);
    }
    let trimmed = s.trim_matches('.');
    let without_www = trimmed.strip_prefix("www.").unwrap_or(trimmed);
    if without_www.is_empty() || without_www.len() > 120 || !without_www.contains('.') {
        return None;
    }
    let valid = without_www.split('.').all(|label| {
        !label.is_empty()
            && !label.starts_with('-')
            && !label.ends_with('-')
            && label.bytes().all(|b| b.is_ascii_lowercase() || b.is_ascii_digit() || b == b'-')
    });
    if !valid {
        return None;
    }
    Some(without_www.to_string())
}

pub fn mascot_microcopy(
    state: MascotState,
    streak: u32,
    frozen_days: u32,
    scroll_exceeded: bool,
) -> String {
    match state {
        MascotState::MascotNormal => "Belum ada scroll tercatat hari ini. Mulai dengan satu tugas utama".to_string(),
        MascotState::MascotBerapi => {
            format!("Hari produktif penuh. Streak hari ke-{streak} menyala stabil")
        }
        MascotState::MascotApiSedang => {
            if scroll_exceeded {
                "Batas scroll hari ini terlampaui, namun quest yang selesai menahan api tetap menyala.".to_string()
            } else {
                "Batas scroll terjaga. Selesaikan target tugas hari ini untuk status Berapi-api".to_string()
            }
        }
        MascotState::MascotSelesai => {
            "Tugas tercatat selesai. Ritme harian tetap di jalur".to_string()
        }
        MascotState::MascotFocus => {
            "Mode Fokus aktif. Sora menahan TikTok, Shorts, dan Reels sampai sesi selesai".to_string()
        }
        MascotState::MascotFrozen1 => {
            format!("Hari beku {frozen_days}/3. Raih Berapi-api untuk mencairkan streak ke-{streak}")
        }
        MascotState::MascotFrozen2 => {
            format!("Hari beku {frozen_days}/3. Sisa 1 hari sebelum batas beku untuk streak ke-{streak}")
        }
        MascotState::MascotFrozen3 => {
            format!("Hari beku terakhir ({frozen_days}/3). Raih Berapi-api hari ini agar streak tidak mulai dari 0")
        }
        MascotState::MascotAbuGosong => {
            "Batas scroll terlampaui tanpa tugas selesai. Mulai ulang percikan hari ini".to_string()
        }
        MascotState::MascotBosan => {
            "Sudah melewati 80% batas scroll harian. Alihkan sebentar ke aktivitas pengganti".to_string()
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_db_scroll_buckets_alert_and_focus_lock() {
        let db = Database::open_in_memory(47821).unwrap();
        db.set_setting("daily_scroll_limit", "10").unwrap();

        let s1 = db.record_scroll("yt_shorts", 5, 60, None).unwrap();
        assert_eq!(s1.today_total_scroll, 5);
        assert_eq!(s1.alert_level, "none");

        let s2 = db.record_scroll("tiktok", 3, 40, None).unwrap();
        assert_eq!(s2.today_total_scroll, 8);
        assert_eq!(s2.alert_level, "warn_80");

        let s3 = db.record_scroll("ig_reels", 2, 30, None).unwrap();
        assert_eq!(s3.today_total_scroll, 10);
        assert_eq!(s3.alert_level, "blocked");
        assert!(s3.suggested_activity.is_some());

        // Focus mode always blocks even with high limit
        db.set_setting("daily_scroll_limit", "100").unwrap();
        db.start_focus(25, None).unwrap();
        let sf = db.get_extension_state().unwrap();
        assert!(sf.focus_mode_active);
        assert_eq!(sf.alert_level, "blocked");
        assert_eq!(sf.mascot_state, "mascot_focus");
    }

    #[test]
    fn test_db_task_completion_thaws_yesterday_freeze() {
        let db = Database::open_in_memory(47821).unwrap();
        let yesterday = (Local::now().date_naive() - Duration::days(1))
            .format("%Y-%m-%d")
            .to_string();
        db.seed_score_for_date(&yesterday, crate::streak::FlameLevel::AbuGosong, 5, 2);

        let t = db.add_task("Selesaikan bab 1", true, None, Some("berat"), None).unwrap();
        db.toggle_task(&t.id).unwrap();

        let dash = db.get_dashboard(false).unwrap();
        assert_eq!(dash.flame_level, "berapi_api");
        assert_eq!(dash.streak_state, "thawed");
        assert_eq!(dash.streak_count, 6);
        assert_eq!(dash.frozen_days, 0);
        assert_eq!(dash.mascot_state, "mascot_berapi");
    }

    #[test]
    fn test_calendar_month_future_tasks_notes_and_upcoming() {
        let db = Database::open_in_memory(47821).unwrap();
        let today = Local::now().date_naive();
        let tomorrow = (today + Duration::days(1)).format("%Y-%m-%d").to_string();
        let plus3 = (today + Duration::days(3)).format("%Y-%m-%d").to_string();
        let yesterday = (today - Duration::days(1)).format("%Y-%m-%d").to_string();

        db.seed_score_for_date(&yesterday, crate::streak::FlameLevel::AbuGosong, 4, 1);
        db.add_task("Presentasi proyek", true, Some(&plus3), Some("epik"), None).unwrap();
        db.add_task("Kumpul draft bab 2", false, Some(&tomorrow), Some("sedang"), None).unwrap();
        db.save_day_note(&plus3, "Siapkan demo APK dan ekstensi browser").unwrap();

        // Menambah tugas masa depan tidak boleh membuat skor premature di daily_scores
        assert!(db.get_score_for_date(&plus3).is_none());

        let detail = db.get_day_detail(&plus3).unwrap();
        assert!(detail.is_future);
        assert_eq!(detail.tasks.len(), 1);
        assert_eq!(detail.tasks[0].difficulty, "epik");
        assert_eq!(detail.tasks[0].exp_reward, 100);
        assert_eq!(detail.note, "Siapkan demo APK dan ekstensi browser");

        let future_dt = today + Duration::days(3);
        let cal = db.get_calendar_month(future_dt.year(), future_dt.month()).unwrap();
        let cell = cal.days.iter().find(|d| d.date == plus3).unwrap();
        assert_eq!(cell.tasks_total, 1);
        assert!(cell.has_priority_task);
        assert_eq!(cell.first_task_title.as_deref(), Some("Presentasi proyek"));
        assert!(cell.note_preview.as_deref().unwrap().contains("Siapkan demo"));

        let upcoming = db.list_upcoming_items(10).unwrap();
        assert_eq!(upcoming.len(), 3);
        assert_eq!(upcoming[0].date, tomorrow);
        assert_eq!(upcoming[1].date, plus3);
        let epic_item = upcoming.iter().find(|u| u.kind == "task" && u.date == plus3).unwrap();
        assert_eq!(epic_item.exp_reward, 100);
    }

    #[test]
    fn test_mmorpg_xp_tasks_activities_uncheck_and_level_up() {
        let db = Database::open_in_memory(47821).unwrap();
        db.set_setting("daily_exp_target", "120").unwrap();

        let t_berat = db
            .add_task("Refactor arsitektur", true, None, Some("berat"), None)
            .unwrap();
        let t_boss = db
            .add_task("Rilis versi stabil", true, None, Some("boss"), None)
            .unwrap();
        assert_eq!(t_berat.exp_reward, 60);
        assert_eq!(t_boss.exp_reward, 150);

        // Selesaikan tugas Berat (+60 XP) -> belum Daily Clear (60/120)
        let r1 = db.toggle_task(&t_berat.id).unwrap();
        assert!(r1.is_completed);
        assert_eq!(r1.exp_delta, 60);
        assert!(!r1.leveled_up);

        // Klaim 1 aktivitas pengganti (+25 XP)
        let custom_act = db
            .add_suggestion("Lari 15 menit", "fisik", Some(25))
            .unwrap();
        let r_act = db.choose_suggestion(&custom_act.id).unwrap();
        assert_eq!(r_act.exp_delta, 25);

        let d1 = db.get_dashboard(false).unwrap();
        assert_eq!(d1.rpg.daily_task_exp, 60);
        assert_eq!(d1.rpg.daily_activity_exp, 25);
        assert_eq!(d1.rpg.daily_exp_earned, 85);
        assert_eq!(d1.rpg.daily_exp_target, 120);
        assert!(!d1.rpg.daily_clear);

        // Selesaikan tugas Boss (+150 XP) -> total 235 XP, naik level & Daily Clear!
        let r2 = db.toggle_task(&t_boss.id).unwrap();
        assert!(r2.is_completed);
        assert_eq!(r2.exp_delta, 150);
        assert!(r2.leveled_up);
        assert_eq!(r2.new_level, 2);

        let d2 = db.get_dashboard(false).unwrap();
        assert_eq!(d2.rpg.daily_exp_earned, 235);
        assert!(d2.rpg.daily_clear);
        assert_eq!(d2.rpg.daily_rank, "S · Daily Clear");
        assert_eq!(d2.flame_level, "berapi_api");

        // Uncheck tugas Boss -> XP ditarik kembali (anti-exploit)
        let r3 = db.toggle_task(&t_boss.id).unwrap();
        assert!(!r3.is_completed);
        assert_eq!(r3.exp_delta, -150);
        let d3 = db.get_dashboard(false).unwrap();
        assert_eq!(d3.rpg.daily_exp_earned, 85);
        assert_eq!(d3.rpg.total_exp, 85);
        assert!(!d3.rpg.daily_clear);
    }

    #[test]
    fn test_gdrive_export_merge_and_apply_roundtrip() {
        let win_db = Database::open_in_memory(47821).unwrap();
        let and_db = Database::open_in_memory(47822).unwrap();

        let t_win = win_db
            .add_task("Quest dari Windows", true, None, Some("berat"), None)
            .unwrap();
        win_db.toggle_task(&t_win.id).unwrap();

        let t_and = and_db
            .add_task("Quest dari Android", false, None, Some("epik"), None)
            .unwrap();
        and_db.toggle_task(&t_and.id).unwrap();
        and_db.save_day_note(&Database::today_local_date(), "Catatan sinkron dari Android").unwrap();

        let snap_win = win_db.export_shared_state().unwrap();
        let snap_and = and_db.export_shared_state().unwrap();
        let merged = crate::gdrive::merge_shared_state(&snap_win, &snap_and);

        win_db.apply_merged_shared_state(&merged).unwrap();
        let dash = win_db.get_dashboard(false).unwrap();
        assert_eq!(dash.tasks.len(), 2);
        assert_eq!(dash.rpg.daily_task_exp, 160);
        assert_eq!(dash.today_note, "Catatan sinkron dari Android");
    }

    #[test]
    fn test_mascot_microcopy_api_sedang_when_scroll_exceeded() {
        let db = Database::open_in_memory(47821).unwrap();
        db.set_setting("daily_scroll_limit", "10").unwrap();
        let t = db.add_task("Kerjakan modul utama", true, None, Some("sedang"), None).unwrap();
        db.toggle_task(&t.id).unwrap();
        db.record_scroll("tiktok", 15, 90, None).unwrap();

        let dash = db.get_dashboard(false).unwrap();
        assert_eq!(dash.flame_level, "api_sedang");
        assert!(
            dash.mascot_microcopy.to_lowercase().contains("terlampaui"),
            "Microcopy Api sedang saat batas scroll terlampaui harus menyebutkan terlampaui, bukan: {}",
            dash.mascot_microcopy
        );
        assert!(!dash.mascot_microcopy.to_lowercase().contains("terjaga"));
    }

    #[test]
    fn test_custom_blocked_domains_normalization_and_extension_heartbeat() {
        let db = Database::open_in_memory(47821).unwrap();
        assert!(!db.public_settings().extension_connected);

        let saved = db
            .set_custom_blocked_domains(&[
                "https://www.Reddit.com/r/all".to_string(),
                "X.COM".to_string(),
                "x.com".to_string(),
                "tidak valid".to_string(),
                "localhost:3000".to_string(),
                "twitch.tv/directory".to_string(),
            ])
            .unwrap();
        assert_eq!(saved, vec!["reddit.com", "x.com", "twitch.tv"]);

        db.record_extension_heartbeat();
        let settings = db.public_settings();
        assert!(settings.extension_connected);
        assert!(settings.extension_last_seen_at.is_some());
        assert_eq!(settings.custom_blocked_domains, vec!["reddit.com", "x.com", "twitch.tv"]);

        db.record_scroll("tiktok", 3, 25, None).unwrap();
        let ext = db.get_extension_state().unwrap();
        assert_eq!(ext.tiktok_scroll, 3);
        assert_eq!(ext.yt_shorts_scroll, 0);
        assert_eq!(ext.custom_blocked_domains, vec!["reddit.com", "x.com", "twitch.tv"]);
        assert_eq!(ext.rpg_level, 1);
    }
}
