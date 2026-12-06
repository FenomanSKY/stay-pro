// [Diubah oleh Gemini - 2026-12-06] Klien Sinkronisasi Batch Supabase (Bring-Your-Own-Supabase, tanpa VPS)
use crate::db::Database;
use chrono::{Duration, Local, Utc};
use serde::{Deserialize, Serialize};
use serde_json::json;
use std::sync::{Arc, Mutex};

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SyncReport {
    pub ok: bool,
    pub pushed_buckets: usize,
    pub android_scroll_today: u32,
    pub message: String,
}

#[derive(Debug, Deserialize)]
struct AuthResponse {
    access_token: String,
    refresh_token: String,
    user: AuthUser,
}

#[derive(Debug, Deserialize)]
struct AuthUser {
    id: String,
}

#[derive(Debug, Deserialize)]
struct SummaryRow {
    android_scroll: i64,
}

pub async fn sign_in_supabase(
    db: Arc<Mutex<Database>>,
    supabase_url: String,
    anon_key: String,
    email: String,
    password: String,
) -> Result<String, String> {
    let base = supabase_url.trim().trim_end_matches('/').to_string();
    let key = anon_key.trim().to_string();
    let mail = email.trim().to_string();
    if base.is_empty() || key.is_empty() || mail.is_empty() || password.is_empty() {
        return Err("Lengkapi URL Supabase, Anon Key, email, dan password".to_string());
    }

    let client = reqwest::Client::builder()
        .timeout(std::time::Duration::from_secs(15))
        .build()
        .map_err(|e| format!("http client: {e}"))?;

    let resp = client
        .post(format!("{base}/auth/v1/token?grant_type=password"))
        .header("apikey", &key)
        .header("Content-Type", "application/json")
        .json(&json!({ "email": mail, "password": password }))
        .send()
        .await
        .map_err(|e| format!("Gagal terhubung ke Supabase: {e}"))?;

    if !resp.status().is_success() {
        let code = resp.status();
        return Err(format!("Login Supabase ditolak ({code}). Periksa email/password & Anon Key."));
    }

    let parsed: AuthResponse = resp
        .json()
        .await
        .map_err(|e| format!("Respons Auth Supabase tidak valid: {e}"))?;

    {
        let guard = db.lock().map_err(|_| "db lock".to_string())?;
        guard.set_setting("supabase_url", &base)?;
        guard.set_setting("supabase_anon_key", &key)?;
        guard.set_setting("supabase_email", &mail)?;
        guard.set_setting("supabase_access_token", &parsed.access_token)?;
        guard.set_setting("supabase_refresh_token", &parsed.refresh_token)?;
        guard.set_setting("supabase_user_id", &parsed.user.id)?;
    }

    Ok("Terhubung ke Supabase".to_string())
}

pub async fn sync_now(db: Arc<Mutex<Database>>) -> SyncReport {
    let creds = match db.lock() {
        Ok(guard) => guard.get_sync_credentials(),
        Err(_) => None,
    };

    let Some(creds) = creds else {
        return SyncReport {
            ok: false,
            pushed_buckets: 0,
            android_scroll_today: 0,
            message: "Mode lokal aktif (Supabase belum dihubungkan).".to_string(),
        };
    };

    let client = match reqwest::Client::builder()
        .timeout(std::time::Duration::from_secs(15))
        .build()
    {
        Ok(c) => c,
        Err(e) => {
            return SyncReport {
                ok: false,
                pushed_buckets: 0,
                android_scroll_today: 0,
                message: format!("HTTP client gagal: {e}"),
            }
        }
    };

    let base = creds.supabase_url.trim_end_matches('/');
    let auth_bearer = format!("Bearer {}", creds.access_token);

    // 1. Register/heartbeat Windows device
    let dev_resp = client
        .post(format!("{base}/rest/v1/devices?on_conflict=id"))
        .header("apikey", &creds.supabase_anon_key)
        .header("Authorization", &auth_bearer)
        .header("Prefer", "resolution=merge-duplicates")
        .json(&json!({
            "id": creds.device_id,
            "user_id": creds.user_id,
            "device_name": creds.device_name,
            "os_type": "windows",
            "app_version": "0.1.0",
            "last_seen_at": Utc::now().to_rfc3339()
        }))
        .send()
        .await;

    if let Err(e) = dev_resp {
        return SyncReport {
            ok: false,
            pushed_buckets: 0,
            android_scroll_today: 0,
            message: format!("Offline / tidak bisa menghubungi Supabase: {e}"),
        };
    }

    // 2. Push dirty scroll buckets via idempotent RPC upsert_scroll_bucket
    let dirty_buckets = match db.lock() {
        Ok(guard) => guard.get_dirty_buckets().unwrap_or_default(),
        Err(_) => Vec::new(),
    };

    let mut pushed = 0usize;
    for b in dirty_buckets {
        let r = client
            .post(format!("{base}/rest/v1/rpc/upsert_scroll_bucket"))
            .header("apikey", &creds.supabase_anon_key)
            .header("Authorization", &auth_bearer)
            .json(&json!({
                "p_device_id": creds.device_id,
                "p_platform": b.platform,
                "p_bucket_hour": b.bucket_hour,
                "p_scroll_count": b.scroll_count,
                "p_duration_sec": b.duration_sec
            }))
            .send()
            .await;

        if let Ok(resp) = r {
            if resp.status().is_success() {
                if let Ok(guard) = db.lock() {
                    let _ = guard.mark_bucket_synced(&b.platform, &b.bucket_hour);
                }
                pushed += 1;
            }
        }
    }

    // 3. Pull today's Android cross-device scroll summary
    let today_local = Local::now().date_naive();
    let start_utc = today_local
        .and_hms_opt(0, 0, 0)
        .unwrap()
        .and_local_timezone(Local)
        .earliest()
        .map(|d| d.with_timezone(&Utc))
        .unwrap_or_else(|| Utc::now() - Duration::hours(24));
    let end_utc = start_utc + Duration::hours(24);

    let mut android_today = 0u32;
    if let Ok(resp) = client
        .post(format!("{base}/rest/v1/rpc/get_scroll_summary"))
        .header("apikey", &creds.supabase_anon_key)
        .header("Authorization", &auth_bearer)
        .json(&json!({
            "p_start": start_utc.to_rfc3339(),
            "p_end": end_utc.to_rfc3339()
        }))
        .send()
        .await
    {
        if resp.status().is_success() {
            if let Ok(rows) = resp.json::<Vec<SummaryRow>>().await {
                if let Some(first) = rows.first() {
                    android_today = first.android_scroll.max(0) as u32;
                    if let Ok(guard) = db.lock() {
                        let _ = guard.set_remote_android_scroll_today(android_today);
                    }
                }
            }
        }
    }

    // 4. Push today's daily_scores snapshot
    let today_row = db.lock().ok().and_then(|g| g.today_score_row());
    let daily_limit = db.lock().map(|g| g.daily_scroll_limit()).unwrap_or(40);
    if let Some(row) = today_row {
        let _ = client
            .post(format!("{base}/rest/v1/daily_scores?on_conflict=user_id,score_date"))
            .header("apikey", &creds.supabase_anon_key)
            .header("Authorization", &auth_bearer)
            .header("Prefer", "resolution=merge-duplicates")
            .json(&json!({
                "user_id": creds.user_id,
                "score_date": row.score_date,
                "total_scroll": row.total_scroll,
                "android_scroll": row.android_scroll,
                "windows_scroll": row.windows_scroll,
                "daily_scroll_limit": daily_limit,
                "tasks_total": row.tasks_total,
                "tasks_completed": row.tasks_completed,
                "focus_sessions_completed": 0,
                "daily_exp_earned": row.daily_exp_earned,
                "daily_exp_target": row.daily_exp_target,
                "flame_level": row.flame_level,
                "streak_state": row.streak_state,
                "streak_count": row.streak_count,
                "frozen_days_consecutive": row.frozen_days,
                "mascot_state": row.mascot_state
            }))
            .send()
            .await;
    }

    if let Ok(guard) = db.lock() {
        let _ = guard.set_setting("last_sync_at", &Utc::now().to_rfc3339());
    }

    SyncReport {
        ok: true,
        pushed_buckets: pushed,
        android_scroll_today: android_today,
        message: format!("Sinkronisasi selesai ({pushed} bucket dikirim, Android hari ini: {android_today} scroll)."),
    }
}
