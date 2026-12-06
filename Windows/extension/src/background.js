// [Diubah oleh Gemini - 2026-12-07] Service Worker MV3 Stay Pro v0.2 — jembatan 2-arah (scroll, focus, claim-activity, HUD toggle, broadcast instan, & antrean offline)
import { mergeOfflineQueue, toUtcBucketHour } from "./detector.mjs";

const DEFAULT_PORT = 47821;
const DEFAULT_DAILY_LIMIT = 40;

function todayLocalIso() {
  const d = new Date();
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, "0");
  const day = String(d.getDate()).padStart(2, "0");
  return `${y}-${m}-${day}`;
}

async function getConfig() {
  const data = await chrome.storage.local.get([
    "localToken",
    "loopbackPort",
    "offlineQueue",
    "lastState",
    "localFallbackDate",
    "localFallbackCount",
    "hudEnabled",
  ]);
  const today = todayLocalIso();
  const fallbackCount =
    data.localFallbackDate === today ? Number(data.localFallbackCount || 0) : 0;
  return {
    localToken: data.localToken || "",
    port: Number(data.loopbackPort || DEFAULT_PORT),
    offlineQueue: Array.isArray(data.offlineQueue) ? data.offlineQueue : [],
    lastState: data.lastState || null,
    today,
    fallbackCount,
    hudEnabled: data.hudEnabled !== false,
  };
}

function buildFallbackState(cfg, nextCount) {
  const limit = Number(cfg.lastState?.daily_limit || DEFAULT_DAILY_LIMIT);
  const androidScroll = Number(cfg.lastState?.android_scroll || 0);
  const total = Math.max(nextCount, Number(cfg.lastState?.today_total_scroll || 0));
  const ratio = limit > 0 ? total / limit : 1;
  const alertLevel = ratio >= 1 ? "blocked" : ratio >= 0.8 ? "warn_80" : "none";
  return {
    today_total_scroll: total,
    daily_limit: limit,
    windows_scroll: Math.max(0, total - androidScroll),
    android_scroll: androidScroll,
    tiktok_scroll: Number(cfg.lastState?.tiktok_scroll || 0),
    yt_shorts_scroll: Number(cfg.lastState?.yt_shorts_scroll || 0),
    ig_reels_scroll: Number(cfg.lastState?.ig_reels_scroll || 0),
    focus_mode_active: Boolean(cfg.lastState?.focus_mode_active),
    focus_remaining_sec: Number(cfg.lastState?.focus_remaining_sec || 0),
    alert_level: cfg.lastState?.focus_mode_active ? "blocked" : alertLevel,
    mascot_state: cfg.lastState?.mascot_state || "mascot_normal",
    rpg_level: Number(cfg.lastState?.rpg_level || 1),
    rpg_title: cfg.lastState?.rpg_title || "Novice",
    daily_exp_earned: Number(cfg.lastState?.daily_exp_earned || 0),
    daily_exp_target: Number(cfg.lastState?.daily_exp_target || 100),
    custom_blocked_domains: Array.isArray(cfg.lastState?.custom_blocked_domains)
      ? cfg.lastState.custom_blocked_domains
      : [],
    suggested_activity: cfg.lastState?.suggested_activity || null,
    offline_local: true,
  };
}

function updateBadge(state) {
  if (!state) return;
  const text = state.focus_mode_active
    ? "FOK"
    : state.today_total_scroll > 0
      ? String(state.today_total_scroll)
      : "";
  chrome.action.setBadgeText({ text });
  const color = state.focus_mode_active
    ? "#E86A24"
    : state.alert_level === "blocked"
      ? "#EF4444"
      : state.alert_level === "warn_80"
        ? "#EAB308"
        : "#4CC38A";
  chrome.action.setBadgeBackgroundColor({ color });
}

async function broadcastStateToTabs(state, hudEnabled) {
  try {
    const tabs = await chrome.tabs.query({ url: ["http://*/*", "https://*/*"] });
    for (const tab of tabs) {
      if (typeof tab.id !== "number") continue;
      chrome.tabs
        .sendMessage(tab.id, {
          type: "STATE_PUSH",
          state,
          hudEnabled,
        })
        .catch(() => {
          // Abaikan tab tanpa content script aktif (mis. halaman baru/ekstensi)
        });
    }
  } catch {
    // Abaikan jika izin tabs belum tersedia
  }
}

async function postToDesktop(port, token, path, bodyObj) {
  const opts = {
    method: bodyObj ? "POST" : "GET",
    headers: {
      "X-StayPro-Token": token,
      ...(bodyObj ? { "Content-Type": "application/json" } : {}),
    },
    ...(bodyObj ? { body: JSON.stringify(bodyObj) } : {}),
  };
  const resp = await fetch(`http://127.0.0.1:${port}${path}`, opts);
  if (!resp.ok) {
    throw new Error(`HTTP ${resp.status}`);
  }
  return resp.json();
}

async function flushQueue() {
  const cfg = await getConfig();
  if (!cfg.localToken || cfg.offlineQueue.length === 0) {
    return { state: cfg.lastState, remainingCount: cfg.offlineQueue.length };
  }

  const remaining = [];
  let latestState = cfg.lastState;
  for (const item of cfg.offlineQueue) {
    try {
      latestState = await postToDesktop(cfg.port, cfg.localToken, "/v1/scroll-event", item);
    } catch {
      remaining.push(item);
    }
  }
  await chrome.storage.local.set({ offlineQueue: remaining, lastState: latestState });
  if (latestState) updateBadge(latestState);
  return { state: latestState, remainingCount: remaining.length };
}

async function handleScrollEvent(payload) {
  const cfg = await getConfig();
  const event = {
    platform: payload.platform,
    delta_scroll: Number(payload.delta_scroll || 1),
    delta_sec: Number(payload.delta_sec || 8),
    bucket_hour: payload.bucket_hour || toUtcBucketHour(),
  };

  const nextLocalCount = cfg.fallbackCount + event.delta_scroll;

  if (!cfg.localToken) {
    const nextQueue = mergeOfflineQueue(cfg.offlineQueue, event);
    const fallbackState = buildFallbackState(cfg, nextLocalCount);
    await chrome.storage.local.set({
      offlineQueue: nextQueue,
      localFallbackDate: cfg.today,
      localFallbackCount: nextLocalCount,
      lastState: fallbackState,
    });
    updateBadge(fallbackState);
    return {
      connected: false,
      needs_pairing: true,
      state: fallbackState,
      hudEnabled: cfg.hudEnabled,
      offlineQueueCount: nextQueue.length,
    };
  }

  try {
    await flushQueue();
    const state = await postToDesktop(cfg.port, cfg.localToken, "/v1/scroll-event", event);
    await chrome.storage.local.set({
      lastState: state,
      desktopOnline: true,
      localFallbackDate: cfg.today,
      localFallbackCount: Math.max(nextLocalCount, Number(state.today_total_scroll || 0)),
    });
    updateBadge(state);
    if (state.alert_level === "blocked") {
      void broadcastStateToTabs(state, cfg.hudEnabled);
    }
    return {
      connected: true,
      state,
      hudEnabled: cfg.hudEnabled,
      offlineQueueCount: 0,
    };
  } catch {
    const nextQueue = mergeOfflineQueue(cfg.offlineQueue, event);
    const fallbackState = buildFallbackState(cfg, nextLocalCount);
    await chrome.storage.local.set({
      offlineQueue: nextQueue,
      desktopOnline: false,
      localFallbackDate: cfg.today,
      localFallbackCount: nextLocalCount,
      lastState: fallbackState,
    });
    updateBadge(fallbackState);
    return {
      connected: false,
      state: fallbackState,
      hudEnabled: cfg.hudEnabled,
      offlineQueueCount: nextQueue.length,
    };
  }
}

async function fetchLiveState(shouldBroadcast = false) {
  const cfg = await getConfig();
  if (!cfg.localToken) {
    const fallbackState = buildFallbackState(cfg, cfg.fallbackCount);
    return {
      connected: false,
      needs_pairing: true,
      state: fallbackState,
      hudEnabled: cfg.hudEnabled,
      offlineQueueCount: cfg.offlineQueue.length,
    };
  }
  try {
    const flushed = await flushQueue();
    const state = await postToDesktop(cfg.port, cfg.localToken, "/v1/state", null);
    await chrome.storage.local.set({
      lastState: state,
      desktopOnline: true,
      localFallbackDate: cfg.today,
      localFallbackCount: Math.max(cfg.fallbackCount, Number(state.today_total_scroll || 0)),
    });
    updateBadge(state);
    if (shouldBroadcast) {
      void broadcastStateToTabs(state, cfg.hudEnabled);
    }
    return {
      connected: true,
      state,
      hudEnabled: cfg.hudEnabled,
      offlineQueueCount: flushed.remainingCount,
    };
  } catch {
    const fallbackState = buildFallbackState(cfg, cfg.fallbackCount);
    await chrome.storage.local.set({ desktopOnline: false, lastState: fallbackState });
    return {
      connected: false,
      state: fallbackState,
      hudEnabled: cfg.hudEnabled,
      offlineQueueCount: cfg.offlineQueue.length,
    };
  }
}

async function handleFocusControl(action, minutes) {
  const cfg = await getConfig();
  if (!cfg.localToken) {
    return {
      ok: false,
      connected: false,
      needs_pairing: true,
      error: "Pasangkan token lokal dari Stay Pro Desktop terlebih dahulu.",
      state: buildFallbackState(cfg, cfg.fallbackCount),
      hudEnabled: cfg.hudEnabled,
      offlineQueueCount: cfg.offlineQueue.length,
    };
  }
  try {
    const state = await postToDesktop(cfg.port, cfg.localToken, "/v1/focus", {
      action,
      ...(typeof minutes === "number" ? { minutes } : {}),
    });
    await chrome.storage.local.set({ lastState: state, desktopOnline: true });
    updateBadge(state);
    void broadcastStateToTabs(state, cfg.hudEnabled);
    return {
      ok: true,
      connected: true,
      state,
      hudEnabled: cfg.hudEnabled,
      offlineQueueCount: cfg.offlineQueue.length,
    };
  } catch (err) {
    return {
      ok: false,
      connected: false,
      error: `Desktop tidak terjangkau (${String(err?.message || err)}).`,
      state: buildFallbackState(cfg, cfg.fallbackCount),
      hudEnabled: cfg.hudEnabled,
      offlineQueueCount: cfg.offlineQueue.length,
    };
  }
}

async function handleClaimActivity(id) {
  const cfg = await getConfig();
  if (!cfg.localToken) {
    return {
      ok: false,
      connected: false,
      error: "Pasangkan token lokal terlebih dahulu untuk klaim XP.",
    };
  }
  try {
    const resp = await postToDesktop(cfg.port, cfg.localToken, "/v1/claim-activity", { id });
    if (resp?.state) {
      await chrome.storage.local.set({ lastState: resp.state, desktopOnline: true });
      updateBadge(resp.state);
      void broadcastStateToTabs(resp.state, cfg.hudEnabled);
    }
    return {
      ok: true,
      connected: true,
      xp: resp?.xp || null,
      state: resp?.state || cfg.lastState,
      hudEnabled: cfg.hudEnabled,
      offlineQueueCount: cfg.offlineQueue.length,
    };
  } catch (err) {
    return {
      ok: false,
      connected: false,
      error: `Gagal klaim aktivitas (${String(err?.message || err)}).`,
    };
  }
}

async function handleSetHudEnabled(enabled) {
  const next = Boolean(enabled);
  await chrome.storage.local.set({ hudEnabled: next });
  const cfg = await getConfig();
  const st = cfg.lastState || buildFallbackState(cfg, cfg.fallbackCount);
  void broadcastStateToTabs(st, next);
  return {
    ok: true,
    hudEnabled: next,
    state: st,
    offlineQueueCount: cfg.offlineQueue.length,
  };
}

chrome.runtime.onInstalled.addListener(() => {
  chrome.alarms.create("staypro-flush", { periodInMinutes: 1 });
});

chrome.alarms.onAlarm.addListener((alarm) => {
  if (alarm.name === "staypro-flush") {
    void fetchLiveState(true);
  }
});

chrome.runtime.onMessage.addListener((msg, _sender, sendResponse) => {
  if (msg?.type === "SCROLL_EVENT") {
    void handleScrollEvent(msg.payload).then(sendResponse);
    return true;
  }
  if (msg?.type === "GET_STATE") {
    void fetchLiveState(false).then(sendResponse);
    return true;
  }
  if (msg?.type === "SYNC_NOW") {
    void fetchLiveState(true).then(sendResponse);
    return true;
  }
  if (msg?.type === "SAVE_PAIRING") {
    void chrome.storage.local
      .set({
        localToken: String(msg.localToken || "").trim(),
        loopbackPort: Number(msg.port || DEFAULT_PORT),
      })
      .then(() => fetchLiveState(true))
      .then(sendResponse);
    return true;
  }
  if (msg?.type === "START_FOCUS") {
    void handleFocusControl("start", Number(msg.minutes || 25)).then(sendResponse);
    return true;
  }
  if (msg?.type === "FINISH_FOCUS") {
    void handleFocusControl(msg.completed ? "finish" : "cancel", undefined).then(sendResponse);
    return true;
  }
  if (msg?.type === "CLAIM_ACTIVITY") {
    void handleClaimActivity(String(msg.id || "")).then(sendResponse);
    return true;
  }
  if (msg?.type === "SET_HUD_ENABLED") {
    void handleSetHudEnabled(msg.enabled).then(sendResponse);
    return true;
  }
  return false;
});
