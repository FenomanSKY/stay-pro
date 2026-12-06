// [Diubah oleh Gemini - 2026-12-07] Modul utama Tauri 2 Stay Pro Desktop (IPC commands + MMORPG Quest/EXP + Situs Distraksi Kustom + Extension Heartbeat + Google Drive appDataFolder Sync)
pub mod db;
pub mod gdrive;
pub mod loopback;
pub mod rpg;
pub mod streak;

use chrono::Utc;
use db::{
    ActivitySuggestion, CalendarMonthPayload, DashboardPayload, Database, DayDetailPayload,
    FocusSession, TaskItem, UpcomingItem, XpActionResult,
};
use gdrive::{DetectedGoogleJson, GoogleAuthResult, SyncReport};
use loopback::{start_loopback_server, DEFAULT_LOOPBACK_PORT};
use std::path::PathBuf;
use std::sync::{Arc, Mutex};
use tauri::menu::{Menu, MenuItem};
use tauri::tray::{MouseButton, MouseButtonState, TrayIconBuilder, TrayIconEvent};
use tauri::{Emitter, Manager, State, WindowEvent};

pub struct AppState {
    pub db: Arc<Mutex<Database>>,
}

#[tauri::command]
fn get_dashboard(state: State<AppState>, just_completed_task: Option<bool>) -> Result<DashboardPayload, String> {
    let guard = state.db.lock().map_err(|_| "db lock".to_string())?;
    guard.get_dashboard(just_completed_task.unwrap_or(false))
}

#[tauri::command]
fn add_task(
    state: State<AppState>,
    title: String,
    is_priority: bool,
    scheduled_date: Option<String>,
    difficulty: Option<String>,
    exp_reward: Option<u32>,
) -> Result<TaskItem, String> {
    let guard = state.db.lock().map_err(|_| "db lock".to_string())?;
    guard.add_task(
        &title,
        is_priority,
        scheduled_date.as_deref(),
        difficulty.as_deref(),
        exp_reward,
    )
}

#[tauri::command]
fn get_calendar_month(
    state: State<AppState>,
    year: i32,
    month: u32,
) -> Result<CalendarMonthPayload, String> {
    let guard = state.db.lock().map_err(|_| "db lock".to_string())?;
    guard.get_calendar_month(year, month)
}

#[tauri::command]
fn get_day_detail(state: State<AppState>, date: String) -> Result<DayDetailPayload, String> {
    let guard = state.db.lock().map_err(|_| "db lock".to_string())?;
    guard.get_day_detail(&date)
}

#[tauri::command]
fn save_day_note(state: State<AppState>, date: String, content: String) -> Result<String, String> {
    let guard = state.db.lock().map_err(|_| "db lock".to_string())?;
    guard.save_day_note(&date, &content)
}

#[tauri::command]
fn list_upcoming(state: State<AppState>, limit: Option<usize>) -> Result<Vec<UpcomingItem>, String> {
    let guard = state.db.lock().map_err(|_| "db lock".to_string())?;
    guard.list_upcoming_items(limit.unwrap_or(12))
}

#[tauri::command]
fn toggle_task(state: State<AppState>, id: String) -> Result<XpActionResult, String> {
    let guard = state.db.lock().map_err(|_| "db lock".to_string())?;
    guard.toggle_task(&id)
}

#[tauri::command]
fn delete_task(state: State<AppState>, id: String) -> Result<(), String> {
    let guard = state.db.lock().map_err(|_| "db lock".to_string())?;
    guard.delete_task(&id)
}

#[tauri::command]
fn start_focus(state: State<AppState>, target_minutes: u32, task_id: Option<String>) -> Result<FocusSession, String> {
    let guard = state.db.lock().map_err(|_| "db lock".to_string())?;
    guard.start_focus(target_minutes, task_id)
}

#[tauri::command]
fn finish_focus(state: State<AppState>, completed: bool) -> Result<XpActionResult, String> {
    let guard = state.db.lock().map_err(|_| "db lock".to_string())?;
    guard.finish_focus(completed)
}

#[tauri::command]
fn add_suggestion(
    state: State<AppState>,
    title: String,
    category: String,
    exp_reward: Option<u32>,
) -> Result<ActivitySuggestion, String> {
    let guard = state.db.lock().map_err(|_| "db lock".to_string())?;
    guard.add_suggestion(&title, &category, exp_reward)
}

#[tauri::command]
fn choose_suggestion(state: State<AppState>, id: String) -> Result<XpActionResult, String> {
    let guard = state.db.lock().map_err(|_| "db lock".to_string())?;
    guard.choose_suggestion(&id)
}

#[tauri::command]
fn simulate_scroll(state: State<AppState>, platform: String, delta: u32) -> Result<DashboardPayload, String> {
    let guard = state.db.lock().map_err(|_| "db lock".to_string())?;
    guard.record_scroll(&platform, delta, delta * 8, None)?;
    guard.get_dashboard(false)
}

#[tauri::command]
fn update_limits(
    state: State<AppState>,
    daily_scroll_limit: u32,
    daily_exp_target: Option<u32>,
    device_name: String,
) -> Result<DashboardPayload, String> {
    let guard = state.db.lock().map_err(|_| "db lock".to_string())?;
    guard.set_setting("daily_scroll_limit", &daily_scroll_limit.to_string())?;
    if let Some(exp_target) = daily_exp_target {
        let clamped = exp_target.clamp(10, 10_000);
        guard.set_setting("daily_exp_target", &clamped.to_string())?;
    }
    if !device_name.trim().is_empty() {
        guard.set_setting("device_name", device_name.trim())?;
    }
    guard.set_setting("settings_updated_at", &Utc::now().to_rfc3339())?;
    let today = Database::today_local_date();
    guard.recompute_day(&today)?;
    guard.get_dashboard(false)
}

#[tauri::command]
fn update_daily_exp_target(
    state: State<AppState>,
    daily_exp_target: u32,
) -> Result<DashboardPayload, String> {
    let guard = state.db.lock().map_err(|_| "db lock".to_string())?;
    let clamped = daily_exp_target.clamp(10, 10_000);
    guard.set_setting("daily_exp_target", &clamped.to_string())?;
    guard.set_setting("settings_updated_at", &Utc::now().to_rfc3339())?;
    let today = Database::today_local_date();
    guard.recompute_day(&today)?;
    guard.get_dashboard(false)
}

#[tauri::command]
fn update_custom_blocked_domains(
    state: State<AppState>,
    domains: Vec<String>,
) -> Result<DashboardPayload, String> {
    let guard = state.db.lock().map_err(|_| "db lock".to_string())?;
    guard.set_custom_blocked_domains(&domains)?;
    guard.get_dashboard(false)
}

#[tauri::command]
fn open_extension_folder() -> Result<String, String> {
    let mut candidates: Vec<PathBuf> = Vec::new();
    if let Ok(exe) = std::env::current_exe() {
        if let Some(dir) = exe.parent() {
            candidates.push(dir.join("extension"));
            candidates.push(dir.join("Windows").join("extension"));
            if let Some(p1) = dir.parent() {
                candidates.push(p1.join("extension"));
                if let Some(p2) = p1.parent() {
                    candidates.push(p2.join("extension"));
                    if let Some(p3) = p2.parent() {
                        candidates.push(p3.join("extension"));
                        if let Some(p4) = p3.parent() {
                            candidates.push(p4.join("extension"));
                        }
                    }
                }
            }
        }
    }
    if let Ok(cwd) = std::env::current_dir() {
        candidates.push(cwd.join("extension"));
        candidates.push(cwd.join("Windows").join("extension"));
        if let Some(p1) = cwd.parent() {
            candidates.push(p1.join("extension"));
        }
    }

    let found = candidates
        .into_iter()
        .find(|p| p.join("manifest.json").is_file());

    let Some(ext_dir) = found else {
        return Err(
            "Folder ekstensi tidak ditemukan di sekitar berkas ini. Ekstrak Stay-Pro-Extension.zip lalu muat lewat Load Unpacked di browser."
                .to_string(),
        );
    };

    let target = ext_dir.to_string_lossy().to_string();
    #[cfg(target_os = "windows")]
    {
        std::process::Command::new("explorer")
            .arg(&ext_dir)
            .spawn()
            .map_err(|e| format!("Gagal membuka File Explorer: {e}"))?;
    }
    Ok(target)
}

#[tauri::command]
fn save_google_oauth_config(
    state: State<AppState>,
    client_id: String,
    client_secret: String,
) -> Result<(), String> {
    let cid = client_id.trim();
    if cid.is_empty() {
        return Err("Google OAuth Client ID tidak boleh kosong".to_string());
    }
    let guard = state.db.lock().map_err(|_| "db lock".to_string())?;
    guard.set_setting("gdrive_client_id", cid)?;
    guard.set_setting("gdrive_client_secret", client_secret.trim())?;
    Ok(())
}

#[tauri::command]
fn import_google_oauth_json(state: State<AppState>, raw_json: String) -> Result<String, String> {
    let (cid, csec) = gdrive::parse_google_client_json(&raw_json)?;
    let guard = state.db.lock().map_err(|_| "db lock".to_string())?;
    guard.set_setting("gdrive_client_id", &cid)?;
    guard.set_setting("gdrive_client_secret", &csec)?;
    Ok(cid)
}

#[tauri::command]
fn open_google_console_step(step: String) -> Result<(), String> {
    gdrive::open_google_console_step(&step)
}

#[tauri::command]
fn detect_downloads_google_json() -> Option<DetectedGoogleJson> {
    gdrive::detect_downloads_google_json()
}

#[tauri::command]
fn apply_detected_google_json(state: State<AppState>, file_path: String) -> Result<String, String> {
    let guard = state.db.lock().map_err(|_| "db lock".to_string())?;
    gdrive::apply_detected_google_json(&guard, &file_path)
}

#[tauri::command]
fn complete_onboarding(
    state: State<AppState>,
    daily_scroll_limit: u32,
    daily_exp_target: u32,
) -> Result<DashboardPayload, String> {
    let guard = state.db.lock().map_err(|_| "db lock".to_string())?;
    guard.set_setting("daily_scroll_limit", &daily_scroll_limit.to_string())?;
    guard.set_setting(
        "daily_exp_target",
        &daily_exp_target.clamp(10, 10_000).to_string(),
    )?;
    guard.set_setting("settings_updated_at", &Utc::now().to_rfc3339())?;
    guard.set_setting("onboarding_completed", "1")?;
    let today = Database::today_local_date();
    guard.recompute_day(&today)?;
    guard.get_dashboard(false)
}

#[tauri::command]
fn reset_onboarding(state: State<AppState>) -> Result<DashboardPayload, String> {
    let guard = state.db.lock().map_err(|_| "db lock".to_string())?;
    guard.set_setting("onboarding_completed", "0")?;
    guard.get_dashboard(false)
}

#[tauri::command]
fn export_local_backup(state: State<AppState>) -> Result<String, String> {
    let guard = state.db.lock().map_err(|_| "db lock".to_string())?;
    guard.export_local_backup_json()
}

#[tauri::command]
fn import_local_backup(state: State<AppState>, raw_json: String) -> Result<String, String> {
    let guard = state.db.lock().map_err(|_| "db lock".to_string())?;
    guard.import_local_backup_json(&raw_json)
}

#[tauri::command]
async fn sign_in_google(state: State<'_, AppState>) -> Result<GoogleAuthResult, String> {
    gdrive::sign_in_google(Arc::clone(&state.db)).await
}

#[tauri::command]
async fn disconnect_google(state: State<'_, AppState>) -> Result<(), String> {
    let guard = state.db.lock().map_err(|_| "db lock".to_string())?;
    guard.set_setting("gdrive_access_token", "")?;
    guard.set_setting("gdrive_refresh_token", "")?;
    guard.set_setting("gdrive_token_expiry", "")?;
    guard.set_setting("gdrive_email", "")?;
    guard.set_setting("gdrive_name", "")?;
    guard.set_setting("gdrive_connected_at", "")?;
    guard.set_setting("gdrive_cloud_files_json", "[]")?;
    guard.set_setting("gdrive_synced_devices_json", "[]")?;
    Ok(())
}

#[tauri::command]
async fn trigger_sync(state: State<'_, AppState>) -> Result<SyncReport, String> {
    Ok(gdrive::sync_now(Arc::clone(&state.db)).await)
}

fn resolve_db_path(app: &tauri::App) -> PathBuf {
    app.path()
        .app_local_data_dir()
        .unwrap_or_else(|_| PathBuf::from("."))
        .join("stay-pro.db")
}

pub fn run() {
    tauri::Builder::default()
        .setup(|app| {
            let db_path = resolve_db_path(app);
            let database = Database::open_path(&db_path, DEFAULT_LOOPBACK_PORT)
                .expect("Gagal membuka SQLite lokal Stay Pro");
            let shared_db = Arc::new(Mutex::new(database));
            app.manage(AppState {
                db: Arc::clone(&shared_db),
            });

            // Start local HTTP loopback bridge 127.0.0.1:47821 for Chrome/Edge Extension
            let app_handle = app.handle().clone();
            let bridge_db = Arc::clone(&shared_db);
            tauri::async_runtime::spawn(async move {
                let hook_handle = app_handle.clone();
                let hook = Arc::new(move || {
                    let _ = hook_handle.emit("staypro://state-changed", ());
                });
                let _ = start_loopback_server(bridge_db, DEFAULT_LOOPBACK_PORT, Some(hook)).await;
            });

            // Background Google Drive appDataFolder sync every 10 minutes
            let sync_db = Arc::clone(&shared_db);
            let sync_handle = app.handle().clone();
            tauri::async_runtime::spawn(async move {
                let mut ticker = tokio::time::interval(std::time::Duration::from_secs(600));
                loop {
                    ticker.tick().await;
                    let report = gdrive::sync_now(Arc::clone(&sync_db)).await;
                    if report.ok {
                        let _ = sync_handle.emit("staypro://state-changed", ());
                    }
                }
            });

            // System Tray Icon
            let open_item = MenuItem::with_id(app, "open", "Buka Stay Pro", true, None::<&str>)?;
            let focus_item = MenuItem::with_id(app, "focus25", "Mulai Focus 25 Menit", true, None::<&str>)?;
            let quit_item = MenuItem::with_id(app, "quit", "Keluar", true, None::<&str>)?;
            let menu = Menu::with_items(app, &[&open_item, &focus_item, &quit_item])?;

            let tray_db = Arc::clone(&shared_db);
            let _tray = TrayIconBuilder::with_id("stay-pro-tray")
                .tooltip("Stay Pro — Sora aktif memantau scroll")
                .icon(app.default_window_icon().unwrap().clone())
                .menu(&menu)
                .on_menu_event(move |app, event| match event.id().as_ref() {
                    "open" => {
                        if let Some(w) = app.get_webview_window("main") {
                            let _ = w.show();
                            let _ = w.set_focus();
                        }
                    }
                    "focus25" => {
                        if let Ok(g) = tray_db.lock() {
                            let _ = g.start_focus(25, None);
                        }
                        let _ = app.emit("staypro://state-changed", ());
                    }
                    "quit" => {
                        app.exit(0);
                    }
                    _ => {}
                })
                .on_tray_icon_event(|tray, event| {
                    if let TrayIconEvent::Click {
                        button: MouseButton::Left,
                        button_state: MouseButtonState::Up,
                        ..
                    } = event
                    {
                        if let Some(w) = tray.app_handle().get_webview_window("main") {
                            let _ = w.show();
                            let _ = w.set_focus();
                        }
                    }
                })
                .build(app)?;

            Ok(())
        })
        .on_window_event(|window, event| {
            // Hide to tray when closed so background loopback & scroll guard stay alive
            if let WindowEvent::CloseRequested { api, .. } = event {
                let _ = window.hide();
                api.prevent_close();
            }
        })
        .invoke_handler(tauri::generate_handler![
            get_dashboard,
            add_task,
            toggle_task,
            delete_task,
            get_calendar_month,
            get_day_detail,
            save_day_note,
            list_upcoming,
            start_focus,
            finish_focus,
            add_suggestion,
            choose_suggestion,
            simulate_scroll,
            update_limits,
            update_daily_exp_target,
            update_custom_blocked_domains,
            open_extension_folder,
            save_google_oauth_config,
            import_google_oauth_json,
            open_google_console_step,
            detect_downloads_google_json,
            apply_detected_google_json,
            complete_onboarding,
            reset_onboarding,
            export_local_backup,
            import_local_backup,
            sign_in_google,
            disconnect_google,
            trigger_sync
        ])
        .run(tauri::generate_context!())
        .expect("Gagal menjalankan Stay Pro Desktop");
}
