// [Diubah oleh Gemini - 2026-12-07] Kontrak tipe bersama Stay Pro Desktop v1.6 (MMORPG Quest Rank, Situs Distraksi Kustom, & Status Live Browser Extension)

export type FlameLevel = "berapi_api" | "api_sedang" | "abu_gosong";
export type StreakState = "active" | "frozen" | "thawed" | "reset";
export type AlertLevel = "none" | "warn_80" | "blocked";
export type TaskDifficulty = "ringan" | "sedang" | "berat" | "epik" | "boss";
export type MascotState =
  | "mascot_normal"
  | "mascot_berapi"
  | "mascot_api_sedang"
  | "mascot_selesai"
  | "mascot_focus"
  | "mascot_frozen_1"
  | "mascot_frozen_2"
  | "mascot_frozen_3"
  | "mascot_abu_gosong"
  | "mascot_bosan";

export interface RpgProfileStatus {
  level: number;
  title: string;
  rank_badge: string;
  total_exp: number;
  level_exp_current: number;
  level_exp_needed: number;
  daily_exp_earned: number;
  daily_task_exp: number;
  daily_activity_exp: number;
  daily_focus_exp: number;
  daily_exp_target: number;
  daily_clear: boolean;
  daily_rank: string;
}

export interface XpActionResult {
  is_completed: boolean;
  exp_delta: number;
  leveled_up: boolean;
  new_level: number;
  new_title: string;
  new_rank: string;
}

export interface ActivitySuggestion {
  id: string;
  title: string;
  category: string;
  exp_reward: number;
  times_chosen: number;
}

export interface TaskItem {
  id: string;
  title: string;
  notes: string | null;
  scheduled_date: string;
  difficulty: TaskDifficulty | string;
  exp_reward: number;
  is_priority: boolean;
  is_completed: boolean;
  completed_at: string | null;
}

export interface FocusSession {
  id: string;
  task_id: string | null;
  target_minutes: number;
  status: string;
  started_at: string;
  ended_at: string | null;
  remaining_sec: number;
}

export interface DailyHistoryEntry {
  score_date: string;
  total_scroll: number;
  android_scroll: number;
  windows_scroll: number;
  tasks_completed: number;
  tasks_total: number;
  daily_exp_earned: number;
  daily_exp_target: number;
  flame_level: FlameLevel;
  streak_state: StreakState;
  streak_count: number;
  frozen_days: number;
  mascot_state: MascotState;
}

export interface CalendarDaySummary {
  date: string;
  day_of_month: number;
  is_today: boolean;
  is_future: boolean;
  flame_level: FlameLevel | null;
  streak_state: StreakState | null;
  mascot_state: MascotState | null;
  total_scroll: number;
  windows_scroll: number;
  android_scroll: number;
  frozen_days: number;
  tasks_total: number;
  tasks_completed: number;
  daily_exp_earned: number;
  daily_exp_target: number;
  has_priority_task: boolean;
  first_task_title: string | null;
  note_preview: string | null;
}

export interface CalendarMonthPayload {
  year: number;
  month: number;
  days_in_month: number;
  first_weekday_mon0: number;
  days: CalendarDaySummary[];
}

export interface DayDetailPayload {
  date: string;
  is_today: boolean;
  is_future: boolean;
  score: DailyHistoryEntry | null;
  tasks: TaskItem[];
  note: string;
}

export interface UpcomingItem {
  date: string;
  kind: "task" | "note" | string;
  id: string;
  title: string;
  difficulty: string;
  exp_reward: number;
  is_priority: boolean;
  is_completed: boolean;
}

export interface ScrollBreakdown {
  total: number;
  windows: number;
  android: number;
  tiktok: number;
  yt_shorts: number;
  ig_reels: number;
  other: number;
  duration_sec: number;
}

export interface CloudFileInfo {
  name: string;
  size_bytes: number;
  modified_time: string;
}

export interface DetectedGoogleJson {
  filename: string;
  file_path: string;
  client_id_preview: string;
}

export interface StorageSummary {
  local_db_path: string;
  local_db_size_kb: number;
  tasks_count: number;
  notes_count: number;
  xp_entries_count: number;
  cloud_files: CloudFileInfo[];
  synced_devices: string[];
}

export interface PublicSettings {
  device_id: string;
  device_name: string;
  local_token: string;
  loopback_port: number;
  daily_scroll_limit: number;
  daily_exp_target: number;
  max_frozen_days: number;
  mascot_name: string;
  gdrive_connected: boolean;
  gdrive_email: string;
  gdrive_name: string;
  gdrive_client_id: string;
  gdrive_client_configured: boolean;
  gdrive_embedded_client: boolean;
  onboarding_completed: boolean;
  last_sync_at: string | null;
  custom_blocked_domains: string[];
  extension_connected: boolean;
  extension_last_seen_at: string | null;
}

export interface GoogleAuthResult {
  email: string;
  name: string;
  message: string;
}

export interface DashboardPayload {
  today_date: string;
  mascot_state: MascotState;
  mascot_microcopy: string;
  flame_level: FlameLevel;
  streak_state: StreakState;
  streak_count: number;
  frozen_days: number;
  alert_level: AlertLevel;
  rpg: RpgProfileStatus;
  scroll: ScrollBreakdown;
  tasks: TaskItem[];
  today_note: string;
  upcoming: UpcomingItem[];
  active_focus: FocusSession | null;
  suggestions: ActivitySuggestion[];
  highlighted_suggestion: ActivitySuggestion | null;
  history_14d: DailyHistoryEntry[];
  storage: StorageSummary;
  settings: PublicSettings;
}

export interface SyncReport {
  ok: boolean;
  pushed_buckets: number;
  android_scroll_today: number;
  message: string;
}
