// [Diubah oleh Gemini - 2026-12-07] Renderer UI Stay Pro v1.6 (Status Live Browser Extension, Situs Distraksi Kustom, Guided Onboarding, Google Drive, MMORPG Quest, & Fit 100vh)
import { icons } from "./icons";
import { difficultyMeta, TASK_DIFFICULTIES } from "./rpg";
import type {
  ActivitySuggestion,
  CalendarMonthPayload,
  DashboardPayload,
  DayDetailPayload,
  DetectedGoogleJson,
  MascotState,
} from "./types";

export type TabId = "dashboard" | "calendar" | "activities" | "settings";

export interface UiRenderContext {
  data: DashboardPayload;
  tab: TabId;
  theme: "dark" | "light";
  activeSuggestion: ActivitySuggestion | null;
  calendarMonth: CalendarMonthPayload | null;
  selectedDate: string;
  dayDetail: DayDetailPayload | null;
  activityFilter: string;
  editingExpTarget: boolean;
  onboardingStep: 1 | 2;
  onboardingScroll: number;
  onboardingExp: number;
  detectedGoogleJson: DetectedGoogleJson | null;
  toastText: string | null;
  toastKind: "normal" | "levelup";
}

const MASCOT_SVG_MAP: Record<MascotState, string> = {
  mascot_normal: "/mascot/sora/sora-normal.svg",
  mascot_berapi: "/mascot/sora/sora-berapi-api.svg",
  mascot_api_sedang: "/mascot/sora/sora-api-sedang.svg",
  mascot_selesai: "/mascot/sora/sora-selesai.svg",
  mascot_focus: "/mascot/sora/sora-focus.svg",
  mascot_frozen_1: "/mascot/sora/sora-frozen-1.svg",
  mascot_frozen_2: "/mascot/sora/sora-frozen-2.svg",
  mascot_frozen_3: "/mascot/sora/sora-frozen-3.svg",
  mascot_abu_gosong: "/mascot/sora/sora-abu-gosong.svg",
  mascot_bosan: "/mascot/sora/sora-bosan.svg",
};

const MONTHS_ID = [
  "Januari",
  "Februari",
  "Maret",
  "April",
  "Mei",
  "Juni",
  "Juli",
  "Agustus",
  "September",
  "Oktober",
  "November",
  "Desember",
];

const DAYS_ID = ["Minggu", "Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu"];

function esc(s: string): string {
  return s
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;")
    .replaceAll('"', "&quot;");
}

function formatTimer(sec: number): string {
  const safe = Math.max(0, Math.floor(sec));
  const m = Math.floor(safe / 60);
  const s = safe % 60;
  return `${String(m).padStart(2, "0")}:${String(s).padStart(2, "0")}`;
}

function formatFullDateId(iso: string): string {
  const parts = iso.split("-").map(Number);
  if (parts.length !== 3) return iso;
  const d = new Date(parts[0], parts[1] - 1, parts[2]);
  return `${DAYS_ID[d.getDay()]}, ${parts[2]} ${MONTHS_ID[parts[1] - 1]} ${parts[0]}`;
}

function formatShortDateId(iso: string): string {
  const parts = iso.split("-").map(Number);
  if (parts.length !== 3) return iso;
  return `${parts[2]} ${MONTHS_ID[parts[1] - 1].slice(0, 3)}`;
}

function categoryLabel(cat: string): string {
  const map: Record<string, string> = {
    fisik: "Fisik",
    belajar: "Belajar",
    hobi: "Hobi",
    sosial: "Sosial",
    istirahat: "Istirahat",
    lainnya: "Lainnya",
  };
  return map[cat] ?? "Lainnya";
}

function flameLabel(level: string, frozenDays: number): string {
  if (frozenDays > 0) return `Membeku ${frozenDays}/3`;
  if (level === "berapi_api") return "Berapi-api";
  if (level === "api_sedang") return "Api sedang";
  return "Abu gosong";
}

function flameTagHtml(data: DashboardPayload): string {
  if (data.active_focus) return `<span class="tag tag-focus">${icons.shield()} Mode fokus</span>`;
  if (data.frozen_days > 0) {
    return `<span class="tag tag-frozen">${icons.snowflake()} Membeku ${data.frozen_days}/${data.settings.max_frozen_days} hari</span>`;
  }
  if (data.flame_level === "berapi_api") {
    return `<span class="tag tag-berapi">${icons.flame()} Level 1 · Berapi-api</span>`;
  }
  if (data.flame_level === "api_sedang") {
    return `<span class="tag tag-sedang">${icons.flame()} Level 2 · Api sedang</span>`;
  }
  return `<span class="tag">Level 3 · Abu gosong</span>`;
}

function quotaTagHtml(level: string): string {
  if (level === "blocked") return `<span class="tag tag-negative">Terblokir</span>`;
  if (level === "warn_80") return `<span class="tag tag-sedang">80% batas</span>`;
  return `<span class="tag tag-positive">Dalam batas</span>`;
}

function difficultyOptionsHtml(compact = false): string {
  return TASK_DIFFICULTIES.map(
    (d) =>
      `<option value="${d.id}" ${d.id === "sedang" ? "selected" : ""}>${
        compact
          ? `${d.rank} +${d.defaultExp}`
          : `${d.rank} · ${d.label} (${d.defaultExp})`
      }</option>`
  ).join("");
}

function rankBadgeHtml(diff: string): string {
  const m = difficultyMeta(diff);
  return `<span class="rank-chip rank-${m.rank.toLowerCase()}" title="Berat tugas: ${m.label} (+${m.defaultExp} XP)">${m.rank}</span>`;
}

// ============================================================================
// 1. BERANDA (MMORPG Character HUD + Daily Quest EXP Bar + Fit 100vh)
// ============================================================================
function renderDashboardTab(ctx: UiRenderContext): string {
  const { data, activeSuggestion, editingExpTarget } = ctx;
  const { rpg } = data;
  const limit = Math.max(1, data.settings.daily_scroll_limit);
  const ratio = Math.min(1, data.scroll.total / limit);
  const dailyXpRatio = Math.min(1, rpg.daily_exp_earned / Math.max(1, rpg.daily_exp_target));
  const doneCount = data.tasks.filter((t) => t.is_completed).length;
  const mascotSrc = MASCOT_SVG_MAP[data.mascot_state] ?? MASCOT_SVG_MAP.mascot_normal;

  const freezeBars = Array.from({ length: data.settings.max_frozen_days }, (_, i) => {
    const used = i < data.frozen_days ? "used" : "";
    return `<span class="freeze-bar ${used}"></span>`;
  }).join("");

  const taskRows =
    data.tasks.length === 0
      ? `<div class="empty-state">Belum ada quest hari ini. Pilih berat tugas (Rank E–S) lalu klik Tambah.</div>`
      : data.tasks
          .map(
            (t) => `
          <div class="row-item ${t.is_completed ? "done" : ""}">
            <button class="check-btn ${t.is_completed ? "checked" : ""}" data-action="toggle-task" data-id="${esc(t.id)}" aria-label="Tandai quest selesai">${t.is_completed ? icons.check() : ""}</button>
            <span class="row-title" title="${esc(t.title)}">${esc(t.title)}</span>
            ${rankBadgeHtml(t.difficulty)}
            <span class="xp-pill ${t.is_completed ? "earned" : ""}">+${t.exp_reward} XP</span>
            ${t.is_priority ? `<span class="dot-prio" title="Quest prioritas"></span>` : ""}
            <button class="btn btn-ghost btn-icon" data-action="delete-task" data-id="${esc(t.id)}" aria-label="Hapus quest">${icons.trash()}</button>
          </div>`
          )
          .join("");

  const upcomingRows =
    data.upcoming.length === 0
      ? `<div class="empty-state">Belum ada quest atau catatan mendatang. Buka Kalender & Analitik untuk menjadwalkan.</div>`
      : data.upcoming
          .map(
            (u) => `
          <button class="upcoming-item" data-action="jump-date" data-date="${esc(u.date)}">
            <span class="upcoming-date">${esc(formatShortDateId(u.date))}</span>
            <span class="upcoming-body">
              <div class="upcoming-title">${esc(u.title)}</div>
              <div class="upcoming-kind">${u.kind === "note" ? "Catatan harian" : u.is_priority ? "Quest prioritas" : "Quest terjadwal"}</div>
            </span>
            ${
              u.kind === "note"
                ? icons.note()
                : `${rankBadgeHtml(u.difficulty)}<span class="xp-pill">+${u.exp_reward} XP</span>`
            }
          </button>`
          )
          .join("");

  const focusBlock = data.active_focus
    ? `
      <div class="card-head">
        <h2 class="card-title">Focus Mode berjalan</h2>
        <span class="tag tag-focus">${icons.shield()} Blokir aktif</span>
      </div>
      <div class="focus-clock" id="focus-countdown">${formatTimer(data.active_focus.remaining_sec)}</div>
      <div class="btn-row">
        <button class="btn btn-positive" data-action="finish-focus" data-completed="true">Selesaikan (+${Math.min(300, data.active_focus.target_minutes * 2)} XP)</button>
        <button class="btn btn-danger" data-action="finish-focus" data-completed="false">Batalkan</button>
      </div>`
    : `
      <div class="card-head">
        <h2 class="card-title">Focus Mode</h2>
        <span class="card-meta">Kunci sosmed · +2 XP/mnt</span>
      </div>
      <p class="card-meta" style="margin:0 0 10px 0;line-height:1.4">Ekstensi menahan TikTok, Shorts, dan Reels sampai timer tuntas untuk bonus EXP fokus.</p>
      <div class="btn-row" style="gap:6px">
        <button class="btn btn-primary btn-sm" data-action="start-focus" data-mins="25">${icons.clock()} 25m (+50 XP)</button>
        <button class="btn btn-sm" data-action="start-focus" data-mins="15">15m (+30)</button>
        <button class="btn btn-sm" data-action="start-focus" data-mins="45">45m (+90)</button>
      </div>`;

  const sug = activeSuggestion ?? data.highlighted_suggestion;
  const suggestionBlock = sug
    ? `
      <div class="suggestion-panel">
        <div class="suggestion-meta">
          <span style="display:inline-flex;align-items:center;gap:5px">${icons.compass()} ${esc(categoryLabel(sug.category))}</span>
          <span class="xp-pill">+${sug.exp_reward} XP</span>
        </div>
        <div class="suggestion-text">${esc(sug.title)}</div>
      </div>
      <div class="btn-row">
        <button class="btn btn-positive btn-sm" data-action="choose-suggestion" data-id="${esc(sug.id)}">${icons.zap()} Lakukan (+${sug.exp_reward} XP)</button>
        <button class="btn btn-sm" data-action="next-suggestion">Saran lain</button>
      </div>`
    : `<div class="empty-state">Belum ada daftar aktivitas pengganti.</div>`;

  const dailyTargetHeaderRight = editingExpTarget
    ? `
      <form class="exp-target-inline" id="daily-exp-target-form">
        <input class="input input-xs mono" id="daily-exp-target-input" type="number" min="10" max="10000" step="10" value="${rpg.daily_exp_target}" aria-label="Target poin harian" required />
        <button class="btn btn-primary btn-xs" type="submit">Simpan</button>
        <button class="btn btn-ghost btn-xs" type="button" data-action="cancel-exp-target">Batal</button>
      </form>`
    : `
      <div class="daily-quest-nums">
        <span class="mono" style="font-size:13px;font-weight:500">${rpg.daily_exp_earned}</span>
        <span class="card-meta tabular">/ ${rpg.daily_exp_target} XP</span>
        <button class="btn btn-ghost btn-xs" type="button" data-action="edit-exp-target" title="Atur target poin harian">${icons.edit()} Atur</button>
      </div>`;

  return `
    <div class="view-body home-grid">
      <div class="home-top">
        <section class="card hero-card">
          <div class="sora-hero">
            <div class="sora-avatar">
              <img src="${mascotSrc}" alt="Sora ${esc(data.mascot_state)}" />
              <span class="avatar-lv-pill">Lv. ${rpg.level}</span>
            </div>
            <div style="min-width:0">
              <div class="btn-row" style="gap:6px;align-items:center">
                ${flameTagHtml(data)}
                <span class="tag tag-streak">${icons.award()} Streak ${data.streak_count} hr</span>
                ${data.streak_state === "thawed" ? `<span class="tag tag-positive">Es mencair</span>` : ""}
              </div>
              <p class="sora-message">${esc(data.mascot_microcopy)}</p>

              <div class="daily-quest-box">
                <div class="daily-quest-head">
                  <div class="daily-quest-label">
                    ${icons.sword()}
                    <span>Poin harian</span>
                    <span class="quest-rank-pill ${rpg.daily_clear ? "clear" : ""}">${esc(rpg.daily_rank)}</span>
                  </div>
                  ${dailyTargetHeaderRight}
                </div>
                <div class="xp-bar-track" role="progressbar" aria-valuenow="${rpg.daily_exp_earned}" aria-valuemax="${rpg.daily_exp_target}">
                  <div class="xp-bar-fill ${rpg.daily_clear ? "clear" : ""}" style="transform:scaleX(${dailyXpRatio.toFixed(3)})"></div>
                  <div class="xp-bar-ticks"><span></span><span></span><span></span></div>
                </div>
                <div class="daily-quest-foot">
                  <span class="tabular">Tugas ${rpg.daily_task_exp} XP · Aktivitas ${rpg.daily_activity_exp} XP${rpg.daily_focus_exp > 0 ? ` · Fokus ${rpg.daily_focus_exp} XP` : ""}</span>
                  <span class="freeze-inline">
                    <span>Beku ${data.frozen_days}/${data.settings.max_frozen_days}</span>
                    <span class="freeze-meter mini">${freezeBars}</span>
                  </span>
                </div>
              </div>
            </div>
          </div>
        </section>

        <section class="card">
          <div class="card-head">
            <h2 class="card-title">Scroll harian gabungan</h2>
            ${quotaTagHtml(data.alert_level)}
          </div>
          <div class="scroll-figure">
            <span class="big">${data.scroll.total}</span>
            <span class="cap">/ ${data.settings.daily_scroll_limit} scroll</span>
          </div>
          <div class="quota-track">
            <div class="quota-fill ${data.alert_level}" style="transform:scaleX(${ratio.toFixed(3)})"></div>
            <div class="quota-tick" title="Peringatan 80%"></div>
          </div>
          <div class="device-split">
            <div class="device-cell"><span>Windows</span><strong>${data.scroll.windows}</strong></div>
            <div class="device-cell"><span>Android</span><strong>${data.scroll.android}</strong></div>
          </div>
          <div class="platform-inline">
            <span>TikTok ${data.scroll.tiktok}</span>
            <span>Shorts ${data.scroll.yt_shorts}</span>
            <span>Reels ${data.scroll.ig_reels}</span>
          </div>
        </section>
      </div>

      <div class="home-bottom">
        <div class="home-col-left">
          <section class="card">
            <div class="card-head">
              <div style="display:flex;align-items:baseline;gap:8px">
                <h2 class="card-title">Quest & tugas hari ini</h2>
                <span class="card-meta tabular">${doneCount}/${data.tasks.length} tuntas</span>
              </div>
              <button class="btn btn-ghost btn-sm" data-tab="calendar">${icons.calendar()} Jadwalkan di Kalender</button>
            </div>
            <form class="inline-form" id="add-task-form">
              <input class="input" id="task-title-input" placeholder="Tulis quest atau tugas hari ini" maxlength="120" required />
              <select class="select select-diff" id="task-diff-input" aria-label="Berat tugas">
                ${difficultyOptionsHtml(false)}
              </select>
              <label class="prio-toggle" id="home-prio-label" title="Tandai quest prioritas">
                <input type="checkbox" id="task-priority-input" />
                <span class="prio-dot"></span>
                <span>Prioritas</span>
              </label>
              <button class="btn btn-primary" type="submit">${icons.plus()} Tambah</button>
            </form>
            <div class="row-list">${taskRows}</div>
          </section>

          <section class="card">
            <div class="card-head">
              <h2 class="card-title">Agenda dan catatan mendatang</h2>
              <button class="btn btn-ghost btn-sm" data-tab="calendar">Buka kalender</button>
            </div>
            <div class="row-list">${upcomingRows}</div>
          </section>
        </div>

        <div class="home-col-right">
          <section class="card">${focusBlock}</section>
          <section class="card">
            <div class="card-head">
              <h2 class="card-title">Aktivitas pengganti scroll</h2>
              <span class="card-meta">Side-quest EXP</span>
            </div>
            ${suggestionBlock}
            <div class="flame-rule-foot">
              <span><i class="legend-swatch" style="background:var(--accent)"></i>Berapi-api cairkan beku</span>
              <span><i class="legend-swatch" style="background:var(--amber)"></i>Api sedang lanjut streak</span>
              <span><i class="legend-swatch" style="background:var(--frost)"></i>Abu gosong beku maks 3 hr</span>
            </div>
          </section>
        </div>
      </div>
    </div>
  `;
}

// ============================================================================
// 2. KALENDER & ANALITIK TERPADU (Fit 100vh)
// ============================================================================
function renderCompactChartSvg(data: DashboardPayload): string {
  const recent7 = data.history_14d.slice(-7);
  const maxVal = Math.max(data.settings.daily_scroll_limit, ...recent7.map((d) => d.total_scroll), 10);
  const plotTop = 14;
  const plotBottom = 94;
  const plotH = plotBottom - plotTop;
  const limitY = plotBottom - Math.round((data.settings.daily_scroll_limit / maxVal) * plotH);

  const gridLines = [0, 0.5, 1]
    .map((f) => {
      const y = plotBottom - Math.round(f * plotH);
      const val = Math.round(f * maxVal);
      return `
        <line x1="34" y1="${y}" x2="624" y2="${y}" stroke="currentColor" stroke-opacity="0.08" stroke-width="1"/>
        <text x="26" y="${y + 4}" text-anchor="end" fill="currentColor" fill-opacity="0.45" font-size="10" font-family="Cascadia Mono,monospace">${val}</text>`;
    })
    .join("");

  const bars = recent7
    .map((d, idx) => {
      const x = 58 + idx * 80;
      const winH = Math.round((d.windows_scroll / maxVal) * plotH);
      const andH = Math.round((d.android_scroll / maxVal) * plotH);
      const winY = plotBottom - winH;
      const andY = winY - andH;
      const over = d.total_scroll > data.settings.daily_scroll_limit;
      return `
        <g>
          <rect x="${x}" y="${winY}" width="32" height="${winH}" rx="2" fill="${over ? "#e5484d" : "#e86a24"}"/>
          <rect x="${x}" y="${andY}" width="32" height="${andH}" rx="2" fill="#38bdf8" fill-opacity="0.82"/>
          <text x="${x + 16}" y="${Math.max(10, andY - 4)}" text-anchor="middle" fill="currentColor" fill-opacity="0.82" font-size="10" font-family="Cascadia Mono,monospace">${d.total_scroll}</text>
          <text x="${x + 16}" y="110" text-anchor="middle" fill="currentColor" fill-opacity="0.52" font-size="10" font-family="Cascadia Mono,monospace">${d.score_date.slice(5)}</text>
        </g>`;
    })
    .join("");

  return `
    <svg class="chart-svg" viewBox="0 0 640 116" preserveAspectRatio="xMidYMid meet" style="color:var(--text-primary)">
      ${gridLines}
      <line x1="34" y1="${limitY}" x2="624" y2="${limitY}" stroke="#eab308" stroke-width="1.3" stroke-dasharray="4 4"/>
      ${bars}
    </svg>`;
}

function renderCalendarAnalyticsTab(ctx: UiRenderContext): string {
  const { calendarMonth, selectedDate, dayDetail, data } = ctx;
  if (!calendarMonth) {
    return `<div class="view-body"><section class="card"><div class="empty-state">Memuat kalender...</div></section></div>`;
  }

  const monthTitle = `${MONTHS_ID[calendarMonth.month - 1]} ${calendarMonth.year}`;
  const totalSlots = calendarMonth.first_weekday_mon0 + calendarMonth.days_in_month;
  const weekRows = Math.ceil(totalSlots / 7);
  const blanks = Array.from({ length: calendarMonth.first_weekday_mon0 }, () => `<div class="cal-blank"></div>`).join("");

  const cells = calendarMonth.days
    .map((day) => {
      const classes = ["cal-day"];
      if (day.is_today) classes.push("is-today");
      if (day.date === selectedDate) classes.push("is-selected");
      if (day.streak_state === "frozen" || day.frozen_days > 0) classes.push("is-frozen");
      else if (day.flame_level === "berapi_api") classes.push("is-berapi");
      else if (day.flame_level === "api_sedang") classes.push("is-sedang");
      else if (day.flame_level === "abu_gosong") classes.push("is-abu");

      const soraBadge =
        day.mascot_state && !day.is_future
          ? `<img class="cal-sora-mini" src="${MASCOT_SVG_MAP[day.mascot_state] ?? MASCOT_SVG_MAP.mascot_normal}" alt="${esc(day.mascot_state)}" />`
          : "";

      const taskChip = day.first_task_title
        ? `<div class="cal-chip ${day.has_priority_task ? "prio" : ""}" title="${esc(day.first_task_title)}">${esc(day.first_task_title)}</div>`
        : day.note_preview
          ? `<div class="cal-chip note" title="${esc(day.note_preview)}">${esc(day.note_preview)}</div>`
          : "";

      const footerParts: string[] = [];
      if (!day.is_future && day.flame_level) {
        footerParts.push(day.frozen_days > 0 ? `Beku ${day.frozen_days}/3` : `${day.total_scroll} scr`);
      }
      if (!day.is_future && day.daily_exp_earned > 0) {
        footerParts.push(`${day.daily_exp_earned} XP`);
      } else if (day.tasks_total > 0) {
        footerParts.push(`${day.tasks_completed}/${day.tasks_total} tgs`);
      }
      if (day.note_preview) {
        footerParts.push("Catatan");
      }

      return `
        <button class="${classes.join(" ")}" data-action="select-date" data-date="${esc(day.date)}">
          <div class="cal-day-top">
            <span class="cal-num">${day.day_of_month}</span>
            ${soraBadge}
          </div>
          ${taskChip}
          ${footerParts.length > 0 ? `<div class="cal-indicators">${esc(footerParts.join(" · "))}</div>` : ""}
        </button>`;
    })
    .join("");

  const recent7 = data.history_14d.slice(-7);
  const sum7 = recent7.reduce((acc, d) => acc + d.total_scroll, 0);
  const avg7 = recent7.length > 0 ? Math.round(sum7 / recent7.length) : 0;
  const exp7 = recent7.reduce((acc, d) => acc + (d.daily_exp_earned || 0), 0);

  const detail = dayDetail;
  const periodBadge = detail
    ? detail.is_today
      ? `<span class="tag tag-berapi">Hari ini</span>`
      : detail.is_future
        ? `<span class="tag tag-focus">Mendatang</span>`
        : `<span class="tag">Riwayat</span>`
    : "";

  const scoreBox = detail?.score
    ? `
      <div class="inspector-score">
        <img src="${MASCOT_SVG_MAP[detail.score.mascot_state] ?? MASCOT_SVG_MAP.mascot_normal}" alt="${esc(detail.score.mascot_state)}" />
        <div style="min-width:0;flex:1">
          <div style="font-size:13.5px;font-weight:500">${esc(flameLabel(detail.score.flame_level, detail.score.frozen_days))} · Streak ${detail.score.streak_count} hr</div>
          <div class="card-meta tabular">${detail.score.total_scroll} scroll (Win ${detail.score.windows_scroll} · And ${detail.score.android_scroll}) · ${detail.score.daily_exp_earned}/${detail.score.daily_exp_target} XP</div>
        </div>
      </div>`
    : "";

  const dayTasksHtml =
    !detail || detail.tasks.length === 0
      ? `<div class="empty-state">Belum ada quest pada tanggal ini.</div>`
      : detail.tasks
          .map(
            (t) => `
          <div class="row-item ${t.is_completed ? "done" : ""}">
            <button class="check-btn ${t.is_completed ? "checked" : ""}" data-action="toggle-task" data-id="${esc(t.id)}" aria-label="Centang quest">${t.is_completed ? icons.check() : ""}</button>
            <span class="row-title" title="${esc(t.title)}">${esc(t.title)}</span>
            ${rankBadgeHtml(t.difficulty)}
            <span class="xp-pill ${t.is_completed ? "earned" : ""}">+${t.exp_reward}</span>
            ${t.is_priority ? `<span class="dot-prio" title="Prioritas"></span>` : ""}
            <button class="btn btn-ghost btn-icon" data-action="delete-task" data-id="${esc(t.id)}" aria-label="Hapus quest">${icons.trash()}</button>
          </div>`
          )
          .join("");

  const upcomingJump =
    data.upcoming.length === 0
      ? `<div class="empty-state">Tidak ada agenda mendatang.</div>`
      : data.upcoming
          .map(
            (u) => `
          <button class="upcoming-item" data-action="jump-date" data-date="${esc(u.date)}">
            <span class="upcoming-date">${esc(formatShortDateId(u.date))}</span>
            <span class="upcoming-body">
              <div class="upcoming-title">${esc(u.title)}</div>
              <div class="upcoming-kind">${u.kind === "note" ? "Catatan" : `Quest +${u.exp_reward} XP`}</div>
            </span>
          </button>`
          )
          .join("");

  return `
    <div class="view-body cal-analytics-layout">
      <div class="cal-left-col">
        <section class="card">
          <div class="cal-toolbar">
            <div class="cal-toolbar-left">
              <span class="cal-month-title">${esc(monthTitle)}</span>
              <div class="cal-legend">
                <span class="legend-item"><span class="legend-swatch" style="background:var(--accent)"></span>Berapi</span>
                <span class="legend-item"><span class="legend-swatch" style="background:var(--amber)"></span>Sedang</span>
                <span class="legend-item"><span class="legend-swatch" style="background:var(--frost)"></span>Beku</span>
                <span class="legend-item"><span class="legend-swatch" style="background:var(--text-muted)"></span>Abu</span>
                <span class="legend-item"><span class="legend-swatch" style="background:var(--focus)"></span>Catatan</span>
              </div>
            </div>
            <div class="cal-nav">
              <button class="btn btn-sm btn-icon" data-action="cal-prev" aria-label="Bulan sebelumnya">${icons.chevronLeft()}</button>
              <button class="btn btn-sm" data-action="cal-today">Hari ini</button>
              <button class="btn btn-sm btn-icon" data-action="cal-next" aria-label="Bulan berikutnya">${icons.chevronRight()}</button>
            </div>
          </div>

          <div class="cal-weekdays">
            <div class="cal-weekday">Sen</div>
            <div class="cal-weekday">Sel</div>
            <div class="cal-weekday">Rab</div>
            <div class="cal-weekday">Kam</div>
            <div class="cal-weekday">Jum</div>
            <div class="cal-weekday">Sab</div>
            <div class="cal-weekday">Min</div>
          </div>

          <div class="cal-grid" style="--cal-weeks:${weekRows}">
            ${blanks}
            ${cells}
          </div>
        </section>

        <section class="card" style="padding:10px 14px">
          <div class="chart-head">
            <div class="chart-head-left">
              <h2 class="card-title">Analitik 7 hari</h2>
              <span class="card-meta tabular">Scroll ${avg7}/hr · EXP ${exp7}</span>
            </div>
            <div class="cal-legend nowrap">
              <span class="legend-item"><span class="legend-swatch" style="background:var(--accent)"></span>Windows</span>
              <span class="legend-item"><span class="legend-swatch" style="background:var(--frost)"></span>Android</span>
              <span class="legend-item"><span class="legend-swatch" style="background:var(--amber)"></span>Batas ${data.settings.daily_scroll_limit}</span>
            </div>
          </div>
          <div class="chart-body">${renderCompactChartSvg(data)}</div>
        </section>
      </div>

      <section class="card inspector-card">
        <div class="card-head">
          <h2 class="card-title">${esc(formatFullDateId(selectedDate))}</h2>
          ${periodBadge}
        </div>

        ${scoreBox}

        <div style="flex-shrink:0">
          <div class="inspector-label-row">
            <span>Catatan tanggal ini</span>
            <span class="card-meta">Tersimpan lokal</span>
          </div>
          <form id="day-note-form">
            <textarea class="textarea" id="day-note-input" placeholder="Tulis catatan, evaluasi, atau pengingat tanggal ini">${esc(detail?.note ?? "")}</textarea>
            <div class="btn-row" style="margin-top:6px;justify-content:flex-end">
              <button class="btn btn-primary btn-sm" type="submit">Simpan catatan</button>
            </div>
          </form>
        </div>

        <div class="inspector-block grow">
          <div class="inspector-label-row">
            <span>Quest pada tanggal ini</span>
            <span class="card-meta tabular">${detail ? detail.tasks.length : 0} quest</span>
          </div>
          <form class="inline-form" id="cal-add-task-form" style="margin-bottom:8px">
            <input class="input" id="cal-task-title" placeholder="Tambah quest untuk ${esc(formatShortDateId(selectedDate))}" maxlength="120" required />
            <select class="select select-diff-sm" id="cal-task-diff" aria-label="Berat quest">
              ${difficultyOptionsHtml(true)}
            </select>
            <label class="prio-toggle" id="cal-prio-label" title="Tandai prioritas">
              <input type="checkbox" id="cal-task-prio" />
              <span class="prio-dot"></span>
            </label>
            <button class="btn btn-primary btn-icon" type="submit" aria-label="Tambah quest">${icons.plus()}</button>
          </form>
          <div class="row-list">${dayTasksHtml}</div>
        </div>

        <div class="inspector-block upcoming-block">
          <div class="inspector-label-row">
            <span>Agenda mendatang</span>
            <span class="card-meta tabular">${data.upcoming.length} item</span>
          </div>
          <div class="row-list">${upcomingJump}</div>
        </div>
      </section>
    </div>
  `;
}

// ============================================================================
// 3. AKTIVITAS PENGGANTI (Side-Quest EXP Rewards + Fit 100vh)
// ============================================================================
function renderActivitiesTab(ctx: UiRenderContext): string {
  const { data, activityFilter } = ctx;
  const cats = ["semua", "fisik", "belajar", "hobi", "sosial", "istirahat"];
  const filtered =
    activityFilter === "semua"
      ? data.suggestions
      : data.suggestions.filter((s) => s.category === activityFilter);

  const tiles =
    filtered.length === 0
      ? `<div class="empty-state">Belum ada aktivitas pada kategori ini.</div>`
      : filtered
          .map(
            (s) => `
          <div class="activity-tile">
            <span class="tag">${esc(categoryLabel(s.category))}</span>
            <span class="row-title" title="${esc(s.title)}">${esc(s.title)}</span>
            <span class="xp-pill">+${s.exp_reward} XP</span>
            <span class="card-meta mono">${s.times_chosen}×</span>
            <button class="btn btn-sm btn-positive" data-action="choose-suggestion" data-id="${esc(s.id)}">Klaim</button>
          </div>`
          )
          .join("");

  return `
    <div class="view-body activities-layout">
      <section class="card">
        <div class="card-head">
          <h2 class="card-title">Side-quest & aktivitas pengganti scroll</h2>
          <span class="tag tag-positive tabular">${icons.zap()} Poin aktivitas hari ini: ${data.rpg.daily_activity_exp} XP</span>
        </div>
        <form class="inline-form" id="add-suggestion-form">
          <input class="input" id="sug-title-input" placeholder="Tambah aktivitas atau hobi baru" maxlength="120" required />
          <select class="select" id="sug-cat-input" style="max-width:130px">
            <option value="fisik">Fisik</option>
            <option value="belajar">Belajar</option>
            <option value="hobi">Hobi</option>
            <option value="sosial">Sosial</option>
            <option value="istirahat">Istirahat</option>
          </select>
          <select class="select" id="sug-exp-input" style="max-width:154px" aria-label="Poin EXP aktivitas">
            <option value="10">+10 XP · Ringan</option>
            <option value="15" selected>+15 XP · Standar</option>
            <option value="20">+20 XP · Fokus</option>
            <option value="30">+30 XP · Dalam</option>
            <option value="50">+50 XP · Sesi Besar</option>
          </select>
          <button class="btn btn-primary" type="submit">${icons.plus()} Simpan</button>
        </form>
        <div class="filter-row">
          ${cats
            .map(
              (c) =>
                `<button class="filter-pill ${activityFilter === c ? "active" : ""}" data-action="filter-activity" data-cat="${c}">${c === "semua" ? "Semua" : categoryLabel(c)}</button>`
            )
            .join("")}
        </div>
        <div class="activity-grid">${tiles}</div>
      </section>
    </div>
  `;
}

function formatKb(bytes: number): string {
  if (bytes < 1024) return `${Math.max(1, bytes)} B`;
  return `${(bytes / 1024).toFixed(1)} KB`;
}

function renderGoogleGuidedSetup(
  detected: DetectedGoogleJson | null,
  clientId: string,
  compact = false
): string {
  const detectedBanner = detected
    ? `
      <div class="detected-json-box">
        <div style="min-width:0;flex:1">
          <div style="font-size:12px;font-weight:500;color:var(--positive)">Terdeteksi di Downloads</div>
          <div class="card-meta mono" style="white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${esc(detected.filename)}</div>
        </div>
        <button class="btn btn-positive btn-sm" type="button" data-action="apply-detected-json" data-path="${esc(detected.file_path)}">Pakai file ini</button>
      </div>`
    : `
      <div class="btn-row" style="align-items:center;gap:6px">
        <button class="btn btn-sm" type="button" data-action="scan-downloads-json">${icons.refresh()} Pindai Downloads</button>
        <button class="btn btn-sm" type="button" data-action="pick-google-json">${icons.upload()} Pilih file JSON</button>
      </div>`;

  return `
    <div class="console-steps-grid">
      <button class="btn btn-sm console-step-btn" type="button" data-action="open-console-step" data-step="project">
        <span class="console-step-copy"><strong>1. Buat Proyek</strong><small>Nama bebas, mis. Stay Pro</small></span> ${icons.externalLink()}
      </button>
      <button class="btn btn-sm console-step-btn" type="button" data-action="open-console-step" data-step="drive_api">
        <span class="console-step-copy"><strong>2. Aktifkan Drive API</strong><small>Klik tombol Enable</small></span> ${icons.externalLink()}
      </button>
      <button class="btn btn-sm console-step-btn" type="button" data-action="open-console-step" data-step="audience">
        <span class="console-step-copy"><strong>3. Publish (Production)</strong><small>Branding → Publish app</small></span> ${icons.externalLink()}
      </button>
      <button class="btn btn-sm console-step-btn" type="button" data-action="open-console-step" data-step="create_client">
        <span class="console-step-copy"><strong>4. Buat Desktop JSON</strong><small>Desktop app → Unduh JSON</small></span> ${icons.externalLink()}
      </button>
    </div>
    <input type="file" id="google-json-file" accept=".json,application/json" style="display:none" />
    ${detectedBanner}
    ${
      compact
        ? ""
        : `
      <form id="google-oauth-form" style="margin-top:8px">
        <div class="field-row">
          <div class="field" style="margin-bottom:6px">
            <label for="g-client-id">Atau isi OAuth Client ID</label>
            <input class="input" id="g-client-id" placeholder="xxxx.apps.googleusercontent.com" value="${esc(clientId)}" required />
          </div>
          <div class="field" style="margin-bottom:6px">
            <label for="g-client-secret">Client Secret (opsional)</label>
            <input class="input" id="g-client-secret" type="password" placeholder="GOCSPX-..." />
          </div>
        </div>
        <button class="btn btn-sm" type="submit">Simpan OAuth</button>
      </form>`
    }
  `;
}

// ============================================================================
// 0. ONBOARDING / LAYAR LOGIN TERARAH (Pertama Kali Buka — Fit 100vh)
// ============================================================================
function renderOnboardingView(ctx: UiRenderContext): string {
  const { data, theme, onboardingStep, onboardingScroll, onboardingExp, detectedGoogleJson, toastText, toastKind } = ctx;

  const step1Body = `
    <div class="onb-hero">
      <div class="onb-mascot">
        <img src="/mascot/sora/sora-normal.svg" alt="Sora" />
      </div>
      <div>
        <h1 class="page-title" style="font-size:21px">Selamat datang di Stay Pro</h1>
        <p class="page-subtitle" style="margin-top:4px;line-height:1.45">
          Pilih cara menyimpan data agar hitungan scroll, quest MMORPG, EXP, dan catatan Anda tersinkron rapi antara Windows dan Android.
        </p>
      </div>
    </div>

    <div class="onb-panel">
      <div class="card-head" style="margin-bottom:8px">
        <h2 class="card-title">Opsi 1 · Sinkronisasi Google Drive (Direkomendasikan)</h2>
        <span class="tag tag-positive">Gratis · 0 Server</span>
      </div>
      <p class="card-meta" style="margin:0 0 10px 0;line-height:1.45">
        Data disimpan di folder tersembunyi <code class="mono">appDataFolder</code> pada Google Drive pribadi Anda — cukup 1 klik login Google di HP dan laptop.
      </p>

      ${
        data.settings.gdrive_connected
          ? `
        <div class="gdrive-account-box" style="margin-bottom:10px">
          <div class="gdrive-avatar">${icons.googleG()}</div>
          <div style="min-width:0;flex:1">
            <div style="font-size:13.5px;font-weight:500">${esc(data.settings.gdrive_name || "Akun Google")}</div>
            <div class="card-meta">${esc(data.settings.gdrive_email)}</div>
          </div>
          <span class="tag tag-positive">Terhubung</span>
        </div>
        <button class="btn btn-primary" style="width:100%" type="button" data-action="onboarding-next-local">Lanjut atur target harian</button>
        `
          : data.settings.gdrive_client_configured
            ? `
        <button class="btn btn-google" type="button" data-action="sign-in-google">
          ${icons.googleG()}
          <span>Masuk dengan Google</span>
        </button>
        `
            : `
        <div class="oauth-guide-inline">
          <div style="font-size:12px;font-weight:500;margin-bottom:6px">
            Setup sekali saja untuk build lokal (klik berurutan — tiap tombol langsung buka halaman yang tepat):
          </div>
          ${renderGoogleGuidedSetup(detectedGoogleJson, data.settings.gdrive_client_id, true)}
        </div>
        `
      }
    </div>

    <div class="onb-footer-row">
      <span class="card-meta">Ingin coba dulu tanpa akun Google?</span>
      <button class="btn" type="button" data-action="onboarding-next-local">Lanjut Mode Lokal dulu</button>
    </div>
  `;

  const presets = [
    { id: "santai", name: "Santai", desc: "Cocok untuk mulai perlahan", scroll: 60, exp: 80 },
    { id: "seimbang", name: "Seimbang", desc: "Direkomendasikan harian", scroll: 40, exp: 100 },
    { id: "ketat", name: "Fokus ketat", desc: "Detoks sosmed & progres cepat", scroll: 20, exp: 150 },
  ];

  const step2Body = `
    <div class="onb-hero">
      <div class="onb-mascot">
        <img src="/mascot/sora/sora-berapi-api.svg" alt="Sora Berapi-api" />
      </div>
      <div>
        <h1 class="page-title" style="font-size:21px">Atur target harian bersama Sora</h1>
        <p class="page-subtitle" style="margin-top:4px;line-height:1.45">
          Pilih ritme harian Anda. Kedua angka ini selalu bisa diubah kapan saja dari Beranda atau tab Koneksi.
        </p>
      </div>
    </div>

    <div class="preset-grid">
      ${presets
        .map((p) => {
          const active = onboardingScroll === p.scroll && onboardingExp === p.exp;
          return `
          <button class="preset-card ${active ? "active" : ""}" type="button" data-action="onboarding-preset" data-scroll="${p.scroll}" data-exp="${p.exp}">
            <div class="preset-title">${p.name}</div>
            <div class="card-meta" style="margin:2px 0 8px">${p.desc}</div>
            <div class="mono" style="font-size:12px;color:var(--text-primary)">${p.scroll} scroll · ${p.exp} XP</div>
          </button>`;
        })
        .join("")}
    </div>

    <form id="onboarding-step2-form" style="margin-top:12px">
      <div class="field-row">
        <div class="field">
          <label for="onb-scroll-input">Batas scroll harian (Android + Windows)</label>
          <input class="input" id="onb-scroll-input" type="number" min="0" max="5000" value="${onboardingScroll}" required />
        </div>
        <div class="field">
          <label for="onb-exp-input">Target poin harian (Daily Quest EXP)</label>
          <input class="input" id="onb-exp-input" type="number" min="10" max="10000" step="10" value="${onboardingExp}" required />
        </div>
      </div>
      <div class="onb-footer-row" style="margin-top:8px">
        <button class="btn" type="button" data-action="onboarding-back">Kembali</button>
        <button class="btn btn-primary" type="submit">Mulai bersama Sora</button>
      </div>
    </form>
  `;

  return `
    <div class="onboarding-shell">
      <div class="onboarding-card">
        <div class="onb-topbar">
          <div class="brand">
            <img src="/mascot/sora/sora-app-icon.svg" alt="Stay Pro" />
            <div>
              <div class="brand-name">Stay Pro</div>
              <div class="brand-scope">Setup Awal Terarah</div>
            </div>
          </div>
          <div class="step-bar">
            <span class="step-pill ${onboardingStep === 1 ? "active" : "done"}">1. Login & Cloud</span>
            <span class="step-pill ${onboardingStep === 2 ? "active" : ""}">2. Target Harian</span>
            <button class="btn btn-ghost btn-icon" type="button" data-action="toggle-theme" aria-label="Ganti tema">${theme === "dark" ? icons.sun() : icons.moon()}</button>
          </div>
        </div>
        ${onboardingStep === 1 ? step1Body : step2Body}
      </div>
    </div>
    ${toastText ? `<div class="toast ${toastKind === "levelup" ? "levelup" : ""}" role="status">${esc(toastText)}</div>` : ""}
  `;
}

// ============================================================================
// 4. KONEKSI & PENGATURAN (Google Drive + Panel Transparansi Penyimpanan Data)
// ============================================================================
function renderSettingsTab(ctx: UiRenderContext): string {
  const { data, detectedGoogleJson } = ctx;
  const st = data.storage;

  const cloudFilesHtml =
    st.cloud_files.length === 0
      ? `<div class="card-meta" style="margin-top:6px">Belum ada berkas terdeteksi. Klik <strong>Sync sekarang</strong> untuk mengunggah snapshot pertama ke <code class="mono">appDataFolder</code>.</div>`
      : `
        <div class="cloud-file-list">
          ${st.cloud_files
            .slice(0, 4)
            .map(
              (f) => `
            <div class="cloud-file-row">
              <span class="mono" style="white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${esc(f.name)}</span>
              <span class="card-meta mono" style="flex-shrink:0">${formatKb(f.size_bytes)}</span>
            </div>`
            )
            .join("")}
        </div>`;

  const devicePills =
    st.synced_devices.length > 0
      ? `<div class="device-pill-row">${st.synced_devices.map((d) => `<span class="tag">${esc(d)}</span>`).join("")}</div>`
      : "";

  return `
    <div class="view-body settings-grid">
      <section class="card inner-scroll">
        <div class="card-head">
          <h2 class="card-title">Target harian dan perangkat</h2>
          <button class="btn btn-ghost btn-sm" type="button" data-action="open-onboarding">Panduan awal</button>
        </div>
        <form id="limits-form">
          <div class="field-row">
            <div class="field">
              <label for="limit-input">Batas scroll harian</label>
              <input class="input" id="limit-input" type="number" min="0" max="5000" value="${data.settings.daily_scroll_limit}" required />
            </div>
            <div class="field">
              <label for="exp-target-input">Target poin harian (EXP)</label>
              <input class="input" id="exp-target-input" type="number" min="10" max="10000" step="10" value="${data.settings.daily_exp_target}" required />
            </div>
          </div>
          <div class="field">
            <label for="devname-input">Nama perangkat Windows</label>
            <input class="input" id="devname-input" value="${esc(data.settings.device_name)}" required />
          </div>
          <div class="btn-row">
            <button class="btn btn-primary" type="submit">Simpan pengaturan</button>
            <button class="btn" type="button" data-action="sim-scroll" data-plat="yt_shorts" data-delta="5">Uji sensor (+5 Shorts)</button>
          </div>
        </form>

        <div class="inspector-block" style="margin-top:14px">
          <div class="inspector-label-row">
            <span>Pairing Browser Extension</span>
            <span class="tag ${data.settings.extension_connected ? "tag-positive" : ""} mono">
              ${data.settings.extension_connected ? "Aktif" : "Menunggu"} · :${data.settings.loopback_port}
            </span>
          </div>
          <p class="card-meta" style="margin:0 0 8px 0;line-height:1.45">Muat folder <code class="mono">Windows/extension/</code> lewat Load Unpacked di Chrome, Edge, atau Brave, lalu tempel token lokal berikut pada popup ekstensi.</p>
          <div class="token-box">
            <span style="flex:1">${esc(data.settings.local_token)}</span>
            <button class="btn btn-sm" type="button" data-action="copy-token" data-token="${esc(data.settings.local_token)}">${icons.copy()} Salin</button>
            <button class="btn btn-sm" type="button" data-action="open-extension-folder">${icons.externalLink()} Folder</button>
          </div>
        </div>

        <div class="inspector-block" style="margin-top:12px">
          <div class="inspector-label-row">
            <span>Situs distraksi kustom</span>
            <span class="card-meta tabular">${data.settings.custom_blocked_domains.length}/30 domain</span>
          </div>
          <p class="card-meta" style="margin:0 0 8px 0;line-height:1.4">
            Otomatis dikunci oleh Extension saat <strong>Mode Fokus</strong> aktif atau batas scroll harian tercapai.
          </p>
          <form class="inline-form" id="add-domain-form" style="margin-bottom:8px">
            <input class="input" id="custom-domain-input" placeholder="Contoh: x.com, reddit.com, twitch.tv" autocomplete="off" />
            <button class="btn btn-sm" type="submit">${icons.plus()} Tambah</button>
          </form>
          ${
            data.settings.custom_blocked_domains.length === 0
              ? `<div class="card-meta">Belum ada domain kustom. Pilih cepat di bawah atau ketik domain baru.</div>`
              : `<div class="domain-chip-row">
                  ${data.settings.custom_blocked_domains
                    .map(
                      (dom) => `
                    <span class="domain-chip mono">
                      <span>${esc(dom)}</span>
                      <button class="domain-chip-rm" type="button" data-action="remove-domain" data-domain="${esc(dom)}" aria-label="Hapus ${esc(dom)}">×</button>
                    </span>`
                    )
                    .join("")}
                </div>`
          }
          <div class="domain-preset-row">
            ${["x.com", "reddit.com", "facebook.com", "twitch.tv"]
              .filter((p) => !data.settings.custom_blocked_domains.includes(p))
              .map(
                (p) =>
                  `<button class="domain-preset-btn mono" type="button" data-action="add-preset-domain" data-domain="${p}">+ ${p}</button>`
              )
              .join("")}
          </div>
        </div>
      </section>

      <section class="card inner-scroll">
        <div class="card-head">
          <h2 class="card-title">Sinkronisasi Google Drive</h2>
          ${data.settings.gdrive_connected
            ? `<span class="tag tag-positive">Terhubung</span>`
            : `<span class="tag">Mode lokal</span>`}
        </div>

        ${
          data.settings.gdrive_connected
            ? `
          <div class="gdrive-account-box">
            <div class="gdrive-avatar">${icons.googleG()}</div>
            <div style="min-width:0;flex:1">
              <div style="font-size:13.5px;font-weight:500">${esc(data.settings.gdrive_name || "Akun Google")}</div>
              <div class="card-meta" style="white-space:nowrap;overflow:hidden;text-overflow:ellipsis">${esc(data.settings.gdrive_email)}</div>
            </div>
            <span class="tag tag-positive mono">drive.appdata</span>
          </div>
          <div class="btn-row" style="margin-top:10px">
            <button class="btn btn-primary btn-sm" type="button" data-action="sync-now">${icons.refresh()} Sync sekarang</button>
            <button class="btn btn-danger btn-sm" type="button" data-action="disconnect-google">Keluar akun</button>
          </div>

          <div class="storage-box" style="margin-top:10px">
            <div class="inspector-label-row" style="margin-bottom:4px">
              <span>Berkas di Google Drive (appDataFolder)</span>
              <span class="card-meta tabular">${st.cloud_files.length} berkas</span>
            </div>
            ${devicePills}
            ${cloudFilesHtml}
            <div class="card-meta" style="margin-top:6px">Sinkronisasi terakhir: ${data.settings.last_sync_at ? esc(data.settings.last_sync_at.slice(0, 19).replace("T", " ")) : "Belum pernah"}</div>
          </div>
          `
            : `
          <p class="card-meta" style="margin:0 0 10px 0;line-height:1.4">
            Simpan & sinkronkan scroll, quest, EXP, dan catatan antar perangkat di folder tersembunyi <code class="mono">appDataFolder</code> Google Drive pribadi Anda — gratis selamanya.
          </p>
          <button class="btn btn-google" type="button" data-action="sign-in-google">
            ${icons.googleG()}
            <span>Masuk dengan Google</span>
          </button>

          <details class="oauth-config-box" style="margin-top:10px" ${data.settings.gdrive_client_configured ? "" : "open"}>
            <summary>Panduan Google OAuth ${data.settings.gdrive_client_configured ? "(siap dipakai)" : "(4 klik cepat)"}</summary>
            <div class="oauth-config-body">
              ${renderGoogleGuidedSetup(detectedGoogleJson, data.settings.gdrive_client_id, false)}
            </div>
          </details>
          `
        }

        <div class="storage-box" style="margin-top:12px">
          <div class="inspector-label-row" style="margin-bottom:4px">
            <span style="display:inline-flex;align-items:center;gap:6px">${icons.database()} Penyimpanan lokal (SQLite)</span>
            <span class="card-meta mono">${st.local_db_size_kb} KB</span>
          </div>
          <div class="card-meta tabular" style="margin-bottom:8px">
            ${st.tasks_count} quest · ${st.notes_count} catatan · ${st.xp_entries_count} entri XP · tersimpan lokal & siap offline
          </div>
          <div class="btn-row">
            <input type="file" id="backup-json-file" accept=".json,application/json" style="display:none" />
            <button class="btn btn-sm" type="button" data-action="export-backup">${icons.download()} Cadangkan JSON</button>
            <button class="btn btn-sm" type="button" data-action="pick-backup-json">${icons.upload()} Pulihkan JSON</button>
          </div>
        </div>
      </section>
    </div>
  `;
}

// ============================================================================
// ROOT SHELL (Onboarding pada first-run, atau 4 Menus Fit 100vh)
// ============================================================================
export function renderApp(ctx: UiRenderContext): string {
  const { data, tab, theme, toastText, toastKind } = ctx;
  if (!data.settings.onboarding_completed) {
    return renderOnboardingView(ctx);
  }
  const { rpg } = data;
  const pendingToday = data.tasks.filter((t) => !t.is_completed).length;
  const lvlRatio = Math.min(1, rpg.level_exp_current / Math.max(1, rpg.level_exp_needed));

  const navItems: Array<{ id: TabId; label: string; ic: string; count?: number }> = [
    { id: "dashboard", label: "Beranda", ic: icons.home(), count: pendingToday > 0 ? pendingToday : undefined },
    { id: "calendar", label: "Kalender & Analitik", ic: icons.calendar(), count: data.upcoming.length > 0 ? data.upcoming.length : undefined },
    { id: "activities", label: "Aktivitas", ic: icons.compass() },
    { id: "settings", label: "Koneksi", ic: icons.sliders() },
  ];

  const headers: Record<TabId, { title: string; sub: string }> = {
    dashboard: {
      title: "Beranda produktivitas",
      sub: `${formatFullDateId(data.today_date)} · Batas ${data.settings.daily_scroll_limit} scroll · Target ${rpg.daily_exp_target} XP`,
    },
    calendar: {
      title: "Kalender dan analitik",
      sub: "Riwayat api dan beku bulanan, grafik scroll & EXP 7 hari, serta catatan dan jadwal mendatang",
    },
    activities: {
      title: "Aktivitas pengganti",
      sub: "Side-quest sehat berhadiah poin EXP yang muncul otomatis saat batas scroll tercapai",
    },
    settings: {
      title: "Koneksi dan pengaturan",
      sub: "Target poin harian, batas scroll, pairing ekstensi browser, serta sinkronisasi Google Drive",
    },
  };

  let body = "";
  if (tab === "dashboard") body = renderDashboardTab(ctx);
  else if (tab === "calendar") body = renderCalendarAnalyticsTab(ctx);
  else if (tab === "activities") body = renderActivitiesTab(ctx);
  else body = renderSettingsTab(ctx);

  return `
    <div class="shell">
      <aside class="sidebar">
        <div class="brand">
          <img src="/mascot/sora/sora-app-icon.svg" alt="Stay Pro" />
          <div>
            <div class="brand-name">Stay Pro</div>
            <div class="brand-scope">Desktop · ${esc(data.settings.mascot_name)}</div>
          </div>
        </div>

        <div class="char-plate" title="Total ${rpg.total_exp} XP · ${rpg.level_exp_current}/${rpg.level_exp_needed} XP menuju Lv. ${rpg.level + 1}">
          <div class="char-plate-head">
            <span class="char-lv">Lv. ${rpg.level} · ${esc(rpg.title)}</span>
            <span class="rank-chip rank-${esc(rpg.rank_badge.toLowerCase())}">${esc(rpg.rank_badge)}</span>
          </div>
          <div class="char-xp-track">
            <div class="char-xp-fill" style="transform:scaleX(${lvlRatio.toFixed(3)})"></div>
          </div>
          <div class="char-plate-foot tabular">
            <span>${rpg.level_exp_current}/${rpg.level_exp_needed} XP</span>
            <span>Total ${rpg.total_exp}</span>
          </div>
        </div>

        <div class="nav-group-label">Ruang kerja</div>
        <nav class="nav" aria-label="Navigasi utama">
          ${navItems
            .map(
              (n) => `
            <button class="nav-btn ${tab === n.id ? "active" : ""}" data-tab="${n.id}">
              ${n.ic}
              <span>${n.label}</span>
              ${n.count !== undefined ? `<span class="nav-count">${n.count}</span>` : ""}
            </button>`
            )
            .join("")}
        </nav>

        <div class="sidebar-footer">
          <div class="status-panel">
            <div class="status-line">
              <span><span class="status-dot ${data.settings.gdrive_connected ? "ok" : "local"}"></span>${data.settings.gdrive_connected ? "Google Drive" : "Mode lokal"}</span>
              <button class="btn btn-sm" data-action="sync-now">Sync</button>
            </div>
            <div class="status-line">
              <span><span class="status-dot ${data.settings.extension_connected ? "ok" : "local"}"></span>${data.settings.extension_connected ? "Ekstensi aktif" : "Ekstensi siaga"}</span>
              <span class="mono" style="color:${data.settings.extension_connected ? "var(--positive)" : "var(--text-muted)"}">:${data.settings.loopback_port}</span>
            </div>
          </div>
          <button class="theme-toggle" data-action="toggle-theme">
            <span>${theme === "dark" ? "Tema terang" : "Tema gelap"}</span>
            ${theme === "dark" ? icons.sun() : icons.moon()}
          </button>
        </div>
      </aside>

      <main class="main-viewport">
        <header class="page-header">
          <div>
            <h1 class="page-title">${headers[tab].title}</h1>
            <p class="page-subtitle">${headers[tab].sub}</p>
          </div>
          <button class="btn" data-action="refresh">${icons.refresh()} Muat ulang</button>
        </header>
        ${body}
      </main>
    </div>
    ${toastText ? `<div class="toast ${toastKind === "levelup" ? "levelup" : ""}" role="status">${esc(toastText)}</div>` : ""}
  `;
}
