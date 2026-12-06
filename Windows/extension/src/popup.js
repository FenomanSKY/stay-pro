// [Diubah oleh Gemini - 2026-12-06] Logika popup Extension Stay Pro MV3
const connBadge = document.getElementById("conn-badge");
const scrollCount = document.getElementById("scroll-count");
const scrollSplit = document.getElementById("scroll-split");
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

function paint(resp) {
  if (resp?.connected) {
    connBadge.textContent = "Terhubung ke Desktop (:47821)";
    connBadge.className = "badge ok";
  } else if (resp?.needs_pairing) {
    connBadge.textContent = "Belum dipasangkan (masukkan token)";
    connBadge.className = "badge";
  } else {
    connBadge.textContent = "Desktop offline (antrean lokal aktif)";
    connBadge.className = "badge";
  }

  const st = resp?.state;
  if (st) {
    scrollCount.textContent = `${st.today_total_scroll} / ${st.daily_limit}`;
    scrollSplit.textContent = `Windows ${st.windows_scroll} · Android ${st.android_scroll}`;
    const file = MASCOT_FILES[st.mascot_state] || "sora-normal.svg";
    soraImg.src = `../mascot/sora/${file}`;
  }
}

async function init() {
  const saved = await chrome.storage.local.get(["localToken"]);
  if (saved.localToken) tokenInput.value = saved.localToken;
  chrome.runtime.sendMessage({ type: "GET_STATE" }, (resp) => {
    if (!chrome.runtime.lastError) paint(resp);
  });
}

pairForm.addEventListener("submit", (e) => {
  e.preventDefault();
  msgEl.textContent = "Menghubungkan...";
  chrome.runtime.sendMessage(
    { type: "SAVE_PAIRING", localToken: tokenInput.value.trim(), port: 47821 },
    (resp) => {
      if (chrome.runtime.lastError) {
        msgEl.textContent = "Gagal menghubungi background worker.";
        return;
      }
      paint(resp);
      msgEl.textContent = resp?.connected
        ? "Pairing berhasil! Sensor aktif."
        : "Token disimpan, pastikan Stay Pro Desktop sedang berjalan.";
    }
  );
});

void init();
