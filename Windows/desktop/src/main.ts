// [Diubah oleh Gemini - 2026-12-07] Controller Stay Pro Desktop v1.6 (Situs Distraksi Kustom, Live Extension Heartbeat, Guided Onboarding, & MMORPG Quest)
import "./styles.css";
import { api } from "./api";
import { renderApp, type TabId } from "./ui";
import type {
  ActivitySuggestion,
  CalendarMonthPayload,
  DashboardPayload,
  DayDetailPayload,
  DetectedGoogleJson,
  TaskDifficulty,
  XpActionResult,
} from "./types";

const root = document.getElementById("app")!;

let currentTab: TabId = "dashboard";
let theme: "dark" | "light" = (localStorage.getItem("staypro_theme") as "dark" | "light") || "dark";
let state: DashboardPayload | null = null;
let suggestionIndex = 0;
let activityFilter = "semua";
let editingExpTarget = false;
let onboardingStep: 1 | 2 = 1;
let onboardingScroll = 40;
let onboardingExp = 100;
let detectedGoogleJson: DetectedGoogleJson | null = null;
let hasAutoScannedDownloads = false;
let toastMsg: string | null = null;
let toastKind: "normal" | "levelup" = "normal";
let toastTimer: number | null = null;
let justCompletedTimer: number | null = null;

// Calendar state
const nowDate = new Date();
let calYear = nowDate.getFullYear();
let calMonth = nowDate.getMonth() + 1; // 1..12
let selectedDate = `${calYear}-${String(calMonth).padStart(2, "0")}-${String(nowDate.getDate()).padStart(2, "0")}`;
let calendarMonth: CalendarMonthPayload | null = null;
let dayDetail: DayDetailPayload | null = null;

function applyTheme() {
  document.documentElement.setAttribute("data-theme", theme);
  localStorage.setItem("staypro_theme", theme);
}

function showToast(msg: string, kind: "normal" | "levelup" = "normal") {
  toastMsg = msg;
  toastKind = kind;
  draw();
  if (toastTimer !== null) window.clearTimeout(toastTimer);
  toastTimer = window.setTimeout(() => {
    toastMsg = null;
    toastKind = "normal";
    draw();
  }, kind === "levelup" ? 4200 : 3000);
}

function showXpToast(res: XpActionResult, verb: string) {
  if (res.leveled_up) {
    showToast(
      `Naik Level · Sora kini Lv. ${res.new_level} ${res.new_title} (+${res.exp_delta} XP)`,
      "levelup"
    );
  } else if (res.exp_delta > 0) {
    showToast(`${verb} · +${res.exp_delta} XP`);
  } else if (res.exp_delta < 0) {
    showToast(`Status quest dibatalkan (${res.exp_delta} XP)`);
  }
}

function pickedSuggestion(): ActivitySuggestion | null {
  if (!state || state.suggestions.length === 0) return null;
  return state.suggestions[suggestionIndex % state.suggestions.length] ?? null;
}

function draw() {
  if (!state) return;
  root.innerHTML = renderApp({
    data: state,
    tab: currentTab,
    theme,
    activeSuggestion: pickedSuggestion(),
    calendarMonth,
    selectedDate,
    dayDetail,
    activityFilter,
    editingExpTarget,
    onboardingStep,
    onboardingScroll,
    onboardingExp,
    detectedGoogleJson,
    toastText: toastMsg,
    toastKind,
  });
  bindEvents();
}

async function scanDownloadsJson(silent = true) {
  try {
    const found = await api.detectDownloadsGoogleJson();
    detectedGoogleJson = found;
    if (found) {
      if (!silent) {
        showToast(`Ditemukan di Downloads: ${found.filename}`);
      } else {
        draw();
      }
    } else if (!silent) {
      showToast("Belum ada berkas client_secret*.json di folder Downloads");
    }
  } catch (err) {
    if (!silent) showToast(`Gagal memindai Downloads: ${String(err)}`);
  }
}

async function loadCalendarData() {
  const [m, d] = await Promise.all([
    api.getCalendarMonth(calYear, calMonth),
    api.getDayDetail(selectedDate),
  ]);
  calendarMonth = m;
  dayDetail = d;
}

async function refresh(justCompleted = false) {
  try {
    state = await api.getDashboard(justCompleted);
    if (!selectedDate) selectedDate = state.today_date;
    if (currentTab === "calendar" && state.settings.onboarding_completed) {
      await loadCalendarData();
    }
    draw();

    const needsOauthScan =
      !state.settings.gdrive_connected &&
      !state.settings.gdrive_client_configured &&
      (!state.settings.onboarding_completed || currentTab === "settings");
    if (needsOauthScan && !hasAutoScannedDownloads) {
      hasAutoScannedDownloads = true;
      void scanDownloadsJson(true);
    }

    if (justCompleted) {
      if (justCompletedTimer !== null) window.clearTimeout(justCompletedTimer);
      justCompletedTimer = window.setTimeout(() => {
        void refresh(false);
      }, 3000);
    }
  } catch (err) {
    showToast(`Gagal memuat data: ${String(err)}`);
  }
}

async function openCalendarDate(isoDate: string) {
  const [y, m] = isoDate.split("-").map(Number);
  if (y && m) {
    calYear = y;
    calMonth = m;
  }
  selectedDate = isoDate;
  currentTab = "calendar";
  await loadCalendarData();
  draw();
}

function wirePrioToggle(labelId: string, checkboxId: string) {
  const lbl = root.querySelector<HTMLLabelElement>(`#${labelId}`);
  const cb = root.querySelector<HTMLInputElement>(`#${checkboxId}`);
  if (!lbl || !cb) return;
  const sync = () => lbl.classList.toggle("active", cb.checked);
  cb.onchange = sync;
  sync();
}

function bindEvents() {
  wirePrioToggle("home-prio-label", "task-priority-input");
  wirePrioToggle("cal-prio-label", "cal-task-prio");

  root.querySelectorAll<HTMLButtonElement>("[data-tab]").forEach((btn) => {
    btn.onclick = async () => {
      currentTab = btn.dataset.tab as TabId;
      editingExpTarget = false;
      if (currentTab === "calendar") {
        await loadCalendarData();
      }
      draw();
      if (
        currentTab === "settings" &&
        state &&
        !state.settings.gdrive_connected &&
        !state.settings.gdrive_client_configured &&
        !detectedGoogleJson
      ) {
        void scanDownloadsJson(true);
      }
    };
  });

  root.querySelectorAll<HTMLButtonElement>("[data-action]").forEach((btn) => {
    btn.onclick = async () => {
      const action = btn.dataset.action;
      try {
        if (action === "refresh") {
          await refresh(false);
        } else if (action === "toggle-theme") {
          theme = theme === "dark" ? "light" : "dark";
          applyTheme();
          draw();
        } else if (action === "edit-exp-target") {
          editingExpTarget = true;
          draw();
          const inp = root.querySelector<HTMLInputElement>("#daily-exp-target-input");
          inp?.focus();
          inp?.select();
        } else if (action === "cancel-exp-target") {
          editingExpTarget = false;
          draw();
        } else if (action === "toggle-task" && btn.dataset.id) {
          const res = await api.toggleTask(btn.dataset.id);
          await refresh(res.is_completed && currentTab === "dashboard");
          showXpToast(res, "Quest selesai");
        } else if (action === "delete-task" && btn.dataset.id) {
          await api.deleteTask(btn.dataset.id);
          await refresh(false);
          showToast("Quest dihapus");
        } else if (action === "start-focus") {
          const mins = Number(btn.dataset.mins || 25);
          await api.startFocus(mins);
          await refresh(false);
          showToast(`Mode fokus ${mins} menit aktif`);
        } else if (action === "finish-focus") {
          const completed = btn.dataset.completed === "true";
          const res = await api.finishFocus(completed);
          await refresh(completed);
          if (completed) {
            showXpToast(res, "Sesi fokus selesai");
          } else {
            showToast("Sesi fokus dibatalkan");
          }
        } else if (action === "next-suggestion") {
          suggestionIndex += 1;
          draw();
        } else if (action === "choose-suggestion" && btn.dataset.id) {
          const res = await api.chooseSuggestion(btn.dataset.id);
          await refresh(false);
          showXpToast(res, "Aktivitas diklaim");
        } else if (action === "filter-activity" && btn.dataset.cat) {
          activityFilter = btn.dataset.cat;
          draw();
        } else if (action === "select-date" && btn.dataset.date) {
          selectedDate = btn.dataset.date;
          dayDetail = await api.getDayDetail(selectedDate);
          draw();
        } else if (action === "jump-date" && btn.dataset.date) {
          await openCalendarDate(btn.dataset.date);
        } else if (action === "cal-prev") {
          if (calMonth === 1) {
            calYear -= 1;
            calMonth = 12;
          } else {
            calMonth -= 1;
          }
          await loadCalendarData();
          draw();
        } else if (action === "cal-next") {
          if (calMonth === 12) {
            calYear += 1;
            calMonth = 1;
          } else {
            calMonth += 1;
          }
          await loadCalendarData();
          draw();
        } else if (action === "cal-today" && state) {
          await openCalendarDate(state.today_date);
        } else if (action === "sim-scroll") {
          state = await api.simulateScroll(
            btn.dataset.plat || "yt_shorts",
            Number(btn.dataset.delta || 5)
          );
          draw();
          showToast("Simulasi +5 scroll Shorts tercatat");
        } else if (action === "copy-token" && btn.dataset.token) {
          await navigator.clipboard.writeText(btn.dataset.token);
          showToast("Token lokal disalin");
        } else if (action === "open-extension-folder") {
          const folder = await api.openExtensionFolder();
          showToast(`Folder ekstensi dibuka: ${folder}`);
        } else if (action === "add-preset-domain" && btn.dataset.domain && state) {
          const next = [...state.settings.custom_blocked_domains, btn.dataset.domain];
          state = await api.updateCustomBlockedDomains(next);
          draw();
          showToast(`Domain ${btn.dataset.domain} ditambahkan ke daftar blokir`);
        } else if (action === "remove-domain" && btn.dataset.domain && state) {
          const dom = btn.dataset.domain;
          const next = state.settings.custom_blocked_domains.filter((d) => d !== dom);
          state = await api.updateCustomBlockedDomains(next);
          draw();
          showToast(`Domain ${dom} dihapus dari daftar blokir`);
        } else if (action === "sync-now") {
          const report = await api.triggerSync();
          await refresh(false);
          showToast(report.message);
        } else if (action === "sign-in-google") {
          const wasOnboarding = Boolean(state && !state.settings.onboarding_completed);
          showToast("Membuka browser untuk login Google...");
          const res = await api.signInGoogle();
          if (wasOnboarding) {
            onboardingStep = 2;
            if (state) {
              onboardingScroll = state.settings.daily_scroll_limit;
              onboardingExp = state.settings.daily_exp_target;
            }
          }
          await refresh(false);
          showToast(res.message);
        } else if (action === "disconnect-google") {
          await api.disconnectGoogle();
          await refresh(false);
          showToast("Akun Google Drive diputuskan");
        } else if (action === "pick-google-json") {
          const fileInput = root.querySelector<HTMLInputElement>("#google-json-file");
          fileInput?.click();
        } else if (action === "open-console-step" && btn.dataset.step) {
          await api.openGoogleConsoleStep(btn.dataset.step);
          showToast("Membuka halaman Google Cloud Console di browser...");
        } else if (action === "scan-downloads-json") {
          await scanDownloadsJson(false);
        } else if (action === "apply-detected-json" && btn.dataset.path) {
          await api.applyDetectedGoogleJson(btn.dataset.path);
          detectedGoogleJson = null;
          await refresh(false);
          showToast("OAuth Client ID terpasang. Klik Masuk dengan Google.");
        } else if (action === "onboarding-next-local") {
          onboardingStep = 2;
          if (state) {
            onboardingScroll = state.settings.daily_scroll_limit;
            onboardingExp = state.settings.daily_exp_target;
          }
          draw();
        } else if (action === "onboarding-back") {
          onboardingStep = 1;
          draw();
        } else if (action === "onboarding-preset") {
          onboardingScroll = Number(btn.dataset.scroll ?? 40);
          onboardingExp = Number(btn.dataset.exp ?? 100);
          draw();
        } else if (action === "open-onboarding") {
          state = await api.resetOnboarding();
          onboardingStep = 1;
          onboardingScroll = state.settings.daily_scroll_limit;
          onboardingExp = state.settings.daily_exp_target;
          hasAutoScannedDownloads = false;
          draw();
          if (!state.settings.gdrive_connected && !state.settings.gdrive_client_configured) {
            hasAutoScannedDownloads = true;
            void scanDownloadsJson(true);
          }
        } else if (action === "export-backup" && state) {
          const jsonStr = await api.exportLocalBackup();
          const blob = new Blob([jsonStr], { type: "application/json;charset=utf-8" });
          const url = URL.createObjectURL(blob);
          const a = document.createElement("a");
          a.href = url;
          a.download = `stay-pro-backup-${state.today_date}.json`;
          document.body.appendChild(a);
          a.click();
          a.remove();
          URL.revokeObjectURL(url);
          showToast(`Cadangan JSON berhasil diunduh (${state.today_date})`);
        } else if (action === "pick-backup-json") {
          const fileInput = root.querySelector<HTMLInputElement>("#backup-json-file");
          fileInput?.click();
        }
      } catch (err) {
        showToast(`Gagal: ${String(err)}`);
      }
    };
  });

  const onboardingForm = root.querySelector<HTMLFormElement>("#onboarding-step2-form");
  if (onboardingForm) {
    onboardingForm.onsubmit = async (e) => {
      e.preventDefault();
      const scrollEl = root.querySelector<HTMLInputElement>("#onb-scroll-input");
      const expEl = root.querySelector<HTMLInputElement>("#onb-exp-input");
      const scrollVal = Math.max(0, Number(scrollEl?.value ?? onboardingScroll));
      const expVal = Math.max(10, Math.min(10000, Number(expEl?.value ?? onboardingExp) || 100));
      state = await api.completeOnboarding(scrollVal, expVal);
      currentTab = "dashboard";
      draw();
      showToast(`Selamat datang! Target ${scrollVal} scroll & ${expVal} XP aktif.`);
    };
  }

  const expTargetForm = root.querySelector<HTMLFormElement>("#daily-exp-target-form");
  if (expTargetForm) {
    expTargetForm.onsubmit = async (e) => {
      e.preventDefault();
      const inp = root.querySelector<HTMLInputElement>("#daily-exp-target-input");
      if (!inp) return;
      const val = Math.max(10, Math.min(10000, Number(inp.value) || 100));
      state = await api.updateDailyExpTarget(val);
      editingExpTarget = false;
      draw();
      showToast(`Target poin harian diatur ke ${val} XP`);
    };
  }

  const taskForm = root.querySelector<HTMLFormElement>("#add-task-form");
  if (taskForm) {
    taskForm.onsubmit = async (e) => {
      e.preventDefault();
      const input = root.querySelector<HTMLInputElement>("#task-title-input");
      const diff = root.querySelector<HTMLSelectElement>("#task-diff-input");
      const prio = root.querySelector<HTMLInputElement>("#task-priority-input");
      if (!input || !input.value.trim()) return;
      const created = await api.addTask(
        input.value.trim(),
        Boolean(prio?.checked),
        undefined,
        (diff?.value as TaskDifficulty) || "sedang"
      );
      await refresh(false);
      showToast(`Quest ditambahkan (+${created.exp_reward} XP saat selesai)`);
    };
  }

  const calTaskForm = root.querySelector<HTMLFormElement>("#cal-add-task-form");
  if (calTaskForm) {
    calTaskForm.onsubmit = async (e) => {
      e.preventDefault();
      const input = root.querySelector<HTMLInputElement>("#cal-task-title");
      const diff = root.querySelector<HTMLSelectElement>("#cal-task-diff");
      const prio = root.querySelector<HTMLInputElement>("#cal-task-prio");
      if (!input || !input.value.trim()) return;
      const created = await api.addTask(
        input.value.trim(),
        Boolean(prio?.checked),
        selectedDate,
        (diff?.value as TaskDifficulty) || "sedang"
      );
      await refresh(false);
      showToast(`Quest (+${created.exp_reward} XP) dijadwalkan untuk ${selectedDate}`);
    };
  }

  const noteForm = root.querySelector<HTMLFormElement>("#day-note-form");
  if (noteForm) {
    noteForm.onsubmit = async (e) => {
      e.preventDefault();
      const area = root.querySelector<HTMLTextAreaElement>("#day-note-input");
      if (!area) return;
      await api.saveDayNote(selectedDate, area.value);
      await refresh(false);
      showToast(`Catatan ${selectedDate} disimpan`);
    };
  }

  const sugForm = root.querySelector<HTMLFormElement>("#add-suggestion-form");
  if (sugForm) {
    sugForm.onsubmit = async (e) => {
      e.preventDefault();
      const input = root.querySelector<HTMLInputElement>("#sug-title-input");
      const cat = root.querySelector<HTMLSelectElement>("#sug-cat-input");
      const exp = root.querySelector<HTMLSelectElement>("#sug-exp-input");
      if (!input || !input.value.trim()) return;
      const created = await api.addSuggestion(
        input.value.trim(),
        cat?.value || "hobi",
        Number(exp?.value || 15)
      );
      await refresh(false);
      showToast(`Aktivitas disimpan (+${created.exp_reward} XP)`);
    };
  }

  const limitsForm = root.querySelector<HTMLFormElement>("#limits-form");
  if (limitsForm) {
    limitsForm.onsubmit = async (e) => {
      e.preventDefault();
      const lim = root.querySelector<HTMLInputElement>("#limit-input");
      const exp = root.querySelector<HTMLInputElement>("#exp-target-input");
      const dev = root.querySelector<HTMLInputElement>("#devname-input");
      if (!lim || !exp || !dev) return;
      state = await api.updateLimits(
        Math.max(0, Number(lim.value)),
        Math.max(10, Number(exp.value) || 100),
        dev.value
      );
      draw();
      showToast("Target harian & pengaturan disimpan");
    };
  }

  const domainForm = root.querySelector<HTMLFormElement>("#add-domain-form");
  if (domainForm) {
    domainForm.onsubmit = async (e) => {
      e.preventDefault();
      const inp = root.querySelector<HTMLInputElement>("#custom-domain-input");
      if (!inp || !state) return;
      const rawItems = inp.value
        .split(/[,\s]+/)
        .map((x) => x.trim())
        .filter(Boolean);
      if (rawItems.length === 0) return;
      const beforeLen = state.settings.custom_blocked_domains.length;
      state = await api.updateCustomBlockedDomains([
        ...state.settings.custom_blocked_domains,
        ...rawItems,
      ]);
      draw();
      if (state.settings.custom_blocked_domains.length > beforeLen) {
        showToast("Situs distraksi kustom diperbarui");
      } else {
        showToast("Format domain tidak valid atau sudah ada (contoh: x.com)");
      }
    };
  }

  const googleFileInput = root.querySelector<HTMLInputElement>("#google-json-file");
  if (googleFileInput) {
    googleFileInput.onchange = async () => {
      const file = googleFileInput.files?.[0];
      if (!file) return;
      try {
        const text = await file.text();
        await api.importGoogleOauthJson(text);
        detectedGoogleJson = null;
        await refresh(false);
        showToast("Google OAuth JSON berhasil diimpor. Klik Masuk dengan Google.");
      } catch (err) {
        showToast(String(err));
      }
    };
  }

  const backupFileInput = root.querySelector<HTMLInputElement>("#backup-json-file");
  if (backupFileInput) {
    backupFileInput.onchange = async () => {
      const file = backupFileInput.files?.[0];
      if (!file) return;
      try {
        const text = await file.text();
        const msg = await api.importLocalBackup(text);
        await refresh(false);
        showToast(msg);
      } catch (err) {
        showToast(`Gagal memulihkan cadangan: ${String(err)}`);
      }
    };
  }

  const googleOauthForm = root.querySelector<HTMLFormElement>("#google-oauth-form");
  if (googleOauthForm) {
    googleOauthForm.onsubmit = async (e) => {
      e.preventDefault();
      const cid = root.querySelector<HTMLInputElement>("#g-client-id")?.value || "";
      const csec = root.querySelector<HTMLInputElement>("#g-client-secret")?.value || "";
      try {
        await api.saveGoogleOauthConfig(cid, csec);
        detectedGoogleJson = null;
        await refresh(false);
        showToast("Konfigurasi Google OAuth disimpan");
      } catch (err) {
        showToast(String(err));
      }
    };
  }
}

window.setInterval(() => {
  if (!state?.active_focus) return;
  state.active_focus.remaining_sec -= 1;
  if (state.active_focus.remaining_sec <= 0) {
    void refresh(true);
    return;
  }
  const el = document.getElementById("focus-countdown");
  if (el) {
    const s = Math.max(0, state.active_focus.remaining_sec);
    el.textContent = `${String(Math.floor(s / 60)).padStart(2, "0")}:${String(s % 60).padStart(2, "0")}`;
  }
}, 1000);

applyTheme();
void api.subscribeStateChanged(() => {
  void refresh(false);
});
void refresh(false);
