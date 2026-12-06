// [Diubah oleh Gemini - 2026-12-07] Jembatan IPC Tauri 2 + mock state MMORPG, Situs Distraksi Kustom, & Status Extension untuk QA browser
import { invoke } from "@tauri-apps/api/core";
import { listen } from "@tauri-apps/api/event";
import {
  buildRpgStatus,
  difficultyMeta,
  FOCUS_EXP_PER_MINUTE,
} from "./rpg";
import { evaluateFlame, transitionStreak } from "./streak";
import type {
  ActivitySuggestion,
  CalendarDaySummary,
  CalendarMonthPayload,
  DashboardPayload,
  DayDetailPayload,
  DetectedGoogleJson,
  FocusSession,
  GoogleAuthResult,
  MascotState,
  SyncReport,
  TaskDifficulty,
  TaskItem,
  UpcomingItem,
  XpActionResult,
} from "./types";

export function isTauriRuntime(): boolean {
  return typeof window !== "undefined" && "__TAURI_INTERNALS__" in window;
}

function localIsoDate(offsetDays = 0): string {
  const d = new Date();
  d.setDate(d.getDate() + offsetDays);
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, "0");
  const day = String(d.getDate()).padStart(2, "0");
  return `${y}-${m}-${day}`;
}

const todayStr = localIsoDate(0);

interface MockXpEntry {
  source_type: "task" | "activity" | "focus";
  source_id: string;
  exp_amount: number;
  earned_date: string;
}

const mockTasks: TaskItem[] = [
  {
    id: "t-1",
    title: "Selesaikan perombakan kalender Stay Pro",
    notes: null,
    scheduled_date: todayStr,
    difficulty: "berat",
    exp_reward: 60,
    is_priority: true,
    is_completed: true,
    completed_at: new Date().toISOString(),
  },
  {
    id: "t-2",
    title: "Review skema RLS Supabase sebelum deploy",
    notes: null,
    scheduled_date: todayStr,
    difficulty: "epik",
    exp_reward: 100,
    is_priority: true,
    is_completed: false,
    completed_at: null,
  },
  {
    id: "t-3",
    title: "Jogging sore 20 menit tanpa membawa HP",
    notes: null,
    scheduled_date: todayStr,
    difficulty: "sedang",
    exp_reward: 30,
    is_priority: false,
    is_completed: false,
    completed_at: null,
  },
  {
    id: "t-up-1",
    title: "Mulai kerangka Kotlin Android AccessibilityService",
    notes: null,
    scheduled_date: localIsoDate(1),
    difficulty: "boss",
    exp_reward: 150,
    is_priority: true,
    is_completed: false,
    completed_at: null,
  },
  {
    id: "t-up-2",
    title: "Uji sinkronisasi 2 perangkat Android dan Windows",
    notes: null,
    scheduled_date: localIsoDate(3),
    difficulty: "berat",
    exp_reward: 60,
    is_priority: false,
    is_completed: false,
    completed_at: null,
  },
  {
    id: "t-up-3",
    title: "Siapkan rilis v0.1 open-source di GitHub",
    notes: null,
    scheduled_date: localIsoDate(6),
    difficulty: "epik",
    exp_reward: 100,
    is_priority: true,
    is_completed: false,
    completed_at: null,
  },
];

// Riwayat XP historis + hari ini agar preview mulai di Lv. 4 (Apprentice)
const mockXpLedger: MockXpEntry[] = [
  { source_type: "task", source_id: "hist-1", exp_amount: 120, earned_date: localIsoDate(-6) },
  { source_type: "task", source_id: "hist-2", exp_amount: 90, earned_date: localIsoDate(-5) },
  { source_type: "task", source_id: "hist-3", exp_amount: 140, earned_date: localIsoDate(-4) },
  { source_type: "task", source_id: "hist-4", exp_amount: 130, earned_date: localIsoDate(-2) },
  { source_type: "task", source_id: "hist-5", exp_amount: 110, earned_date: localIsoDate(-1) },
  { source_type: "task", source_id: "t-1", exp_amount: 60, earned_date: todayStr },
  { source_type: "activity", source_id: "s-1", exp_amount: 15, earned_date: todayStr },
];

const mockNotes = new Map<string, string>([
  [todayStr, "Fokus bereskan sistem quest RPG dan target poin harian sebelum lanjut ke Android."],
  [localIsoDate(1), "Pastikan izin AccessibilityService memakai debounce 650 ms sama dengan Extension."],
  [localIsoDate(3), "Cek edge case saat HP offline seharian lalu tersambung kembali malam hari."],
]);

function computeMockRpg(dailyTarget: number) {
  let total = 0;
  let taskExp = 0;
  let actExp = 0;
  let focusExp = 0;
  for (const e of mockXpLedger) {
    total += e.exp_amount;
    if (e.earned_date === todayStr) {
      if (e.source_type === "task") taskExp += e.exp_amount;
      else if (e.source_type === "activity") actExp += e.exp_amount;
      else if (e.source_type === "focus") focusExp += e.exp_amount;
    }
  }
  return buildRpgStatus(total, taskExp, actExp, focusExp, dailyTarget);
}

const mockState: DashboardPayload = {
  today_date: todayStr,
  mascot_state: "mascot_api_sedang",
  mascot_microcopy: "Batas scroll terjaga. Selesaikan target tugas hari ini untuk status Berapi-api",
  flame_level: "api_sedang",
  streak_state: "active",
  streak_count: 6,
  frozen_days: 0,
  alert_level: "none",
  rpg: computeMockRpg(120),
  scroll: {
    total: 24,
    windows: 15,
    android: 9,
    tiktok: 9,
    yt_shorts: 10,
    ig_reels: 5,
    other: 0,
    duration_sec: 310,
  },
  tasks: [],
  today_note: mockNotes.get(todayStr) || "",
  upcoming: [],
  active_focus: null,
  suggestions: [
    { id: "s-1", title: "Push-up atau peregangan ringan selama 5 menit", category: "fisik", exp_reward: 15, times_chosen: 3 },
    { id: "s-2", title: "Jalan keluar menghirup udara segar 10 menit tanpa HP", category: "fisik", exp_reward: 25, times_chosen: 2 },
    { id: "s-3", title: "Baca 5 halaman buku atau catatan belajar", category: "belajar", exp_reward: 20, times_chosen: 4 },
    { id: "s-4", title: "Minum segelas air dan rapikan meja kerja", category: "istirahat", exp_reward: 10, times_chosen: 1 },
    { id: "s-5", title: "Latihan satu hobi baru selama 15 menit", category: "hobi", exp_reward: 30, times_chosen: 0 },
  ],
  highlighted_suggestion: {
    id: "s-1",
    title: "Push-up atau peregangan ringan selama 5 menit",
    category: "fisik",
    exp_reward: 15,
    times_chosen: 3,
  },
  history_14d: [
    { score_date: localIsoDate(-6), total_scroll: 18, android_scroll: 10, windows_scroll: 8, tasks_completed: 3, tasks_total: 3, daily_exp_earned: 120, daily_exp_target: 120, flame_level: "berapi_api", streak_state: "active", streak_count: 1, frozen_days: 0, mascot_state: "mascot_berapi" },
    { score_date: localIsoDate(-5), total_scroll: 26, android_scroll: 14, windows_scroll: 12, tasks_completed: 2, tasks_total: 3, daily_exp_earned: 90, daily_exp_target: 120, flame_level: "api_sedang", streak_state: "active", streak_count: 2, frozen_days: 0, mascot_state: "mascot_api_sedang" },
    { score_date: localIsoDate(-4), total_scroll: 12, android_scroll: 7, windows_scroll: 5, tasks_completed: 4, tasks_total: 4, daily_exp_earned: 140, daily_exp_target: 120, flame_level: "berapi_api", streak_state: "active", streak_count: 3, frozen_days: 0, mascot_state: "mascot_berapi" },
    { score_date: localIsoDate(-3), total_scroll: 58, android_scroll: 36, windows_scroll: 22, tasks_completed: 0, tasks_total: 2, daily_exp_earned: 0, daily_exp_target: 120, flame_level: "abu_gosong", streak_state: "frozen", streak_count: 3, frozen_days: 1, mascot_state: "mascot_frozen_1" },
    { score_date: localIsoDate(-2), total_scroll: 14, android_scroll: 6, windows_scroll: 8, tasks_completed: 3, tasks_total: 3, daily_exp_earned: 130, daily_exp_target: 120, flame_level: "berapi_api", streak_state: "thawed", streak_count: 4, frozen_days: 0, mascot_state: "mascot_berapi" },
    { score_date: localIsoDate(-1), total_scroll: 22, android_scroll: 12, windows_scroll: 10, tasks_completed: 3, tasks_total: 3, daily_exp_earned: 110, daily_exp_target: 120, flame_level: "berapi_api", streak_state: "active", streak_count: 5, frozen_days: 0, mascot_state: "mascot_berapi" },
    { score_date: todayStr, total_scroll: 24, android_scroll: 9, windows_scroll: 15, tasks_completed: 1, tasks_total: 3, daily_exp_earned: 75, daily_exp_target: 120, flame_level: "api_sedang", streak_state: "active", streak_count: 6, frozen_days: 0, mascot_state: "mascot_api_sedang" },
  ],
  storage: {
    local_db_path: "%LOCALAPPDATA%\\com.staypro.desktop\\stay-pro.db",
    local_db_size_kb: 36,
    tasks_count: 6,
    notes_count: 3,
    xp_entries_count: 7,
    cloud_files: [],
    synced_devices: [],
  },
  settings: {
    device_id: "win-preview-0001",
    device_name: "Windows-Desktop",
    local_token: "preview_local_token_staypro_v1_demo",
    loopback_port: 47821,
    daily_scroll_limit: 40,
    daily_exp_target: 120,
    max_frozen_days: 3,
    mascot_name: "Sora",
    gdrive_connected: false,
    gdrive_email: "",
    gdrive_name: "",
    gdrive_client_id: "",
    gdrive_client_configured: false,
    gdrive_embedded_client: false,
    onboarding_completed: true,
    last_sync_at: null,
    custom_blocked_domains: ["x.com", "reddit.com"],
    extension_connected: true,
    extension_last_seen_at: new Date().toISOString(),
  },
};

function buildMockUpcoming(limit = 10): UpcomingItem[] {
  const items: UpcomingItem[] = [];
  for (const t of mockTasks) {
    if (t.scheduled_date > todayStr) {
      items.push({
        date: t.scheduled_date,
        kind: "task",
        id: t.id,
        title: t.title,
        difficulty: t.difficulty,
        exp_reward: t.exp_reward,
        is_priority: t.is_priority,
        is_completed: t.is_completed,
      });
    }
  }
  for (const [d, content] of mockNotes.entries()) {
    if (d > todayStr && content.trim()) {
      items.push({
        date: d,
        kind: "note",
        id: `note-${d}`,
        title: content.split("\n")[0].slice(0, 120),
        difficulty: "",
        exp_reward: 0,
        is_priority: false,
        is_completed: false,
      });
    }
  }
  items.sort((a, b) => a.date.localeCompare(b.date) || a.kind.localeCompare(b.kind));
  return items.slice(0, limit);
}

function recomputeMock(justCompleted = false): DashboardPayload {
  mockState.tasks = mockTasks.filter((t) => t.scheduled_date === todayStr);
  mockState.today_note = mockNotes.get(todayStr) || "";
  mockState.upcoming = buildMockUpcoming(10);
  mockState.rpg = computeMockRpg(mockState.settings.daily_exp_target);

  const completed = mockState.tasks.filter((t) => t.is_completed).length;
  const totalTasks = mockState.tasks.length;
  const flame = evaluateFlame({
    total_scroll: mockState.scroll.total,
    daily_scroll_limit: mockState.settings.daily_scroll_limit,
    tasks_total: totalTasks,
    tasks_completed: completed,
    focus_sessions_completed: 0,
    daily_exp_earned: mockState.rpg.daily_exp_earned,
    daily_exp_target: mockState.rpg.daily_exp_target,
  });
  const ev = transitionStreak({ streak_count: 5, frozen_days: 0 }, flame, 3);
  mockState.flame_level = ev.flame_level;
  mockState.streak_state = ev.streak_state;
  mockState.streak_count = ev.streak_count;
  mockState.frozen_days = ev.frozen_days;
  const focusOn = mockState.active_focus !== null;
  const ratio =
    mockState.settings.daily_scroll_limit > 0
      ? mockState.scroll.total / mockState.settings.daily_scroll_limit
      : 1;
  mockState.alert_level = focusOn
    ? "blocked"
    : ratio >= 1
      ? "blocked"
      : ratio >= 0.8
        ? "warn_80"
        : "none";

  let mascot: MascotState = ev.mascot_state;
  if (focusOn) mascot = "mascot_focus";
  else if (justCompleted) mascot = "mascot_selesai";
  else if (ev.frozen_days === 0 && ratio >= 0.8 && ratio < 1.0) mascot = "mascot_bosan";
  mockState.mascot_state = mascot;

  const scrollExceeded =
    mockState.settings.daily_scroll_limit > 0 &&
    mockState.scroll.total > mockState.settings.daily_scroll_limit;

  const microcopyMap: Record<MascotState, string> = {
    mascot_normal: "Belum ada scroll tercatat hari ini. Mulai dengan satu quest utama",
    mascot_berapi: `Hari produktif penuh. Streak hari ke-${ev.streak_count} menyala stabil`,
    mascot_api_sedang: scrollExceeded
      ? "Batas scroll hari ini terlampaui, namun quest yang selesai menahan api tetap menyala."
      : "Batas scroll terjaga. Selesaikan quest hari ini untuk status Berapi-api",
    mascot_selesai: "Quest selesai. EXP harian terus bertambah",
    mascot_focus: "Mode Fokus aktif. Sora menahan TikTok, Shorts, dan Reels sampai sesi selesai",
    mascot_frozen_1: `Hari beku 1/3. Raih Berapi-api untuk mencairkan streak ke-${ev.streak_count}`,
    mascot_frozen_2: `Hari beku 2/3. Sisa 1 hari sebelum batas beku untuk streak ke-${ev.streak_count}`,
    mascot_frozen_3: "Hari beku terakhir (3/3). Raih Berapi-api hari ini agar streak tidak mulai dari 0",
    mascot_abu_gosong: "Batas scroll terlampaui tanpa quest selesai. Mulai ulang percikan hari ini",
    mascot_bosan: "Sudah melewati 80% batas scroll harian. Alihkan ke aktivitas pengganti untuk bonus XP",
  };
  mockState.mascot_microcopy = microcopyMap[mascot];

  const last = mockState.history_14d[mockState.history_14d.length - 1];
  if (last && last.score_date === todayStr) {
    last.total_scroll = mockState.scroll.total;
    last.windows_scroll = mockState.scroll.windows;
    last.tasks_completed = completed;
    last.tasks_total = totalTasks;
    last.daily_exp_earned = mockState.rpg.daily_exp_earned;
    last.daily_exp_target = mockState.rpg.daily_exp_target;
    last.flame_level = ev.flame_level;
    last.streak_state = ev.streak_state;
    last.streak_count = ev.streak_count;
    last.frozen_days = ev.frozen_days;
    last.mascot_state = ev.mascot_state;
  }

  return structuredClone(mockState);
}

function buildMockCalendarMonth(year: number, month: number): CalendarMonthPayload {
  recomputeMock(false);
  const first = new Date(year, month - 1, 1);
  const daysInMonth = new Date(year, month, 0).getDate();
  const mon0 = (first.getDay() + 6) % 7;
  const scoreMap = new Map(mockState.history_14d.map((h) => [h.score_date, h]));

  const days: CalendarDaySummary[] = [];
  for (let d = 1; d <= daysInMonth; d++) {
    const dateStr = `${year}-${String(month).padStart(2, "0")}-${String(d).padStart(2, "0")}`;
    const sc = scoreMap.get(dateStr) || null;
    const dayTasks = mockTasks.filter((t) => t.scheduled_date === dateStr);
    const note = mockNotes.get(dateStr) || "";
    const firstPending = dayTasks.find((t) => !t.is_completed) || dayTasks[0] || null;
    days.push({
      date: dateStr,
      day_of_month: d,
      is_today: dateStr === todayStr,
      is_future: dateStr > todayStr,
      flame_level: sc ? sc.flame_level : null,
      streak_state: sc ? sc.streak_state : null,
      mascot_state: sc ? sc.mascot_state : null,
      total_scroll: sc ? sc.total_scroll : 0,
      windows_scroll: sc ? sc.windows_scroll : 0,
      android_scroll: sc ? sc.android_scroll : 0,
      frozen_days: sc ? sc.frozen_days : 0,
      tasks_total: dayTasks.length,
      tasks_completed: dayTasks.filter((t) => t.is_completed).length,
      daily_exp_earned: sc ? sc.daily_exp_earned : 0,
      daily_exp_target: sc ? sc.daily_exp_target : mockState.settings.daily_exp_target,
      has_priority_task: dayTasks.some((t) => t.is_priority && !t.is_completed),
      first_task_title: firstPending ? firstPending.title : null,
      note_preview: note.trim() ? note.split("\n")[0].slice(0, 42) : null,
    });
  }
  return { year, month, days_in_month: daysInMonth, first_weekday_mon0: mon0, days };
}

export const api = {
  async getDashboard(justCompletedTask = false): Promise<DashboardPayload> {
    if (isTauriRuntime()) {
      return invoke<DashboardPayload>("get_dashboard", { justCompletedTask });
    }
    return recomputeMock(justCompletedTask);
  },

  async addTask(
    title: string,
    isPriority: boolean,
    scheduledDate?: string,
    difficulty: TaskDifficulty = "sedang",
    expReward?: number
  ): Promise<TaskItem> {
    const meta = difficultyMeta(difficulty);
    const reward = expReward ?? meta.defaultExp;
    if (isTauriRuntime()) {
      return invoke<TaskItem>("add_task", {
        title,
        isPriority,
        scheduledDate: scheduledDate ?? null,
        difficulty: meta.id,
        expReward: reward,
      });
    }
    const item: TaskItem = {
      id: `t-${Date.now()}`,
      title: title.trim(),
      notes: null,
      scheduled_date: scheduledDate || todayStr,
      difficulty: meta.id,
      exp_reward: reward,
      is_priority: isPriority,
      is_completed: false,
      completed_at: null,
    };
    mockTasks.unshift(item);
    return item;
  },

  async toggleTask(id: string): Promise<XpActionResult> {
    if (isTauriRuntime()) {
      return invoke<XpActionResult>("toggle_task", { id });
    }
    const target = mockTasks.find((t) => t.id === id);
    if (!target) {
      const cur = computeMockRpg(mockState.settings.daily_exp_target);
      return {
        is_completed: false,
        exp_delta: 0,
        leveled_up: false,
        new_level: cur.level,
        new_title: cur.title,
        new_rank: cur.rank_badge,
      };
    }
    const before = computeMockRpg(mockState.settings.daily_exp_target);
    target.is_completed = !target.is_completed;
    target.completed_at = target.is_completed ? new Date().toISOString() : null;

    for (let i = mockXpLedger.length - 1; i >= 0; i--) {
      if (mockXpLedger[i].source_type === "task" && mockXpLedger[i].source_id === id) {
        mockXpLedger.splice(i, 1);
      }
    }
    let expDelta = -target.exp_reward;
    if (target.is_completed) {
      mockXpLedger.push({
        source_type: "task",
        source_id: id,
        exp_amount: target.exp_reward,
        earned_date: todayStr,
      });
      expDelta = target.exp_reward;
    }
    const after = computeMockRpg(mockState.settings.daily_exp_target);
    return {
      is_completed: target.is_completed,
      exp_delta: expDelta,
      leveled_up: after.level > before.level,
      new_level: after.level,
      new_title: after.title,
      new_rank: after.rank_badge,
    };
  },

  async deleteTask(id: string): Promise<void> {
    if (isTauriRuntime()) {
      await invoke("delete_task", { id });
      return;
    }
    const idx = mockTasks.findIndex((t) => t.id === id);
    if (idx >= 0) mockTasks.splice(idx, 1);
    for (let i = mockXpLedger.length - 1; i >= 0; i--) {
      if (mockXpLedger[i].source_type === "task" && mockXpLedger[i].source_id === id) {
        mockXpLedger.splice(i, 1);
      }
    }
  },

  async getCalendarMonth(year: number, month: number): Promise<CalendarMonthPayload> {
    if (isTauriRuntime()) {
      return invoke<CalendarMonthPayload>("get_calendar_month", { year, month });
    }
    return buildMockCalendarMonth(year, month);
  },

  async getDayDetail(date: string): Promise<DayDetailPayload> {
    if (isTauriRuntime()) {
      return invoke<DayDetailPayload>("get_day_detail", { date });
    }
    recomputeMock(false);
    const score = mockState.history_14d.find((h) => h.score_date === date) || null;
    return {
      date,
      is_today: date === todayStr,
      is_future: date > todayStr,
      score,
      tasks: mockTasks.filter((t) => t.scheduled_date === date),
      note: mockNotes.get(date) || "",
    };
  },

  async saveDayNote(date: string, content: string): Promise<string> {
    if (isTauriRuntime()) {
      return invoke<string>("save_day_note", { date, content });
    }
    const trimmed = content.trim();
    if (!trimmed) mockNotes.delete(date);
    else mockNotes.set(date, trimmed);
    return trimmed;
  },

  async startFocus(targetMinutes: number, taskId: string | null = null): Promise<FocusSession> {
    if (isTauriRuntime()) {
      return invoke<FocusSession>("start_focus", { targetMinutes, taskId });
    }
    const session: FocusSession = {
      id: `f-${Date.now()}`,
      task_id: taskId,
      target_minutes: targetMinutes,
      status: "active",
      started_at: new Date().toISOString(),
      ended_at: null,
      remaining_sec: targetMinutes * 60,
    };
    mockState.active_focus = session;
    return session;
  },

  async finishFocus(completed: boolean): Promise<XpActionResult> {
    if (isTauriRuntime()) {
      return invoke<XpActionResult>("finish_focus", { completed });
    }
    const before = computeMockRpg(mockState.settings.daily_exp_target);
    let expDelta = 0;
    if (completed && mockState.active_focus) {
      const reward = Math.min(300, Math.max(5, mockState.active_focus.target_minutes * FOCUS_EXP_PER_MINUTE));
      mockXpLedger.push({
        source_type: "focus",
        source_id: mockState.active_focus.id,
        exp_amount: reward,
        earned_date: todayStr,
      });
      expDelta = reward;
    }
    mockState.active_focus = null;
    const after = computeMockRpg(mockState.settings.daily_exp_target);
    return {
      is_completed: completed,
      exp_delta: expDelta,
      leveled_up: after.level > before.level,
      new_level: after.level,
      new_title: after.title,
      new_rank: after.rank_badge,
    };
  },

  async addSuggestion(
    title: string,
    category: string,
    expReward = 15
  ): Promise<ActivitySuggestion> {
    const reward = Math.min(1000, Math.max(5, Math.round(expReward || 15)));
    if (isTauriRuntime()) {
      return invoke<ActivitySuggestion>("add_suggestion", { title, category, expReward: reward });
    }
    const item: ActivitySuggestion = {
      id: `s-${Date.now()}`,
      title: title.trim(),
      category,
      exp_reward: reward,
      times_chosen: 0,
    };
    mockState.suggestions.push(item);
    return item;
  },

  async chooseSuggestion(id: string): Promise<XpActionResult> {
    if (isTauriRuntime()) {
      return invoke<XpActionResult>("choose_suggestion", { id });
    }
    const before = computeMockRpg(mockState.settings.daily_exp_target);
    const s = mockState.suggestions.find((x) => x.id === id);
    let expDelta = 0;
    if (s) {
      s.times_chosen += 1;
      expDelta = s.exp_reward;
      mockXpLedger.push({
        source_type: "activity",
        source_id: s.id,
        exp_amount: s.exp_reward,
        earned_date: todayStr,
      });
    }
    const after = computeMockRpg(mockState.settings.daily_exp_target);
    return {
      is_completed: true,
      exp_delta: expDelta,
      leveled_up: after.level > before.level,
      new_level: after.level,
      new_title: after.title,
      new_rank: after.rank_badge,
    };
  },

  async simulateScroll(platform: string, delta: number): Promise<DashboardPayload> {
    if (isTauriRuntime()) {
      return invoke<DashboardPayload>("simulate_scroll", { platform, delta });
    }
    mockState.scroll.windows += delta;
    mockState.scroll.total = mockState.scroll.windows + mockState.scroll.android;
    if (platform === "tiktok") mockState.scroll.tiktok += delta;
    else if (platform === "yt_shorts") mockState.scroll.yt_shorts += delta;
    else if (platform === "ig_reels") mockState.scroll.ig_reels += delta;
    return recomputeMock(false);
  },

  async updateLimits(
    dailyScrollLimit: number,
    dailyExpTarget: number,
    deviceName: string
  ): Promise<DashboardPayload> {
    const clampedTarget = Math.min(10000, Math.max(10, Math.round(dailyExpTarget || 100)));
    if (isTauriRuntime()) {
      return invoke<DashboardPayload>("update_limits", {
        dailyScrollLimit,
        dailyExpTarget: clampedTarget,
        deviceName,
      });
    }
    mockState.settings.daily_scroll_limit = dailyScrollLimit;
    mockState.settings.daily_exp_target = clampedTarget;
    if (deviceName.trim()) mockState.settings.device_name = deviceName.trim();
    return recomputeMock(false);
  },

  async updateDailyExpTarget(dailyExpTarget: number): Promise<DashboardPayload> {
    const clampedTarget = Math.min(10000, Math.max(10, Math.round(dailyExpTarget || 100)));
    if (isTauriRuntime()) {
      return invoke<DashboardPayload>("update_daily_exp_target", { dailyExpTarget: clampedTarget });
    }
    mockState.settings.daily_exp_target = clampedTarget;
    return recomputeMock(false);
  },

  async updateCustomBlockedDomains(domains: string[]): Promise<DashboardPayload> {
    if (isTauriRuntime()) {
      return invoke<DashboardPayload>("update_custom_blocked_domains", { domains });
    }
    const clean: string[] = [];
    for (const raw of domains) {
      let s = raw.trim().toLowerCase().replace(/^[a-z][a-z0-9+.-]*:\/\//, "");
      s = (s.split(/[/?#]/)[0] || "").split(":")[0] || "";
      s = s.replace(/^\.+|\.+$/g, "").replace(/^www\./, "");
      if (s && s.includes(".") && /^[a-z0-9-]+(?:\.[a-z0-9-]+)+$/.test(s) && !clean.includes(s)) {
        clean.push(s);
      }
      if (clean.length >= 30) break;
    }
    mockState.settings.custom_blocked_domains = clean;
    return recomputeMock(false);
  },

  async openExtensionFolder(): Promise<string> {
    if (isTauriRuntime()) {
      return invoke<string>("open_extension_folder");
    }
    return "Windows/extension";
  },

  async saveGoogleOauthConfig(clientId: string, clientSecret: string): Promise<void> {
    if (isTauriRuntime()) {
      await invoke("save_google_oauth_config", { clientId, clientSecret });
      return;
    }
    mockState.settings.gdrive_client_id = clientId.trim();
    mockState.settings.gdrive_client_configured = Boolean(clientId.trim());
  },

  async importGoogleOauthJson(rawJson: string): Promise<string> {
    if (isTauriRuntime()) {
      return invoke<string>("import_google_oauth_json", { rawJson });
    }
    const parsed = JSON.parse(rawJson);
    const node = parsed.installed || parsed.web || parsed;
    if (!node?.client_id) throw new Error("client_id tidak ditemukan pada berkas JSON");
    mockState.settings.gdrive_client_id = String(node.client_id);
    mockState.settings.gdrive_client_configured = true;
    return mockState.settings.gdrive_client_id;
  },

  async signInGoogle(): Promise<GoogleAuthResult> {
    if (isTauriRuntime()) {
      return invoke<GoogleAuthResult>("sign_in_google");
    }
    const nowIso = new Date().toISOString();
    mockState.settings.gdrive_connected = true;
    mockState.settings.gdrive_email = "pengguna@gmail.com";
    mockState.settings.gdrive_name = "Pengguna Stay Pro";
    mockState.settings.last_sync_at = nowIso;
    mockState.storage.cloud_files = [
      { name: "staypro-shared-state.json", size_bytes: 4280, modified_time: nowIso },
      { name: "staypro-device-win-preview-0001.json", size_bytes: 1940, modified_time: nowIso },
    ];
    mockState.storage.synced_devices = ["Windows-Desktop (Windows)", "Pixel-Android (Android)"];
    return {
      email: "pengguna@gmail.com",
      name: "Pengguna Stay Pro",
      message: "Terhubung ke Google Drive sebagai pengguna@gmail.com (preview lokal)",
    };
  },

  async disconnectGoogle(): Promise<void> {
    if (isTauriRuntime()) {
      await invoke("disconnect_google");
      return;
    }
    mockState.settings.gdrive_connected = false;
    mockState.settings.gdrive_email = "";
    mockState.settings.gdrive_name = "";
    mockState.storage.cloud_files = [];
    mockState.storage.synced_devices = [];
  },

  async openGoogleConsoleStep(step: string): Promise<void> {
    if (isTauriRuntime()) {
      await invoke("open_google_console_step", { step });
      return;
    }
    const urls: Record<string, string> = {
      project: "https://console.cloud.google.com/projectcreate",
      drive_api: "https://console.cloud.google.com/apis/library/drive.googleapis.com",
      auth_setup: "https://console.cloud.google.com/auth/overview",
      audience: "https://console.cloud.google.com/auth/audience",
      scopes: "https://console.cloud.google.com/auth/scopes",
      create_client: "https://console.cloud.google.com/auth/clients/create",
    };
    if (urls[step]) window.open(urls[step], "_blank", "noopener");
  },

  async detectDownloadsGoogleJson(): Promise<DetectedGoogleJson | null> {
    if (isTauriRuntime()) {
      return invoke<DetectedGoogleJson | null>("detect_downloads_google_json");
    }
    return {
      filename: "client_secret_staypro_demo.apps.googleusercontent.com.json",
      file_path: "C:\\Users\\Demo\\Downloads\\client_secret_staypro_demo.json",
      client_id_preview: "123456789012…tent.com",
    };
  },

  async applyDetectedGoogleJson(filePath: string): Promise<string> {
    if (isTauriRuntime()) {
      return invoke<string>("apply_detected_google_json", { filePath });
    }
    mockState.settings.gdrive_client_id = "123456789012-demo.apps.googleusercontent.com";
    mockState.settings.gdrive_client_configured = true;
    return mockState.settings.gdrive_client_id;
  },

  async completeOnboarding(dailyScrollLimit: number, dailyExpTarget: number): Promise<DashboardPayload> {
    if (isTauriRuntime()) {
      return invoke<DashboardPayload>("complete_onboarding", { dailyScrollLimit, dailyExpTarget });
    }
    mockState.settings.daily_scroll_limit = dailyScrollLimit;
    mockState.settings.daily_exp_target = dailyExpTarget;
    mockState.settings.onboarding_completed = true;
    return recomputeMock(false);
  },

  async resetOnboarding(): Promise<DashboardPayload> {
    if (isTauriRuntime()) {
      return invoke<DashboardPayload>("reset_onboarding");
    }
    mockState.settings.onboarding_completed = false;
    return recomputeMock(false);
  },

  async exportLocalBackup(): Promise<string> {
    if (isTauriRuntime()) {
      return invoke<string>("export_local_backup");
    }
    return JSON.stringify({ schema_version: 1, tasks: mockTasks, notes: Array.from(mockNotes.entries()) }, null, 2);
  },

  async importLocalBackup(rawJson: string): Promise<string> {
    if (isTauriRuntime()) {
      return invoke<string>("import_local_backup", { rawJson });
    }
    JSON.parse(rawJson);
    return "Cadangan JSON berhasil dipulihkan (preview lokal)";
  },

  async triggerSync(): Promise<SyncReport> {
    if (isTauriRuntime()) {
      return invoke<SyncReport>("trigger_sync");
    }
    if (!mockState.settings.gdrive_connected) {
      return {
        ok: false,
        pushed_buckets: 0,
        android_scroll_today: mockState.scroll.android,
        message: "Mode lokal aktif (belum login Google Drive).",
      };
    }
    mockState.settings.last_sync_at = new Date().toISOString();
    return {
      ok: true,
      pushed_buckets: 2,
      android_scroll_today: mockState.scroll.android,
      message: "Sinkronisasi Google Drive selesai (preview lokal)",
    };
  },

  async subscribeStateChanged(onChange: () => void): Promise<() => void> {
    if (!isTauriRuntime()) {
      return () => {};
    }
    return listen("staypro://state-changed", () => onChange());
  },
};
