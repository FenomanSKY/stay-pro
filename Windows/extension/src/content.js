// [Diubah oleh Gemini - 2026-12-06] Content script sensor scroll per video unik (anti bolak-balik) + Floating Live HUD Overlay & Blocker Sora (TikTok, YT Shorts, IG Reels)
(() => {
  const COOLDOWN_MS = 650;
  const MAX_SEEN_VIDEOS = 500;
  const SEEN_STORAGE_PREFIX = "staypro_seen_videos_v1_";

  let lastCountAt = 0;
  let lastVideoKey = "";
  let lastUrl = location.href;
  let lastTickAt = Date.now();
  let activeDateIso = "";
  let seenVideos = new Set();
  let sessionCount = 0;
  let duplicateNoticeUntil = 0;
  let duplicateTimer = null;
  let hudCollapsed = false;
  let hudPos = null; // { right, top } atau { left, top } setelah di-drag
  let latestState = {
    today_total_scroll: 0,
    daily_limit: 40,
    windows_scroll: 0,
    android_scroll: 0,
    focus_mode_active: false,
    alert_level: "none",
    suggested_activity: null,
  };

  let shadowHost = null;
  let shadowRoot = null;

  function localDateIso(ms = Date.now()) {
    const d = new Date(ms);
    const y = d.getFullYear();
    const m = String(d.getMonth() + 1).padStart(2, "0");
    const day = String(d.getDate()).padStart(2, "0");
    return `${y}-${m}-${day}`;
  }

  function loadSeenForDate(dateIso) {
    if (activeDateIso === dateIso) return;
    activeDateIso = dateIso;
    seenVideos = new Set();
    lastCountAt = 0;
    lastVideoKey = "";
    try {
      const raw = sessionStorage.getItem(SEEN_STORAGE_PREFIX + dateIso);
      if (raw) {
        const arr = JSON.parse(raw);
        if (Array.isArray(arr)) {
          for (const item of arr.slice(-MAX_SEEN_VIDEOS)) {
            if (typeof item === "string" && item) seenVideos.add(item);
          }
        }
      }
    } catch {
      // ignore storage errors
    }
  }

  function persistSeen() {
    try {
      sessionStorage.setItem(
        SEEN_STORAGE_PREFIX + activeDateIso,
        JSON.stringify(Array.from(seenVideos).slice(-MAX_SEEN_VIDEOS))
      );
    } catch {
      // ignore
    }
  }

  function rememberVideo(key) {
    if (seenVideos.size >= MAX_SEEN_VIDEOS) {
      const oldest = seenVideos.values().next().value;
      if (oldest !== undefined) seenVideos.delete(oldest);
    }
    seenVideos.add(key);
    persistSeen();
  }

  function detectPlatform(urlStr) {
    try {
      const u = new URL(urlStr);
      const host = u.hostname.toLowerCase();
      const path = u.pathname.toLowerCase();
      if (host.endsWith("youtube.com")) return path.startsWith("/shorts") ? "yt_shorts" : null;
      if (host === "tiktok.com" || host.endsWith(".tiktok.com")) {
        if (path.startsWith("/login") || path.startsWith("/upload") || path.startsWith("/settings")) {
          return null;
        }
        return "tiktok";
      }
      if (host.endsWith("instagram.com")) {
        return path.startsWith("/reels") || path.startsWith("/reel/") ? "ig_reels" : null;
      }
      return null;
    } catch {
      return null;
    }
  }

  function platformLabel(platform) {
    if (platform === "tiktok") return "TikTok";
    if (platform === "yt_shorts") return "YT Shorts";
    if (platform === "ig_reels") return "IG Reels";
    return "Feed";
  }

  function findActiveVideoElement() {
    const videos = Array.from(document.querySelectorAll("video"));
    const vh = window.innerHeight || 800;
    let best = null;
    let bestDist = Infinity;
    for (const v of videos) {
      const rect = v.getBoundingClientRect();
      if (rect.height < 120 || rect.bottom <= 0 || rect.top >= vh) continue;
      const center = rect.top + rect.height / 2;
      const dist = Math.abs(center - vh / 2);
      if (dist < bestDist) {
        bestDist = dist;
        best = v;
      }
    }
    return best;
  }

  function extractTikTokDomKey(videoEl) {
    if (!videoEl) return "";
    // 1. Cari ID video TikTok dari container terdekat (article / item container)
    const container =
      videoEl.closest(
        'article, [data-e2e="recommend-list-item-container"], [data-e2e="search_video-item"], [data-video-id], [data-scroll-index]'
      ) || videoEl.parentElement;

    if (container) {
      const directId =
        container.getAttribute("data-video-id") ||
        videoEl.getAttribute("data-video-id") ||
        "";
      if (directId) return `id:${directId.trim()}`;

      const link = container.querySelector('a[href*="/video/"]');
      if (link) {
        const m = String(link.getAttribute("href") || "").match(/\/video\/(\d+)/i);
        if (m && m[1]) return m[1];
      }

      const wrapperWithId = container.querySelector('[id^="xgwrapper-"], [id*="video-"]');
      if (wrapperWithId) {
        const m = String(wrapperWithId.id || "").match(/(\d{10,})/);
        if (m && m[1]) return m[1];
      }

      // 2. Kombinasi author + caption (stabil meski di-scroll bolak-balik di For You feed)
      const authorEl = container.querySelector(
        '[data-e2e="video-author-uniqueid"], [data-e2e="browse-username"], a[href^="/@"]'
      );
      const descEl = container.querySelector(
        '[data-e2e="video-desc"], [data-e2e="browse-video-desc"]'
      );
      const author = (authorEl?.textContent || "").trim().toLowerCase().slice(0, 32);
      const desc = (descEl?.textContent || "")
        .replace(/\s+/g, " ")
        .trim()
        .toLowerCase()
        .slice(0, 48);
      if (author || desc) {
        return `dom:${author}|${desc}`;
      }
    }

    // 3. Fallback src / poster stabil
    const src = (videoEl.currentSrc || videoEl.src || videoEl.getAttribute("poster") || "").trim();
    if (src) return `src:${src.slice(0, 96)}`;
    return "";
  }

  function currentKey(platform) {
    const path = location.pathname;
    if (platform === "yt_shorts") {
      const id = path.split("/")[2];
      if (id) return `yt:${id}`;
      const v = findActiveVideoElement();
      const src = v?.currentSrc || v?.src || "";
      return src ? `yt:${src.slice(0, 96)}` : "";
    }
    if (platform === "ig_reels") {
      const id = path.split("/")[2];
      if (id) return `ig:${id}`;
      const v = findActiveVideoElement();
      const src = v?.currentSrc || v?.src || "";
      return src ? `ig:${src.slice(0, 96)}` : "";
    }
    if (platform === "tiktok") {
      const urlMatch = path.match(/\/(?:video|v)\/(\d+)/i);
      if (urlMatch && urlMatch[1]) return `tt:${urlMatch[1]}`;
      const v = findActiveVideoElement();
      const domKey = extractTikTokDomKey(v);
      return domKey ? `tt:${domKey}` : "";
    }
    return "";
  }

  function ensureShadow() {
    if (shadowRoot) return shadowRoot;
    shadowHost = document.createElement("div");
    shadowHost.id = "staypro-sora-overlay-host";
    shadowHost.style.cssText = "position:fixed;inset:0;pointer-events:none;z-index:2147483647;";
    document.documentElement.appendChild(shadowHost);
    shadowRoot = shadowHost.attachShadow({ mode: "open" });
    return shadowRoot;
  }

  function clearOverlay() {
    if (shadowRoot) shadowRoot.innerHTML = "";
    if (shadowHost) shadowHost.style.pointerEvents = "none";
  }

  function pauseAllVideos() {
    document.querySelectorAll("video").forEach((v) => {
      try {
        v.pause();
      } catch {
        // ignore
      }
    });
  }

  function esc(str) {
    return String(str || "")
      .replaceAll("&", "&amp;")
      .replaceAll("<", "&lt;")
      .replaceAll(">", "&gt;");
  }

  function safeMascotUrl(filename) {
    try {
      if (typeof chrome !== "undefined" && chrome.runtime && chrome.runtime.getURL) {
        return chrome.runtime.getURL(`mascot/sora/${filename}`);
      }
    } catch {
      // ignore in standalone test harness
    }
    return "";
  }

  function attachDrag(hudEl) {
    let dragging = false;
    let startX = 0;
    let startY = 0;
    let originLeft = 0;
    let originTop = 0;

    hudEl.addEventListener("pointerdown", (e) => {
      if (e.target && e.target.closest && e.target.closest("button")) return;
      dragging = true;
      const rect = hudEl.getBoundingClientRect();
      startX = e.clientX;
      startY = e.clientY;
      originLeft = rect.left;
      originTop = rect.top;
      hudEl.setPointerCapture?.(e.pointerId);
    });

    hudEl.addEventListener("pointermove", (e) => {
      if (!dragging) return;
      const nextLeft = Math.max(8, Math.min(window.innerWidth - hudEl.offsetWidth - 8, originLeft + (e.clientX - startX)));
      const nextTop = Math.max(8, Math.min(window.innerHeight - hudEl.offsetHeight - 8, originTop + (e.clientY - startY)));
      hudPos = { left: nextLeft, top: nextTop };
      hudEl.style.right = "auto";
      hudEl.style.left = `${nextLeft}px`;
      hudEl.style.top = `${nextTop}px`;
    });

    const endDrag = () => {
      dragging = false;
    };
    hudEl.addEventListener("pointerup", endDrag);
    hudEl.addEventListener("pointercancel", endDrag);
  }

  function renderStateOverlay(stateInput) {
    const platform = detectPlatform(location.href);
    if (!platform) {
      clearOverlay();
      return;
    }

    if (stateInput) {
      latestState = { ...latestState, ...stateInput };
    }
    const state = latestState;
    const root = ensureShadow();

    // 1. Blocked (kuota habis atau Focus Mode aktif) -> layar penuh pemblokir Sora
    if (state.alert_level === "blocked" || state.focus_mode_active) {
      pauseAllVideos();
      shadowHost.style.pointerEvents = "auto";
      const soraFile = state.focus_mode_active ? "sora-focus.svg" : "sora-abu-gosong.svg";
      const soraUrl = safeMascotUrl(soraFile);
      const heading = state.focus_mode_active
        ? "Mode Fokus Sedang Aktif"
        : "Batas Scroll Harian Tercapai";
      const sugTitle =
        state.suggested_activity?.title ||
        "Jalan keluar 10 menit atau lanjutkan tugas prioritasmu.";
      const sugCat = state.suggested_activity?.category || "produktif";

      root.innerHTML = `
        <style>
          .sp-backdrop {
            position: fixed; inset: 0; background: rgba(14, 15, 17, 0.94);
            display: flex; align-items: center; justify-content: center;
            font-family: "Segoe UI", system-ui, sans-serif; color: #f0f0f2;
          }
          .sp-modal {
            width: min(460px, 92vw); background: #1a1c20; border: 1px solid rgba(255,255,255,0.14);
            border-radius: 18px; padding: 28px 26px; text-align: center;
            box-shadow: 0 24px 64px rgba(0,0,0,0.65);
          }
          .sp-modal img { width: 112px; height: 112px; margin-bottom: 10px; }
          .sp-h { margin: 0 0 6px 0; font-size: 20px; font-weight: 700; }
          .sp-meta { font-size: 13px; color: #a4a8b2; margin-bottom: 18px; }
          .sp-sug {
            background: #141518; border: 1px solid rgba(232,106,36,0.4);
            border-radius: 12px; padding: 14px; margin-bottom: 18px; text-align: left;
          }
          .sp-sug-cat { font-size: 11px; font-weight: 700; color: #eab308; }
          .sp-sug-txt { font-size: 14px; font-weight: 600; margin-top: 4px; color: #f0f0f2; }
          .sp-btn {
            width: 100%; padding: 11px 16px; border-radius: 10px; border: none;
            background: #e86a24; color: #fff; font-size: 14px; font-weight: 600; cursor: pointer;
          }
          .sp-btn:hover { background: #d95b16; }
        </style>
        <div class="sp-backdrop">
          <div class="sp-modal">
            ${soraUrl ? `<img src="${soraUrl}" alt="Sora Stay Pro" />` : ""}
            <h2 class="sp-h">${heading}</h2>
            <div class="sp-meta">Total hari ini: <strong>${state.today_total_scroll} / ${state.daily_limit}</strong> scroll (Windows ${state.windows_scroll} · Android ${state.android_scroll})</div>
            <div class="sp-sug">
              <div class="sp-sug-cat">Saran Pengganti · ${esc(sugCat)}</div>
              <div class="sp-sug-txt">${esc(sugTitle)}</div>
            </div>
            <button class="sp-btn" id="sp-leave-btn">Kembali Produktif (Tinggalkan Halaman)</button>
          </div>
        </div>`;

      const leaveBtn = root.getElementById("sp-leave-btn");
      if (leaveBtn) {
        leaveBtn.onclick = () => {
          window.location.href = "about:blank";
        };
      }
      return;
    }

    // 2. Floating Live Scroll Counter HUD (SELALU TAMPIL saat membuka TikTok / YT Shorts / IG Reels)
    shadowHost.style.pointerEvents = "none";
    const total = Number(state.today_total_scroll || 0);
    const limit = Math.max(1, Number(state.daily_limit || 40));
    const pct = Math.min(100, Math.round((total / limit) * 100));
    const isWarn = state.alert_level === "warn_80" || pct >= 80;
    const isDupNotice = Date.now() < duplicateNoticeUntil;

    const accentColor = isWarn ? "#eab308" : "#4cc38a";
    const borderColor = isWarn ? "rgba(234,179,8,0.52)" : "rgba(255,255,255,0.16)";
    const soraFile = isWarn ? "sora-bosan.svg" : "sora-normal.svg";
    const soraUrl = safeMascotUrl(soraFile);
    const posCss = hudPos
      ? `left:${hudPos.left}px;top:${hudPos.top}px;right:auto;`
      : `top:16px;right:16px;`;

    root.innerHTML = `
      <style>
        .sp-hud {
          position: fixed; ${posCss}
          background: rgba(24, 26, 31, 0.92);
          backdrop-filter: blur(12px);
          color: #f0f0f2;
          border: 1px solid ${borderColor};
          border-radius: 14px;
          font-family: "Segoe UI", system-ui, sans-serif;
          box-shadow: 0 12px 32px rgba(0, 0, 0, 0.45);
          pointer-events: auto;
          user-select: none;
          cursor: grab;
          min-width: ${hudCollapsed ? "auto" : "228px"};
          max-width: 288px;
          overflow: hidden;
          transition: border-color 0.2s ease;
        }
        .sp-hud:active { cursor: grabbing; }
        .sp-row {
          display: flex; align-items: center; gap: 10px;
          padding: ${hudCollapsed ? "7px 10px" : "10px 12px 8px 12px"};
        }
        .sp-icon { width: ${hudCollapsed ? "22px" : "34px"}; height: ${hudCollapsed ? "22px" : "34px"}; flex-shrink: 0; }
        .sp-dot {
          width: 8px; height: 8px; border-radius: 99px;
          background: ${accentColor}; flex-shrink: 0;
        }
        .sp-body { flex: 1; min-width: 0; }
        .sp-top {
          display: flex; align-items: center; justify-content: space-between; gap: 6px;
        }
        .sp-plat { font-size: 11px; font-weight: 600; color: #a4a8b2; letter-spacing: 0.01em; }
        .sp-count {
          font-size: ${hudCollapsed ? "13px" : "17px"};
          font-weight: 700;
          font-variant-numeric: tabular-nums;
          color: #f0f0f2;
          line-height: 1.2;
        }
        .sp-limit { font-size: 12px; font-weight: 500; color: #8c929e; }
        .sp-sub {
          font-size: 11px; color: ${isDupNotice ? "#eab308" : isWarn ? "#fde68a" : "#8c929e"};
          margin-top: 2px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
        }
        .sp-toggle {
          background: rgba(255,255,255,0.08); border: none; color: #cbd5e1;
          width: 22px; height: 22px; border-radius: 6px; cursor: pointer;
          font-size: 13px; line-height: 1; display: flex; align-items: center; justify-content: center;
          flex-shrink: 0;
        }
        .sp-toggle:hover { background: rgba(255,255,255,0.16); color: #fff; }
        .sp-bar-track { height: 3px; background: rgba(255,255,255,0.08); width: 100%; }
        .sp-bar-fill { height: 100%; width: ${pct}%; background: ${accentColor}; transition: width 0.25s ease; }
      </style>
      <div class="sp-hud" id="sp-hud" data-platform="${platform}" data-total="${total}" data-session="${sessionCount}" data-seen="${seenVideos.size}" data-duplicate="${isDupNotice ? "1" : "0"}">
        <div class="sp-row">
          ${soraUrl ? `<img class="sp-icon" src="${soraUrl}" alt="Sora" />` : `<span class="sp-dot"></span>`}
          ${
            hudCollapsed
              ? `<div class="sp-count">${total}<span class="sp-limit">/${limit}</span></div>`
              : `<div class="sp-body">
                  <div class="sp-top">
                    <span class="sp-plat">Stay Pro · ${esc(platformLabel(platform))}</span>
                  </div>
                  <div class="sp-count">${total} <span class="sp-limit">/ ${limit} scroll</span></div>
                  <div class="sp-sub">${
                    isDupNotice
                      ? "Video sama · tidak dihitung (+0)"
                      : isWarn
                        ? esc(state.suggested_activity?.title || "Mendekati batas 80% harian!")
                        : `Sesi ini +${sessionCount} video unik · ${seenVideos.size} ditonton`
                  }</div>
                </div>`
          }
          <button class="sp-toggle" id="sp-toggle-btn" title="${hudCollapsed ? "Perluas" : "Ringkas"}">${hudCollapsed ? "+" : "−"}</button>
        </div>
        <div class="sp-bar-track"><div class="sp-bar-fill"></div></div>
      </div>`;

    const hudEl = root.getElementById("sp-hud");
    if (hudEl) attachDrag(hudEl);
    const toggleBtn = root.getElementById("sp-toggle-btn");
    if (toggleBtn) {
      toggleBtn.onclick = (e) => {
        e.stopPropagation();
        hudCollapsed = !hudCollapsed;
        renderStateOverlay(null);
      };
    }
  }

  function showDuplicateNotice() {
    duplicateNoticeUntil = Date.now() + 1800;
    renderStateOverlay(null);
    if (duplicateTimer) clearTimeout(duplicateTimer);
    duplicateTimer = setTimeout(() => {
      renderStateOverlay(null);
    }, 1850);
  }

  function sendScroll(platform) {
    const now = Date.now();
    const deltaSec = Math.min(60, Math.max(1, Math.round((now - lastTickAt) / 1000)));
    lastTickAt = now;
    sessionCount += 1;
    // Video baru unik terhitung -> segera bersihkan notifikasi duplikat agar subtitle akurat
    duplicateNoticeUntil = 0;
    if (duplicateTimer) {
      clearTimeout(duplicateTimer);
      duplicateTimer = null;
    }

    // Optimistic update agar angka di overlay naik seketika
    latestState = {
      ...latestState,
      today_total_scroll: Number(latestState.today_total_scroll || 0) + 1,
      windows_scroll: Number(latestState.windows_scroll || 0) + 1,
    };
    renderStateOverlay(null);

    if (typeof chrome !== "undefined" && chrome.runtime && chrome.runtime.sendMessage) {
      chrome.runtime.sendMessage(
        {
          type: "SCROLL_EVENT",
          payload: { platform, delta_scroll: 1, delta_sec: deltaSec },
        },
        (resp) => {
          if (chrome.runtime.lastError) return;
          if (resp?.state) renderStateOverlay(resp.state);
        }
      );
    }
  }

  function requestInitialState() {
    renderStateOverlay(null);
    if (typeof chrome !== "undefined" && chrome.runtime && chrome.runtime.sendMessage) {
      chrome.runtime.sendMessage({ type: "GET_STATE" }, (resp) => {
        if (chrome.runtime.lastError) return;
        if (resp?.state) renderStateOverlay(resp.state);
      });
    }
  }

  function checkAndCount() {
    const platform = detectPlatform(location.href);
    if (!platform) {
      clearOverlay();
      return;
    }

    const now = Date.now();
    loadSeenForDate(localDateIso(now));

    // Pastikan Floating HUD langsung tampil saat halaman TikTok/Shorts/Reels terbuka
    if (!shadowRoot || !shadowRoot.getElementById("sp-hud")) {
      renderStateOverlay(null);
    }

    const key = currentKey(platform);
    if (!key || key === lastVideoKey) return;

    // Cek apakah video ini SUDAH PERNAH dilihat/discroll sebelumnya (bolak-balik)
    if (seenVideos.has(key)) {
      lastVideoKey = key;
      showDuplicateNotice();
      return;
    }

    // Video pertama saat baru masuk halaman -> tandai sudah dilihat (belum menghitung scroll)
    if (seenVideos.size === 0) {
      rememberVideo(key);
      lastVideoKey = key;
      lastCountAt = now;
      requestInitialState();
      return;
    }

    // Debounce 650 ms agar animasi scroll cepat tidak double-count
    if (lastCountAt > 0 && now - lastCountAt < COOLDOWN_MS) return;

    rememberVideo(key);
    lastVideoKey = key;
    lastCountAt = now;
    sendScroll(platform);
  }

  // Pantau perpindahan SPA & scroll video
  window.addEventListener("wheel", () => setTimeout(checkAndCount, 260), { passive: true });
  window.addEventListener("keydown", (e) => {
    if (e.key === "ArrowDown" || e.key === "ArrowUp" || e.key === "PageDown" || e.key === "PageUp") {
      setTimeout(checkAndCount, 260);
    }
  });
  window.addEventListener("popstate", () => setTimeout(checkAndCount, 200));

  window.setInterval(() => {
    if (location.href !== lastUrl) {
      lastUrl = location.href;
      checkAndCount();
    } else if (detectPlatform(location.href)) {
      checkAndCount();
    }
  }, 750);

  setTimeout(() => {
    if (detectPlatform(location.href)) {
      requestInitialState();
      checkAndCount();
    }
  }, 350);
})();
