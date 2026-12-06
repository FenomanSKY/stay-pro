// [Diubah oleh Gemini - 2026-12-06] Service Worker MV3 Stay Pro — antrean offline + fallback counter harian + sinkron loopback 127.0.0.1:47821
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
    focus_mode_active: Boolean(cfg.lastState?.focus_mode_active),
    alert_level: cfg.lastState?.focus_mode_active ? "blocked" : alertLevel,
    suggested_activity: cfg.lastState?.suggested_activity || null,
    offline_local: true,
  };
}

function updateBadge(state) {
  if (!state) return;
  const text = state.today_total_scroll > 0 ? String(state.today_total_scroll) : "";
  chrome.action.setBadgeText({ text });
  const color =
    state.alert_level === "blocked"
      ? "#EF4444"
      : state.alert_level === "warn_80"
        ? "#F59E0B"
        : "#22C55E";
  chrome.action.setBadgeBackgroundColor({ color });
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
  if (!cfg.localToken || cfg.offlineQueue.length === 0) return cfg.lastState;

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
  return latestState;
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
    return { connected: false, needs_pairing: true, state: fallbackState };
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
    return { connected: true, state };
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
    return { connected: false, state: fallbackState };
  }
}

async function fetchLiveState() {
  const cfg = await getConfig();
  if (!cfg.localToken) {
    const fallbackState = buildFallbackState(cfg, cfg.fallbackCount);
    return { connected: false, needs_pairing: true, state: fallbackState };
  }
  try {
    await flushQueue();
    const state = await postToDesktop(cfg.port, cfg.localToken, "/v1/state", null);
    await chrome.storage.local.set({
      lastState: state,
      desktopOnline: true,
      localFallbackDate: cfg.today,
      localFallbackCount: Math.max(cfg.fallbackCount, Number(state.today_total_scroll || 0)),
    });
    updateBadge(state);
    return { connected: true, state };
  } catch {
    const fallbackState = buildFallbackState(cfg, cfg.fallbackCount);
    await chrome.storage.local.set({ desktopOnline: false, lastState: fallbackState });
    return { connected: false, state: fallbackState };
  }
}

chrome.runtime.onInstalled.addListener(() => {
  chrome.alarms.create("staypro-flush", { periodInMinutes: 1 });
});

chrome.alarms.onAlarm.addListener((alarm) => {
  if (alarm.name === "staypro-flush") {
    void fetchLiveState();
  }
});

chrome.runtime.onMessage.addListener((msg, _sender, sendResponse) => {
  if (msg?.type === "SCROLL_EVENT") {
    void handleScrollEvent(msg.payload).then(sendResponse);
    return true;
  }
  if (msg?.type === "GET_STATE") {
    void fetchLiveState().then(sendResponse);
    return true;
  }
  if (msg?.type === "SAVE_PAIRING") {
    void chrome.storage.local
      .set({
        localToken: String(msg.localToken || "").trim(),
        loopbackPort: Number(msg.port || DEFAULT_PORT),
      })
      .then(() => fetchLiveState())
      .then(sendResponse);
    return true;
  }
  return false;
});
