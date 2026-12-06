// [Diubah oleh Gemini - 2026-12-07] Logika popup Extension Stay Pro MV3 v0.2 (kontrol Focus Mode 2-arah, toggle HUD, klaim XP, domain kustom, & pairing)
const connBadge = document.getElementById("conn-badge");
const connDot = document.getElementById("conn-dot");
const rpgPill = document.getElementById("rpg-pill");
const alertTag = document.getElementById("alert-tag");
const scrollCount = document.getElementById("scroll-count");
const scrollSplit = document.getElementById("scroll-split");
const quotaFill = document.getElementById("quota-fill");
const platTt = document.getElementById("plat-tt");
const platYt = document.getElementById("plat-yt");
const platIg = document.getElementById("plat-ig");
const focusTimerBadge = document.getElementById("focus-timer-badge");
const focusIdleControls = document.getElementById("focus-idle-controls");
const focusActiveControls = document.getElementById("focus-active-controls");
const btnFocus15 = document.getElementById("btn-focus-15");
const btnFocus25 = document.getElementById("btn-focus-25");
const btnFocusFinish = document.getElementById("btn-focus-finish");
const btnFocusCancel = document.getElementById("btn-focus-cancel");
const hudToggle = document.getElementById("hud-toggle");
const queueInfo = document.getElementById("queue-info");
const btnSync = document.getElementById("btn-sync");
const sugCard = document.getElementById("sug-card");
const sugXp = document.getElementById("sug-xp");
const sugTitle = document.getElementById("sug-title");
const btnClaimSug = document.getElementById("btn-claim-sug");
const domainsStrip = document.getElementById("domains-strip");
const domainsChips = document.getElementById("domains-chips");
const pairDetails = document.getElementById("pair-details");
const tokenInput = document.getElementById("token-input");
const pairForm = document.getElementById("pair-form");
const msgEl = document.getElementById("msg");
const soraImg = document.getElementById("sora-img");

const MASCOT_FILES = {
  mascot_normal: "sora-normal.svg",
  mascot_berapi: "sora-berapi-api.svg",
  mascot_api_sedang: "sora-api-sedang.svg",
  mascot_selesai: "sora-selesai.svg",
  mascot_focus: "sora-focus.svg",
  mascot_frozen_1: "sora-frozen-1.svg",
  mascot_frozen_2: "sora-frozen-2.svg",
  mascot_frozen_3: "sora-frozen-3.svg",
  mascot_abu_gosong: "sora-abu-gosong.svg",
  mascot_bosan: "sora-bosan.svg",
};

let currentSuggestionId = null;
let liveFocusSec = 0;
let liveFocusActive = false;

function formatTimer(sec) {
  const safe = Math.max(0, Math.floor(Number(sec || 0)));
  const m = Math.floor(safe / 60);
  const s = safe % 60;
  return `${String(m).padStart(2, "0")}:${String(s).padStart(2, "0")}`;
}

function sendMsg(payload) {
  return new Promise((resolve) => {
    chrome.runtime.sendMessage(payload, (resp) => {
      if (chrome.runtime.lastError) {
        resolve({ ok: false, error: chrome.runtime.lastError.message });
        return;
      }
      resolve(resp || {});
    });
  });
}

function paint(resp) {
  if (resp?.connected) {
    connBadge.textContent = "Terhubung ke Desktop (:47821)";
    connBadge.className = "badge ok";
    connDot.className = "conn-dot ok";
    pairDetails.open = false;
  } else if (resp?.needs_pairing) {
    connBadge.textContent = "Belum dipasangkan (masukkan token)";
    connBadge.className = "badge";
    connDot.className = "conn-dot";
    pairDetails.open = true;
  } else {
    connBadge.textContent = "Desktop offline (antrean lokal aktif)";
    connBadge.className = "badge";
    connDot.className = "conn-dot err";
  }

  if (typeof resp?.hudEnabled === "boolean") {
    hudToggle.checked = resp.hudEnabled;
  }
  const qCount = Number(resp?.offlineQueueCount || 0);
  queueInfo.textContent =
    qCount > 0 ? `Antrean offline: ${qCount} bucket` : "Sinkronisasi real-time bersih";

  const st = resp?.state;
  if (!st) return;

  const total = Number(st.today_total_scroll || 0);
  const limit = Math.max(1, Number(st.daily_limit || 40));
  const pct = Math.min(100, Math.round((total / limit) * 100));

  scrollCount.textContent = `${total} / ${limit}`;
  scrollSplit.textContent = `Windows ${st.windows_scroll || 0} · Android ${st.android_scroll || 0}`;
  platTt.textContent = String(st.tiktok_scroll || 0);
  platYt.textContent = String(st.yt_shorts_scroll || 0);
  platIg.textContent = String(st.ig_reels_scroll || 0);

  quotaFill.style.width = `${pct}%`;
  if (st.focus_mode_active) {
    alertTag.textContent = "Mode Fokus";
    alertTag.className = "status-tag focus";
    quotaFill.className = "quota-fill blocked";
  } else if (st.alert_level === "blocked" || pct >= 100) {
    alertTag.textContent = "Terkunci";
    alertTag.className = "status-tag blocked";
    quotaFill.className = "quota-fill blocked";
  } else if (st.alert_level === "warn_80" || pct >= 80) {
    alertTag.textContent = "80%+";
    alertTag.className = "status-tag warn";
    quotaFill.className = "quota-fill warn";
  } else {
    alertTag.textContent = "Aman";
    alertTag.className = "status-tag";
    quotaFill.className = "quota-fill";
  }

  const lv = Number(st.rpg_level || 1);
  const xpNow = Number(st.daily_exp_earned || 0);
  const xpTarget = Number(st.daily_exp_target || 100);
  rpgPill.textContent = `Lv. ${lv} · ${xpNow}/${xpTarget} XP`;

  const file = MASCOT_FILES[st.mascot_state] || "sora-normal.svg";
  soraImg.src = `../mascot/sora/${file}`;

  liveFocusActive = Boolean(st.focus_mode_active);
  liveFocusSec = Number(st.focus_remaining_sec || 0);
  if (liveFocusActive) {
    focusIdleControls.classList.add("hidden");
    focusActiveControls.classList.remove("hidden");
    focusTimerBadge.textContent = formatTimer(liveFocusSec);
    focusTimerBadge.className = "mono-dim active";
  } else {
    focusIdleControls.classList.remove("hidden");
    focusActiveControls.classList.add("hidden");
    focusTimerBadge.textContent = "Siaga";
    focusTimerBadge.className = "mono-dim";
  }

  const sug = st.suggested_activity;
  if (sug && sug.id) {
    currentSuggestionId = sug.id;
    sugCard.classList.remove("hidden");
    sugTitle.textContent = sug.title;
    sugXp.textContent = `+${sug.exp_reward || 15} XP`;
    btnClaimSug.textContent = `Klaim aktivitas (+${sug.exp_reward || 15} XP)`;
    btnClaimSug.disabled = !resp?.connected;
  } else {
    currentSuggestionId = null;
    sugCard.classList.add("hidden");
  }

  const domains = Array.isArray(st.custom_blocked_domains) ? st.custom_blocked_domains : [];
  if (domains.length > 0) {
    domainsStrip.classList.remove("hidden");
    domainsChips.innerHTML = "";
    for (const d of domains.slice(0, 8)) {
      const span = document.createElement("span");
      span.className = "dom-chip";
      span.textContent = d;
      domainsChips.appendChild(span);
    }
    if (domains.length > 8) {
      const more = document.createElement("span");
      more.className = "dom-chip";
      more.textContent = `+${domains.length - 8}`;
      domainsChips.appendChild(more);
    }
  } else {
    domainsStrip.classList.add("hidden");
  }
}

async function init() {
  const saved = await chrome.storage.local.get(["localToken", "hudEnabled"]);
  if (saved.localToken) tokenInput.value = saved.localToken;
  hudToggle.checked = saved.hudEnabled !== false;
  const resp = await sendMsg({ type: "GET_STATE" });
  paint(resp);
}

pairForm.addEventListener("submit", async (e) => {
  e.preventDefault();
  msgEl.textContent = "Menghubungkan ke Stay Pro Desktop...";
  const resp = await sendMsg({
    type: "SAVE_PAIRING",
    localToken: tokenInput.value.trim(),
    port: 47821,
  });
  paint(resp);
  msgEl.textContent = resp?.connected
    ? "Pairing berhasil! Sensor & kontrol 2-arah aktif."
    : "Token disimpan. Pastikan Stay Pro Desktop sedang berjalan.";
});

btnFocus15.addEventListener("click", async () => {
  msgEl.textContent = "Mengaktifkan Mode Fokus 15 menit...";
  const resp = await sendMsg({ type: "START_FOCUS", minutes: 15 });
  paint(resp);
  msgEl.textContent = resp?.ok ? "Mode Fokus 15 menit aktif di semua tab." : resp?.error || "Gagal memulai fokus.";
});

btnFocus25.addEventListener("click", async () => {
  msgEl.textContent = "Mengaktifkan Mode Fokus 25 menit...";
  const resp = await sendMsg({ type: "START_FOCUS", minutes: 25 });
  paint(resp);
  msgEl.textContent = resp?.ok ? "Mode Fokus 25 menit aktif di semua tab." : resp?.error || "Gagal memulai fokus.";
});

btnFocusFinish.addEventListener("click", async () => {
  msgEl.textContent = "Menyelesaikan sesi fokus...";
  const resp = await sendMsg({ type: "FINISH_FOCUS", completed: true });
  paint(resp);
  msgEl.textContent = resp?.ok ? "Sesi fokus selesai! Bonus XP tercatat di Desktop." : resp?.error || "Gagal menyelesaikan fokus.";
});

btnFocusCancel.addEventListener("click", async () => {
  msgEl.textContent = "Membatalkan sesi fokus...";
  const resp = await sendMsg({ type: "FINISH_FOCUS", completed: false });
  paint(resp);
  msgEl.textContent = resp?.ok ? "Mode Fokus dibatalkan." : resp?.error || "Gagal membatalkan fokus.";
});

hudToggle.addEventListener("change", async () => {
  const resp = await sendMsg({ type: "SET_HUD_ENABLED", enabled: hudToggle.checked });
  msgEl.textContent = resp?.hudEnabled
    ? "Floating Counter HUD diaktifkan."
    : "Floating Counter HUD disembunyikan (penghitung tetap aktif).";
});

btnSync.addEventListener("click", async () => {
  msgEl.textContent = "Menyinkronkan ke Desktop...";
  const resp = await sendMsg({ type: "SYNC_NOW" });
  paint(resp);
  msgEl.textContent = resp?.connected
    ? "Sinkronisasi selesai."
    : "Desktop belum aktif — antrean lokal tetap aman.";
});

btnClaimSug.addEventListener("click", async () => {
  if (!currentSuggestionId) return;
  btnClaimSug.disabled = true;
  msgEl.textContent = "Mencatat aktivitas & XP...";
  const resp = await sendMsg({ type: "CLAIM_ACTIVITY", id: currentSuggestionId });
  paint(resp);
  if (resp?.ok) {
    const xp = resp.xp;
    msgEl.textContent = xp?.leveled_up
      ? `Naik Level! Sora Lv. ${xp.new_level} ${xp.new_title} (+${xp.exp_delta} XP)`
      : `Aktivitas diklaim (+${xp?.exp_delta || 15} XP)!`;
  } else {
    msgEl.textContent = resp?.error || "Gagal klaim aktivitas.";
  }
});

window.setInterval(() => {
  if (!liveFocusActive || liveFocusSec <= 0) return;
  liveFocusSec -= 1;
  focusTimerBadge.textContent = formatTimer(liveFocusSec);
}, 1000);

void init();
