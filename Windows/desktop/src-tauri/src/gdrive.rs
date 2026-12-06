// [Diubah oleh Gemini - 2026-12-06] Sinkronisasi Google Drive appDataFolder (OAuth 2.0 PKCE + Merge Bebas Bentrok Android <-> Windows, 0 Server)
use crate::db::{
    Database, DeviceScrollSnapshot, SharedStateSnapshot, SyncNoteRecord, SyncSuggestionRecord,
    SyncTaskRecord, SyncXpRecord,
};
use chrono::{DateTime, Duration, Local, Utc};
use serde::{Deserialize, Serialize};
use std::collections::HashMap;
use std::sync::{Arc, Mutex};
use tokio::io::{AsyncReadExt, AsyncWriteExt};
use tokio::net::TcpListener;
use uuid::Uuid;

pub const GOOGLE_AUTH_ENDPOINT: &str = "https://accounts.google.com/o/oauth2/v2/auth";
pub const GOOGLE_TOKEN_ENDPOINT: &str = "https://oauth2.googleapis.com/token";
pub const GOOGLE_USERINFO_ENDPOINT: &str = "https://www.googleapis.com/oauth2/v2/userinfo";
pub const GOOGLE_DRIVE_FILES_ENDPOINT: &str = "https://www.googleapis.com/drive/v3/files";
pub const GOOGLE_DRIVE_UPLOAD_ENDPOINT: &str = "https://www.googleapis.com/upload/drive/v3/files";

pub const GOOGLE_OAUTH_SCOPES: &str =
    "https://www.googleapis.com/auth/drive.appdata https://www.googleapis.com/auth/userinfo.email https://www.googleapis.com/auth/userinfo.profile";

pub const SHARED_STATE_FILENAME: &str = "staypro-shared-state.json";
pub const DEVICE_FILE_PREFIX: &str = "staypro-device-";

/// Opsional: Client ID bawaan saat developer merilis binary resmi lewat env build-time.
pub fn embedded_google_client_id() -> Option<&'static str> {
    option_env!("STAYPRO_GOOGLE_CLIENT_ID").filter(|s| !s.trim().is_empty())
}

pub fn embedded_google_client_secret() -> Option<&'static str> {
    option_env!("STAYPRO_GOOGLE_CLIENT_SECRET").filter(|s| !s.trim().is_empty())
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SyncReport {
    pub ok: bool,
    pub pushed_buckets: usize,
    pub android_scroll_today: u32,
    pub message: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct GoogleAuthResult {
    pub email: String,
    pub name: String,
    pub message: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct CloudFileInfo {
    pub name: String,
    pub size_bytes: u64,
    pub modified_time: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct DetectedGoogleJson {
    pub filename: String,
    pub file_path: String,
    pub client_id_preview: String,
}

#[derive(Debug, Deserialize)]
struct GoogleTokenResponse {
    access_token: String,
    #[serde(default)]
    refresh_token: Option<String>,
    #[serde(default = "default_expires_in")]
    expires_in: i64,
}

fn default_expires_in() -> i64 {
    3600
}

#[derive(Debug, Deserialize)]
struct GoogleUserInfo {
    email: String,
    #[serde(default)]
    name: String,
}

#[derive(Debug, Deserialize)]
struct DriveFileList {
    #[serde(default)]
    files: Vec<DriveFileMeta>,
}

#[derive(Debug, Clone, Deserialize)]
struct DriveFileMeta {
    id: String,
    name: String,
    #[serde(default)]
    size: Option<String>,
    #[serde(default, rename = "modifiedTime")]
    modified_time: Option<String>,
}

// ============================================================================
// 1. PURE-RUST FIPS 180-4 SHA-256 + BASE64URL (RFC 7636 PKCE S256)
// ============================================================================
pub fn sha256(data: &[u8]) -> [u8; 32] {
    const K: [u32; 64] = [
        0x428a2f98, 0x71374491, 0xb5c0fbcf, 0xe9b5dba5, 0x3956c25b, 0x59f111f1, 0x923f82a4,
        0xab1c5ed5, 0xd807aa98, 0x12835b01, 0x243185be, 0x550c7dc3, 0x72be5d74, 0x80deb1fe,
        0x9bdc06a7, 0xc19bf174, 0xe49b69c1, 0xefbe4786, 0x0fc19dc6, 0x240ca1cc, 0x2de92c6f,
        0x4a7484aa, 0x5cb0a9dc, 0x76f988da, 0x983e5152, 0xa831c66d, 0xb00327c8, 0xbf597fc7,
        0xc6e00bf3, 0xd5a79147, 0x06ca6351, 0x14292967, 0x27b70a85, 0x2e1b2138, 0x4d2c6dfc,
        0x53380d13, 0x650a7354, 0x766a0abb, 0x81c2c92e, 0x92722c85, 0xa2bfe8a1, 0xa81a664b,
        0xc24b8b70, 0xc76c51a3, 0xd192e819, 0xd6990624, 0xf40e3585, 0x106aa070, 0x19a4c116,
        0x1e376c08, 0x2748774c, 0x34b0bcb5, 0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
        0x748f82ee, 0x78a5636f, 0x84c87814, 0x8cc70208, 0x90befffa, 0xa4506ceb, 0xbef9a3f7,
        0xc67178f2,
    ];

    let mut h: [u32; 8] = [
        0x6a09e667, 0xbb67ae85, 0x3c6ef372, 0xa54ff53a, 0x510e527f, 0x9b05688c, 0x1f83d9ab,
        0x5be0cd19,
    ];

    let bit_len = (data.len() as u64) * 8;
    let mut padded = data.to_vec();
    padded.push(0x80);
    while (padded.len() % 64) != 56 {
        padded.push(0);
    }
    padded.extend_from_slice(&bit_len.to_be_bytes());

    for chunk in padded.as_chunks::<64>().0 {
        let mut w = [0u32; 64];
        for i in 0..16 {
            w[i] = u32::from_be_bytes([
                chunk[i * 4],
                chunk[i * 4 + 1],
                chunk[i * 4 + 2],
                chunk[i * 4 + 3],
            ]);
        }
        for i in 16..64 {
            let s0 = w[i - 15].rotate_right(7) ^ w[i - 15].rotate_right(18) ^ (w[i - 15] >> 3);
            let s1 = w[i - 2].rotate_right(17) ^ w[i - 2].rotate_right(19) ^ (w[i - 2] >> 10);
            w[i] = w[i - 16]
                .wrapping_add(s0)
                .wrapping_add(w[i - 7])
                .wrapping_add(s1);
        }

        let [mut a, mut b, mut c, mut d, mut e, mut f, mut g, mut hh] = h;
        for i in 0..64 {
            let s1 = e.rotate_right(6) ^ e.rotate_right(11) ^ e.rotate_right(25);
            let ch = (e & f) ^ ((!e) & g);
            let t1 = hh
                .wrapping_add(s1)
                .wrapping_add(ch)
                .wrapping_add(K[i])
                .wrapping_add(w[i]);
            let s0 = a.rotate_right(2) ^ a.rotate_right(13) ^ a.rotate_right(22);
            let maj = (a & b) ^ (a & c) ^ (b & c);
            let t2 = s0.wrapping_add(maj);

            hh = g;
            g = f;
            f = e;
            e = d.wrapping_add(t1);
            d = c;
            c = b;
            b = a;
            a = t1.wrapping_add(t2);
        }

        h[0] = h[0].wrapping_add(a);
        h[1] = h[1].wrapping_add(b);
        h[2] = h[2].wrapping_add(c);
        h[3] = h[3].wrapping_add(d);
        h[4] = h[4].wrapping_add(e);
        h[5] = h[5].wrapping_add(f);
        h[6] = h[6].wrapping_add(g);
        h[7] = h[7].wrapping_add(hh);
    }

    let mut out = [0u8; 32];
    for (i, word) in h.iter().enumerate() {
        out[i * 4..i * 4 + 4].copy_from_slice(&word.to_be_bytes());
    }
    out
}

pub fn base64url_encode(input: &[u8]) -> String {
    const TABLE: &[u8; 64] = b"ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";
    let mut out = String::with_capacity((input.len() * 4).div_ceil(3));
    let mut i = 0;
    while i + 3 <= input.len() {
        let n = ((input[i] as u32) << 16) | ((input[i + 1] as u32) << 8) | (input[i + 2] as u32);
        out.push(TABLE[((n >> 18) & 0x3f) as usize] as char);
        out.push(TABLE[((n >> 12) & 0x3f) as usize] as char);
        out.push(TABLE[((n >> 6) & 0x3f) as usize] as char);
        out.push(TABLE[(n & 0x3f) as usize] as char);
        i += 3;
    }
    let rem = input.len() - i;
    if rem == 1 {
        let n = (input[i] as u32) << 16;
        out.push(TABLE[((n >> 18) & 0x3f) as usize] as char);
        out.push(TABLE[((n >> 12) & 0x3f) as usize] as char);
    } else if rem == 2 {
        let n = ((input[i] as u32) << 16) | ((input[i + 1] as u32) << 8);
        out.push(TABLE[((n >> 18) & 0x3f) as usize] as char);
        out.push(TABLE[((n >> 12) & 0x3f) as usize] as char);
        out.push(TABLE[((n >> 6) & 0x3f) as usize] as char);
    }
    out
}

pub fn pkce_code_challenge(verifier: &str) -> String {
    base64url_encode(&sha256(verifier.as_bytes()))
}

fn generate_pkce_verifier() -> String {
    format!(
        "{}{}{}",
        Uuid::new_v4().simple(),
        Uuid::new_v4().simple(),
        Uuid::new_v4().simple()
    )
}

pub fn url_encode(raw: &str) -> String {
    let mut out = String::with_capacity(raw.len() + 16);
    for b in raw.bytes() {
        if b.is_ascii_alphanumeric() || matches!(b, b'-' | b'_' | b'.' | b'~') {
            out.push(b as char);
        } else {
            out.push_str(&format!("%{b:02X}"));
        }
    }
    out
}

pub fn url_decode(raw: &str) -> String {
    let bytes = raw.as_bytes();
    let mut out = Vec::with_capacity(bytes.len());
    let mut i = 0;
    while i < bytes.len() {
        if bytes[i] == b'+' {
            out.push(b' ');
            i += 1;
        } else if bytes[i] == b'%' && i + 2 < bytes.len() {
            if let Ok(hex) = std::str::from_utf8(&bytes[i + 1..i + 3]) {
                if let Ok(val) = u8::from_str_radix(hex, 16) {
                    out.push(val);
                    i += 3;
                    continue;
                }
            }
            out.push(bytes[i]);
            i += 1;
        } else {
            out.push(bytes[i]);
            i += 1;
        }
    }
    String::from_utf8_lossy(&out).to_string()
}

fn parse_query_params(target: &str) -> HashMap<String, String> {
    let mut map = HashMap::new();
    let Some((_, query)) = target.split_once('?') else {
        return map;
    };
    for pair in query.split('&') {
        if pair.is_empty() {
            continue;
        }
        if let Some((k, v)) = pair.split_once('=') {
            map.insert(url_decode(k), url_decode(v));
        }
    }
    map
}

/// Membaca berkas `client_secret_*.json` dari Google Cloud Console (tipe `installed` maupun `web`).
pub fn parse_google_client_json(raw_json: &str) -> Result<(String, String), String> {
    let v: serde_json::Value =
        serde_json::from_str(raw_json).map_err(|e| format!("JSON Google OAuth tidak valid: {e}"))?;
    let node = v.get("installed").or_else(|| v.get("web")).unwrap_or(&v);
    let client_id = node
        .get("client_id")
        .and_then(|s| s.as_str())
        .map(str::trim)
        .filter(|s| !s.is_empty())
        .ok_or_else(|| "Field client_id tidak ditemukan pada berkas JSON Google".to_string())?;
    let client_secret = node
        .get("client_secret")
        .and_then(|s| s.as_str())
        .map(str::trim)
        .unwrap_or("")
        .to_string();
    Ok((client_id.to_string(), client_secret))
}

// ============================================================================
// 2. MERGE DETERMINISTIK ANTAR PERANGKAT (BEBAS BENTROK ANDROID <-> WINDOWS)
// ============================================================================
pub fn merge_shared_state(
    local: &SharedStateSnapshot,
    remote: &SharedStateSnapshot,
) -> SharedStateSnapshot {
    // 1. Settings: latest settings_updated_at wins
    let (daily_scroll_limit, daily_exp_target, settings_updated_at) =
        if remote.settings_updated_at > local.settings_updated_at {
            (
                remote.daily_scroll_limit,
                remote.daily_exp_target,
                remote.settings_updated_at.clone(),
            )
        } else {
            (
                local.daily_scroll_limit,
                local.daily_exp_target,
                local.settings_updated_at.clone(),
            )
        };

    // 2. Tasks: union by id, latest updated_at wins (supports completion + soft delete)
    let mut task_map: HashMap<String, SyncTaskRecord> = HashMap::new();
    for t in &local.tasks {
        task_map.insert(t.id.clone(), t.clone());
    }
    for t in &remote.tasks {
        match task_map.get(&t.id) {
            Some(existing) if existing.updated_at >= t.updated_at => {}
            _ => {
                task_map.insert(t.id.clone(), t.clone());
            }
        }
    }
    let mut tasks: Vec<SyncTaskRecord> = task_map.into_values().collect();
    tasks.sort_by(|a, b| a.scheduled_date.cmp(&b.scheduled_date).then_with(|| a.id.cmp(&b.id)));

    // 3. Daily notes: union by note_date, latest updated_at wins
    let mut note_map: HashMap<String, SyncNoteRecord> = HashMap::new();
    for n in &local.daily_notes {
        note_map.insert(n.note_date.clone(), n.clone());
    }
    for n in &remote.daily_notes {
        match note_map.get(&n.note_date) {
            Some(existing) if existing.updated_at >= n.updated_at => {}
            _ => {
                note_map.insert(n.note_date.clone(), n.clone());
            }
        }
    }
    let mut daily_notes: Vec<SyncNoteRecord> = note_map.into_values().collect();
    daily_notes.sort_by(|a, b| a.note_date.cmp(&b.note_date));

    // 4. Activity suggestions: dedupe by normalized (title, category) to prevent starter duplication across OS
    let mut sug_map: HashMap<String, SyncSuggestionRecord> = HashMap::new();
    for s in local.activity_suggestions.iter().chain(remote.activity_suggestions.iter()) {
        let key = format!(
            "{}|{}",
            s.title.trim().to_ascii_lowercase(),
            s.category.trim().to_ascii_lowercase()
        );
        match sug_map.get_mut(&key) {
            Some(existing) => {
                existing.times_chosen = existing.times_chosen.max(s.times_chosen);
                existing.exp_reward = existing.exp_reward.max(s.exp_reward);
            }
            None => {
                sug_map.insert(key, s.clone());
            }
        }
    }
    let mut activity_suggestions: Vec<SyncSuggestionRecord> = sug_map.into_values().collect();
    activity_suggestions.sort_by(|a, b| a.title.cmp(&b.title));

    // 5. XP Ledger: union by id; prune task XP entries whose merged task is unchecked or deleted (anti-exploit)
    let valid_completed_tasks: HashMap<&str, bool> = tasks
        .iter()
        .map(|t| (t.id.as_str(), t.is_completed && t.deleted_at.is_none()))
        .collect();

    let mut xp_map: HashMap<String, SyncXpRecord> = HashMap::new();
    for x in local.xp_ledger.iter().chain(remote.xp_ledger.iter()) {
        if x.source_type == "task" {
            if let Some(&is_valid) = valid_completed_tasks.get(x.source_id.as_str()) {
                if !is_valid {
                    continue;
                }
            }
        }
        xp_map.entry(x.id.clone()).or_insert_with(|| x.clone());
    }
    let mut xp_ledger: Vec<SyncXpRecord> = xp_map.into_values().collect();
    xp_ledger.sort_by(|a, b| a.created_at.cmp(&b.created_at).then_with(|| a.id.cmp(&b.id)));

    SharedStateSnapshot {
        schema_version: 1,
        updated_at: Utc::now().to_rfc3339(),
        daily_scroll_limit,
        daily_exp_target,
        settings_updated_at,
        tasks,
        daily_notes,
        activity_suggestions,
        xp_ledger,
    }
}

/// Menghitung total scroll Android hari ini (zona waktu lokal) dari seluruh snapshot perangkat Android di Drive.
pub fn sum_android_scroll_today(snapshots: &[DeviceScrollSnapshot]) -> u32 {
    let today_local = Local::now().date_naive();
    let start_utc = today_local
        .and_hms_opt(0, 0, 0)
        .unwrap()
        .and_local_timezone(Local)
        .earliest()
        .map(|d| d.with_timezone(&Utc))
        .unwrap_or_else(|| Utc::now() - Duration::hours(24));
    let end_utc = start_utc + Duration::hours(24);
    let start_str = start_utc.format("%Y-%m-%dT%H:00:00Z").to_string();
    let end_str = end_utc.format("%Y-%m-%dT%H:00:00Z").to_string();

    let mut total = 0u32;
    for snap in snapshots {
        if snap.os_type.eq_ignore_ascii_case("android") {
            for b in &snap.buckets {
                if b.bucket_hour >= start_str && b.bucket_hour < end_str {
                    total += b.scroll_count;
                }
            }
        }
    }
    total
}

// ============================================================================
// 3. GOOGLE OAUTH 2.0 LOOPBACK LOGIN (1-KLIK MASUK DENGAN GOOGLE)
// ============================================================================
fn open_system_browser(url: &str) -> Result<(), String> {
    #[cfg(target_os = "windows")]
    {
        std::process::Command::new("rundll32")
            .args(["url.dll,FileProtocolHandler", url])
            .spawn()
            .map_err(|e| format!("Gagal membuka browser sistem: {e}"))?;
        Ok(())
    }
    #[cfg(not(target_os = "windows"))]
    {
        let _ = url;
        Err("Pembukaan browser hanya dikonfigurasi untuk Windows".to_string())
    }
}

/// Membuka halaman Google Cloud Console yang tepat (allowlist ketat) agar user tidak perlu mencari menu.
pub fn open_google_console_step(step: &str) -> Result<(), String> {
    let url = match step {
        "project" => "https://console.cloud.google.com/projectcreate",
        "drive_api" => "https://console.cloud.google.com/apis/library/drive.googleapis.com",
        "auth_setup" => "https://console.cloud.google.com/auth/overview",
        "audience" => "https://console.cloud.google.com/auth/audience",
        "scopes" => "https://console.cloud.google.com/auth/scopes",
        "create_client" => "https://console.cloud.google.com/auth/clients/create",
        _ => return Err("Langkah panduan Google Cloud tidak dikenal".to_string()),
    };
    open_system_browser(url)
}

fn downloads_dir() -> Option<std::path::PathBuf> {
    std::env::var_os("USERPROFILE")
        .map(std::path::PathBuf::from)
        .map(|p| p.join("Downloads"))
}

pub fn detect_google_json_in_dir(dir: &std::path::Path) -> Option<DetectedGoogleJson> {
    let entries = std::fs::read_dir(dir).ok()?;
    let mut candidates: Vec<(std::time::SystemTime, std::path::PathBuf)> = Vec::new();
    for entry in entries.flatten() {
        let path = entry.path();
        if !path.is_file() {
            continue;
        }
        let Some(name) = path.file_name().and_then(|s| s.to_str()) else {
            continue;
        };
        let lower = name.to_ascii_lowercase();
        if lower.starts_with("client_secret") && lower.ends_with(".json") {
            let mtime = entry
                .metadata()
                .and_then(|m| m.modified())
                .unwrap_or(std::time::SystemTime::UNIX_EPOCH);
            candidates.push((mtime, path));
        }
    }
    candidates.sort_by_key(|a| std::cmp::Reverse(a.0));

    for (_, path) in candidates {
        if let Ok(raw) = std::fs::read_to_string(&path) {
            if let Ok((cid, _)) = parse_google_client_json(&raw) {
                let filename = path
                    .file_name()
                    .and_then(|s| s.to_str())
                    .unwrap_or("client_secret.json")
                    .to_string();
                let preview = if cid.len() > 26 {
                    format!("{}…{}", &cid[..12], &cid[cid.len() - 12..])
                } else {
                    cid
                };
                return Some(DetectedGoogleJson {
                    filename,
                    file_path: path.to_string_lossy().to_string(),
                    client_id_preview: preview,
                });
            }
        }
    }
    None
}

pub fn detect_downloads_google_json() -> Option<DetectedGoogleJson> {
    let dir = downloads_dir()?;
    detect_google_json_in_dir(&dir)
}

pub fn apply_detected_google_json(db: &Database, file_path: &str) -> Result<String, String> {
    let dl_dir = downloads_dir().ok_or_else(|| "Folder Downloads tidak ditemukan".to_string())?;
    let canon_dir = std::fs::canonicalize(&dl_dir).map_err(|e| format!("Downloads: {e}"))?;
    let canon_file = std::fs::canonicalize(file_path)
        .map_err(|e| format!("Berkas client_secret.json tidak ditemukan: {e}"))?;
    if !canon_file.starts_with(&canon_dir) {
        return Err("Hanya berkas JSON dari folder Downloads yang diizinkan.".to_string());
    }
    let raw = std::fs::read_to_string(&canon_file)
        .map_err(|e| format!("Gagal membaca berkas JSON: {e}"))?;
    let (cid, csec) = parse_google_client_json(&raw)?;
    db.set_setting("gdrive_client_id", &cid)?;
    db.set_setting("gdrive_client_secret", &csec)?;
    Ok(cid)
}

fn resolve_client_creds(db: &Arc<Mutex<Database>>) -> Result<(String, String), String> {
    let (saved_id, saved_secret) = {
        let guard = db.lock().map_err(|_| "db lock".to_string())?;
        (
            guard.get_setting("gdrive_client_id").trim().to_string(),
            guard.get_setting("gdrive_client_secret").trim().to_string(),
        )
    };
    let cid = if !saved_id.is_empty() {
        saved_id
    } else if let Some(emb) = embedded_google_client_id() {
        emb.to_string()
    } else {
        return Err(
            "Google OAuth Client ID belum diatur. Buka bagian 'Konfigurasi Google OAuth' di bawah, impor file client_secret.json (tipe Desktop App) dari Google Cloud Console, lalu klik Masuk dengan Google.".to_string(),
        );
    };
    let csec = if !saved_secret.is_empty() {
        saved_secret
    } else {
        embedded_google_client_secret().unwrap_or("").to_string()
    };
    Ok((cid, csec))
}

pub async fn sign_in_google(db: Arc<Mutex<Database>>) -> Result<GoogleAuthResult, String> {
    let (client_id, client_secret) = resolve_client_creds(&db)?;

    // 1. Bind ephemeral loopback port for Google Desktop OAuth callback
    let listener = TcpListener::bind("127.0.0.1:0")
        .await
        .map_err(|e| format!("Gagal menyiapkan port lokal OAuth: {e}"))?;
    let port = listener
        .local_addr()
        .map_err(|e| format!("local_addr: {e}"))?
        .port();
    let redirect_uri = format!("http://127.0.0.1:{port}/oauth2/callback");

    let verifier = generate_pkce_verifier();
    let challenge = pkce_code_challenge(&verifier);
    let state_token = Uuid::new_v4().simple().to_string();

    let auth_url = format!(
        "{GOOGLE_AUTH_ENDPOINT}?client_id={}&redirect_uri={}&response_type=code&scope={}&access_type=offline&prompt=consent&code_challenge={}&code_challenge_method=S256&state={}",
        url_encode(&client_id),
        url_encode(&redirect_uri),
        url_encode(GOOGLE_OAUTH_SCOPES),
        url_encode(&challenge),
        url_encode(&state_token),
    );

    open_system_browser(&auth_url)?;

    // 2. Wait up to 3 minutes for browser redirect callback
    let (mut socket, _) = tokio::time::timeout(
        std::time::Duration::from_secs(180),
        listener.accept(),
    )
    .await
    .map_err(|_| "Waktu tunggu login Google habis (3 menit). Silakan coba lagi.".to_string())?
    .map_err(|e| format!("Gagal menerima callback OAuth: {e}"))?;

    let mut buf = [0u8; 8192];
    let n = socket.read(&mut buf).await.unwrap_or(0);
    let req_str = String::from_utf8_lossy(&buf[..n]);
    let target = req_str
        .lines()
        .next()
        .and_then(|line| line.split_whitespace().nth(1))
        .unwrap_or("/");
    let params = parse_query_params(target);

    if let Some(err) = params.get("error") {
        let html = "<!doctype html><meta charset=utf-8><body style=\"font-family:Segoe UI,sans-serif;background:#0e0f11;color:#f3f4f6;display:grid;place-items:center;height:100vh;margin:0\"><div style=\"text-align:center\"><h2>Login Google dibatalkan</h2><p>Anda dapat menutup tab ini dan kembali ke Stay Pro.</p></div></body>";
        let resp = format!(
            "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: {}\r\nConnection: close\r\n\r\n{}",
            html.len(),
            html
        );
        let _ = socket.write_all(resp.as_bytes()).await;
        return Err(format!("Login Google dibatalkan atau ditolak ({err})."));
    }

    if params.get("state").map(String::as_str) != Some(state_token.as_str()) {
        return Err("Verifikasi keamanan state OAuth tidak cocok.".to_string());
    }
    let code = params
        .get("code")
        .cloned()
        .ok_or_else(|| "Kode otorisasi Google tidak ditemukan pada callback.".to_string())?;

    let ok_html = "<!doctype html><meta charset=utf-8><body style=\"font-family:Segoe UI,sans-serif;background:#0e0f11;color:#f3f4f6;display:grid;place-items:center;height:100vh;margin:0\"><div style=\"text-align:center;max-width:420px;padding:28px;border:1px solid rgba(255,255,255,0.12);border-radius:14px;background:#141518\"><h2 style=\"margin:0 0 8px\">Berhasil terhubung ke Stay Pro</h2><p style=\"color:#a1a7b3;margin:0\">Akun Google Drive Anda aktif untuk sinkronisasi. Tab browser ini boleh ditutup.</p></div></body>";
    let ok_resp = format!(
        "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: {}\r\nConnection: close\r\n\r\n{}",
        ok_html.len(),
        ok_html
    );
    let _ = socket.write_all(ok_resp.as_bytes()).await;
    drop(socket);

    // 3. Exchange authorization code + PKCE verifier for access & refresh token
    let client = reqwest::Client::builder()
        .timeout(std::time::Duration::from_secs(20))
        .build()
        .map_err(|e| format!("http client: {e}"))?;

    let mut body = format!(
        "client_id={}&code={}&code_verifier={}&grant_type=authorization_code&redirect_uri={}",
        url_encode(&client_id),
        url_encode(&code),
        url_encode(&verifier),
        url_encode(&redirect_uri),
    );
    if !client_secret.is_empty() {
        body.push_str(&format!("&client_secret={}", url_encode(&client_secret)));
    }

    let token_resp = client
        .post(GOOGLE_TOKEN_ENDPOINT)
        .header("Content-Type", "application/x-www-form-urlencoded")
        .body(body)
        .send()
        .await
        .map_err(|e| format!("Gagal menukar token Google: {e}"))?;

    if !token_resp.status().is_success() {
        let code_status = token_resp.status();
        let detail = token_resp.text().await.unwrap_or_default();
        return Err(format!("Pertukaran token Google ditolak ({code_status}): {detail}"));
    }

    let parsed: GoogleTokenResponse = token_resp
        .json()
        .await
        .map_err(|e| format!("Respons token Google tidak valid: {e}"))?;

    let expiry = (Utc::now() + Duration::seconds((parsed.expires_in - 60).max(60))).to_rfc3339();

    // 4. Fetch basic Google profile (email & name)
    let user_info: GoogleUserInfo = client
        .get(GOOGLE_USERINFO_ENDPOINT)
        .header("Authorization", format!("Bearer {}", parsed.access_token))
        .send()
        .await
        .map_err(|e| format!("Gagal mengambil profil akun Google: {e}"))?
        .json()
        .await
        .map_err(|e| format!("Profil akun Google tidak valid: {e}"))?;

    // 5. Persist tokens securely in local SQLite
    {
        let guard = db.lock().map_err(|_| "db lock".to_string())?;
        guard.set_setting("gdrive_access_token", &parsed.access_token)?;
        if let Some(ref rt) = parsed.refresh_token {
            if !rt.is_empty() {
                guard.set_setting("gdrive_refresh_token", rt)?;
            }
        }
        guard.set_setting("gdrive_token_expiry", &expiry)?;
        guard.set_setting("gdrive_email", &user_info.email)?;
        guard.set_setting("gdrive_name", &user_info.name)?;
        guard.set_setting("gdrive_connected_at", &Utc::now().to_rfc3339())?;
    }

    // 6. Run initial sync immediately after login
    let report = sync_now(Arc::clone(&db)).await;

    Ok(GoogleAuthResult {
        email: user_info.email.clone(),
        name: user_info.name,
        message: if report.ok {
            format!("Terhubung sebagai {} · {}", user_info.email, report.message)
        } else {
            format!("Terhubung sebagai {}", user_info.email)
        },
    })
}

async fn ensure_fresh_access_token(
    db: &Arc<Mutex<Database>>,
    client: &reqwest::Client,
) -> Result<Option<String>, String> {
    let (access, refresh, expiry_str) = {
        let guard = db.lock().map_err(|_| "db lock".to_string())?;
        (
            guard.get_setting("gdrive_access_token"),
            guard.get_setting("gdrive_refresh_token"),
            guard.get_setting("gdrive_token_expiry"),
        )
    };

    if access.is_empty() && refresh.is_empty() {
        return Ok(None);
    }

    let still_valid = !access.is_empty()
        && DateTime::parse_from_rfc3339(&expiry_str)
            .map(|dt| dt.with_timezone(&Utc) > Utc::now() + Duration::seconds(60))
            .unwrap_or(false);

    if still_valid {
        return Ok(Some(access));
    }

    if refresh.is_empty() {
        return Err("Sesi Google berakhir. Silakan klik Masuk dengan Google lagi.".to_string());
    }

    let (client_id, client_secret) = resolve_client_creds(db)?;
    let mut body = format!(
        "client_id={}&refresh_token={}&grant_type=refresh_token",
        url_encode(&client_id),
        url_encode(&refresh),
    );
    if !client_secret.is_empty() {
        body.push_str(&format!("&client_secret={}", url_encode(&client_secret)));
    }

    let resp = client
        .post(GOOGLE_TOKEN_ENDPOINT)
        .header("Content-Type", "application/x-www-form-urlencoded")
        .body(body)
        .send()
        .await
        .map_err(|e| format!("Gagal menyegarkan token Google: {e}"))?;

    if !resp.status().is_success() {
        return Err("Refresh token Google ditolak. Silakan login ulang dengan Google.".to_string());
    }

    let parsed: GoogleTokenResponse = resp
        .json()
        .await
        .map_err(|e| format!("Respons refresh token tidak valid: {e}"))?;
    let next_expiry = (Utc::now() + Duration::seconds((parsed.expires_in - 60).max(60))).to_rfc3339();

    {
        let guard = db.lock().map_err(|_| "db lock".to_string())?;
        guard.set_setting("gdrive_access_token", &parsed.access_token)?;
        guard.set_setting("gdrive_token_expiry", &next_expiry)?;
    }

    Ok(Some(parsed.access_token))
}

// ============================================================================
// 4. GOOGLE DRIVE V3 APPDATAFOLDER CLIENT & FULL SYNC CYCLE
// ============================================================================
async fn list_appdata_files(
    client: &reqwest::Client,
    token: &str,
) -> Result<Vec<DriveFileMeta>, String> {
    let url = format!(
        "{GOOGLE_DRIVE_FILES_ENDPOINT}?spaces=appDataFolder&fields=files(id,name,size,modifiedTime)&pageSize=100"
    );
    let resp = client
        .get(url)
        .header("Authorization", format!("Bearer {token}"))
        .send()
        .await
        .map_err(|e| format!("Gagal membaca daftar appDataFolder: {e}"))?;

    if !resp.status().is_success() {
        let code = resp.status();
        return Err(format!("Google Drive menolak akses appDataFolder ({code})"));
    }

    let list: DriveFileList = resp
        .json()
        .await
        .map_err(|e| format!("Respons daftar file Drive tidak valid: {e}"))?;
    Ok(list.files)
}

async fn download_drive_file_text(
    client: &reqwest::Client,
    token: &str,
    file_id: &str,
) -> Result<String, String> {
    let url = format!("{GOOGLE_DRIVE_FILES_ENDPOINT}/{file_id}?alt=media");
    let resp = client
        .get(url)
        .header("Authorization", format!("Bearer {token}"))
        .send()
        .await
        .map_err(|e| format!("Gagal mengunduh file Drive: {e}"))?;
    if !resp.status().is_success() {
        return Err(format!("Gagal mengunduh file Drive ({})", resp.status()));
    }
    resp.text()
        .await
        .map_err(|e| format!("Gagal membaca isi file Drive: {e}"))
}

async fn upsert_appdata_json(
    client: &reqwest::Client,
    token: &str,
    existing_id: Option<&str>,
    file_name: &str,
    json_payload: &str,
) -> Result<(), String> {
    if let Some(file_id) = existing_id {
        let url = format!("{GOOGLE_DRIVE_UPLOAD_ENDPOINT}/{file_id}?uploadType=media");
        let resp = client
            .patch(url)
            .header("Authorization", format!("Bearer {token}"))
            .header("Content-Type", "application/json; charset=utf-8")
            .body(json_payload.to_string())
            .send()
            .await
            .map_err(|e| format!("Gagal memperbarui {file_name}: {e}"))?;
        if !resp.status().is_success() {
            return Err(format!("Drive gagal update {file_name} ({})", resp.status()));
        }
        return Ok(());
    }

    let boundary = format!("staypro_bound_{}", Uuid::new_v4().simple());
    let metadata = serde_json::json!({
        "name": file_name,
        "parents": ["appDataFolder"]
    })
    .to_string();
    let body = format!(
        "--{boundary}\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n{metadata}\r\n--{boundary}\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n{json_payload}\r\n--{boundary}--"
    );

    let url = format!("{GOOGLE_DRIVE_UPLOAD_ENDPOINT}?uploadType=multipart");
    let resp = client
        .post(url)
        .header("Authorization", format!("Bearer {token}"))
        .header(
            "Content-Type",
            format!("multipart/related; boundary={boundary}"),
        )
        .body(body)
        .send()
        .await
        .map_err(|e| format!("Gagal membuat {file_name} di Drive: {e}"))?;

    if !resp.status().is_success() {
        return Err(format!("Drive gagal membuat {file_name} ({})", resp.status()));
    }
    Ok(())
}

pub async fn sync_now(db: Arc<Mutex<Database>>) -> SyncReport {
    let client = match reqwest::Client::builder()
        .timeout(std::time::Duration::from_secs(20))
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

    let token = match ensure_fresh_access_token(&db, &client).await {
        Ok(Some(t)) => t,
        Ok(None) => {
            return SyncReport {
                ok: false,
                pushed_buckets: 0,
                android_scroll_today: 0,
                message: "Mode lokal aktif (belum login Google Drive).".to_string(),
            }
        }
        Err(e) => {
            return SyncReport {
                ok: false,
                pushed_buckets: 0,
                android_scroll_today: 0,
                message: e,
            }
        }
    };

    let files = match list_appdata_files(&client, &token).await {
        Ok(f) => f,
        Err(e) => {
            return SyncReport {
                ok: false,
                pushed_buckets: 0,
                android_scroll_today: 0,
                message: e,
            }
        }
    };

    let file_map: HashMap<&str, &str> = files
        .iter()
        .map(|f| (f.name.as_str(), f.id.as_str()))
        .collect();

    // 1. Export local Windows scroll snapshot & upload `staypro-device-<id>.json`
    let (device_snap, local_shared) = match db.lock() {
        Ok(guard) => {
            let dev = guard.export_device_scroll_snapshot();
            let shared = guard.export_shared_state();
            match (dev, shared) {
                (Ok(d), Ok(s)) => (d, s),
                (Err(e), _) | (_, Err(e)) => {
                    return SyncReport {
                        ok: false,
                        pushed_buckets: 0,
                        android_scroll_today: 0,
                        message: format!("Gagal ekspor data lokal: {e}"),
                    }
                }
            }
        }
        Err(_) => {
            return SyncReport {
                ok: false,
                pushed_buckets: 0,
                android_scroll_today: 0,
                message: "Database lokal sibuk".to_string(),
            }
        }
    };

    let my_device_filename = format!("{DEVICE_FILE_PREFIX}{}.json", device_snap.device_id);
    let pushed_buckets = device_snap.buckets.len();
    if let Ok(json_str) = serde_json::to_string(&device_snap) {
        if let Err(e) = upsert_appdata_json(
            &client,
            &token,
            file_map.get(my_device_filename.as_str()).copied(),
            &my_device_filename,
            &json_str,
        )
        .await
        {
            return SyncReport {
                ok: false,
                pushed_buckets: 0,
                android_scroll_today: 0,
                message: e,
            };
        }
    }

    // 2. Download & merge `staypro-shared-state.json`
    let merged_shared = if let Some(&shared_id) = file_map.get(SHARED_STATE_FILENAME) {
        match download_drive_file_text(&client, &token, shared_id).await {
            Ok(text) => match serde_json::from_str::<SharedStateSnapshot>(&text) {
                Ok(remote_shared) => merge_shared_state(&local_shared, &remote_shared),
                Err(_) => local_shared.clone(),
            },
            Err(_) => local_shared.clone(),
        }
    } else {
        local_shared.clone()
    };

    if let Ok(guard) = db.lock() {
        let _ = guard.apply_merged_shared_state(&merged_shared);
    }

    if let Ok(merged_json) = serde_json::to_string(&merged_shared) {
        let _ = upsert_appdata_json(
            &client,
            &token,
            file_map.get(SHARED_STATE_FILENAME).copied(),
            SHARED_STATE_FILENAME,
            &merged_json,
        )
        .await;
    }

    // 3. Download other device files (`staypro-device-*.json`) to aggregate today's Android scroll & device list
    let mut other_snaps = Vec::new();
    let mut synced_devices = vec![format!("{} (Windows)", device_snap.device_name)];
    for f in &files {
        if f.name.starts_with(DEVICE_FILE_PREFIX) && f.name != my_device_filename {
            if let Ok(text) = download_drive_file_text(&client, &token, &f.id).await {
                if let Ok(snap) = serde_json::from_str::<DeviceScrollSnapshot>(&text) {
                    let os_label = if snap.os_type.eq_ignore_ascii_case("android") {
                        "Android"
                    } else {
                        "Windows"
                    };
                    synced_devices.push(format!("{} ({os_label})", snap.device_name));
                    other_snaps.push(snap);
                }
            }
        }
    }
    let android_today = sum_android_scroll_today(&other_snaps);

    // 4. Refresh cloud file manifest so user sees exact files stored in Drive appDataFolder
    let final_files = list_appdata_files(&client, &token).await.unwrap_or(files);
    let cloud_manifest: Vec<CloudFileInfo> = final_files
        .iter()
        .map(|f| CloudFileInfo {
            name: f.name.clone(),
            size_bytes: f
                .size
                .as_deref()
                .and_then(|s| s.parse::<u64>().ok())
                .unwrap_or(0),
            modified_time: f.modified_time.clone().unwrap_or_default(),
        })
        .collect();

    if let Ok(guard) = db.lock() {
        let _ = guard.set_remote_android_scroll_today(android_today);
        let _ = guard.set_setting("last_sync_at", &Utc::now().to_rfc3339());
        if let Ok(json_files) = serde_json::to_string(&cloud_manifest) {
            let _ = guard.set_setting("gdrive_cloud_files_json", &json_files);
        }
        if let Ok(json_devs) = serde_json::to_string(&synced_devices) {
            let _ = guard.set_setting("gdrive_synced_devices_json", &json_devs);
        }
    }

    SyncReport {
        ok: true,
        pushed_buckets,
        android_scroll_today: android_today,
        message: format!(
            "Sinkronisasi Google Drive selesai ({} berkas di appDataFolder, Android hari ini: {android_today} scroll).",
            cloud_manifest.len()
        ),
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_sha256_and_rfc7636_pkce_official_vector() {
        // NIST SHA-256("abc")
        let digest = sha256(b"abc");
        let hex: String = digest.iter().map(|b| format!("{b:02x}")).collect();
        assert_eq!(
            hex,
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"
        );

        // RFC 7636 Appendix B official S256 PKCE test vector
        assert_eq!(
            pkce_code_challenge("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"),
            "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"
        );
    }

    #[test]
    fn test_parse_google_client_json_installed() {
        let sample = r#"{
            "installed": {
                "client_id": "123456-abc.apps.googleusercontent.com",
                "client_secret": "GOCSPX-demo-secret",
                "redirect_uris": ["http://localhost"]
            }
        }"#;
        let (cid, csec) = parse_google_client_json(sample).unwrap();
        assert_eq!(cid, "123456-abc.apps.googleusercontent.com");
        assert_eq!(csec, "GOCSPX-demo-secret");
    }

    #[test]
    fn test_detect_google_json_in_dir_finds_valid_client_secret() {
        let tmp = tempfile::tempdir().unwrap();
        let file = tmp.path().join("client_secret_999888777.apps.googleusercontent.com.json");
        std::fs::write(
            &file,
            r#"{"installed":{"client_id":"999888777-xyz.apps.googleusercontent.com","client_secret":"GOCSPX-test"}}"#,
        )
        .unwrap();
        let found = detect_google_json_in_dir(tmp.path()).unwrap();
        assert!(found.filename.starts_with("client_secret_"));
        assert!(found.client_id_preview.contains("999888777"));
    }

    #[test]
    fn test_merge_shared_state_conflict_free_and_anti_exploit() {
        let local = SharedStateSnapshot {
            schema_version: 1,
            updated_at: "2026-12-06T10:00:00Z".into(),
            daily_scroll_limit: 40,
            daily_exp_target: 120,
            settings_updated_at: "2026-12-06T10:00:00Z".into(),
            tasks: vec![
                SyncTaskRecord {
                    id: "t1".into(),
                    title: "Quest Windows".into(),
                    notes: None,
                    scheduled_date: "2026-12-06".into(),
                    difficulty: "berat".into(),
                    exp_reward: 60,
                    is_priority: true,
                    is_completed: false,
                    completed_at: None,
                    created_at: "2026-12-06T08:00:00Z".into(),
                    updated_at: "2026-12-06T10:00:00Z".into(), // unchecked newer on Windows!
                    deleted_at: None,
                },
                SyncTaskRecord {
                    id: "t2".into(),
                    title: "Quest Lokal".into(),
                    notes: None,
                    scheduled_date: "2026-12-06".into(),
                    difficulty: "sedang".into(),
                    exp_reward: 30,
                    is_priority: false,
                    is_completed: true,
                    completed_at: Some("2026-12-06T09:30:00Z".into()),
                    created_at: "2026-12-06T08:00:00Z".into(),
                    updated_at: "2026-12-06T09:30:00Z".into(),
                    deleted_at: None,
                },
            ],
            daily_notes: vec![SyncNoteRecord {
                note_date: "2026-12-06".into(),
                content: "Catatan lama".into(),
                updated_at: "2026-12-06T08:00:00Z".into(),
            }],
            activity_suggestions: vec![SyncSuggestionRecord {
                id: "s-win-1".into(),
                title: "Push-up 5 menit".into(),
                category: "fisik".into(),
                exp_reward: 15,
                times_chosen: 3,
            }],
            xp_ledger: vec![SyncXpRecord {
                id: "xp-2".into(),
                source_type: "task".into(),
                source_id: "t2".into(),
                title: "Quest Lokal".into(),
                exp_amount: 30,
                earned_date: "2026-12-06".into(),
                created_at: "2026-12-06T09:30:00Z".into(),
            }],
        };

        let remote = SharedStateSnapshot {
            schema_version: 1,
            updated_at: "2026-12-06T10:05:00Z".into(),
            daily_scroll_limit: 35,
            daily_exp_target: 150,
            settings_updated_at: "2026-12-06T10:05:00Z".into(), // newer on Android
            tasks: vec![
                SyncTaskRecord {
                    id: "t1".into(),
                    title: "Quest Windows".into(),
                    notes: None,
                    scheduled_date: "2026-12-06".into(),
                    difficulty: "berat".into(),
                    exp_reward: 60,
                    is_priority: true,
                    is_completed: true,
                    completed_at: Some("2026-12-06T09:00:00Z".into()),
                    created_at: "2026-12-06T08:00:00Z".into(),
                    updated_at: "2026-12-06T09:00:00Z".into(), // older than Windows uncheck
                    deleted_at: None,
                },
                SyncTaskRecord {
                    id: "t3".into(),
                    title: "Quest Android".into(),
                    notes: None,
                    scheduled_date: "2026-12-07".into(),
                    difficulty: "boss".into(),
                    exp_reward: 150,
                    is_priority: true,
                    is_completed: false,
                    completed_at: None,
                    created_at: "2026-12-06T09:40:00Z".into(),
                    updated_at: "2026-12-06T09:40:00Z".into(),
                    deleted_at: None,
                },
            ],
            daily_notes: vec![SyncNoteRecord {
                note_date: "2026-12-06".into(),
                content: "Catatan terbaru dari Android".into(),
                updated_at: "2026-12-06T10:02:00Z".into(),
            }],
            activity_suggestions: vec![SyncSuggestionRecord {
                id: "s-and-1".into(), // different UUID, same title+category
                title: "Push-up 5 menit".into(),
                category: "fisik".into(),
                exp_reward: 20,
                times_chosen: 5,
            }],
            xp_ledger: vec![
                SyncXpRecord {
                    id: "xp-1-stale".into(),
                    source_type: "task".into(),
                    source_id: "t1".into(), // t1 is unchecked in merged result -> MUST be pruned!
                    title: "Quest Windows".into(),
                    exp_amount: 60,
                    earned_date: "2026-12-06".into(),
                    created_at: "2026-12-06T09:00:00Z".into(),
                },
                SyncXpRecord {
                    id: "xp-act-1".into(),
                    source_type: "activity".into(),
                    source_id: "s-and-1".into(),
                    title: "Push-up 5 menit".into(),
                    exp_amount: 20,
                    earned_date: "2026-12-06".into(),
                    created_at: "2026-12-06T09:50:00Z".into(),
                },
            ],
        };

        let merged = merge_shared_state(&local, &remote);
        assert_eq!(merged.daily_scroll_limit, 35);
        assert_eq!(merged.daily_exp_target, 150);
        assert_eq!(merged.tasks.len(), 3);
        let t1 = merged.tasks.iter().find(|t| t.id == "t1").unwrap();
        assert!(!t1.is_completed);
        assert_eq!(merged.daily_notes[0].content, "Catatan terbaru dari Android");
        // Duplicate starter suggestion merged cleanly into 1 row keeping max times_chosen & exp_reward
        assert_eq!(merged.activity_suggestions.len(), 1);
        assert_eq!(merged.activity_suggestions[0].times_chosen, 5);
        assert_eq!(merged.activity_suggestions[0].exp_reward, 20);
        // Stale xp-1-stale pruned; xp-2 and xp-act-1 preserved
        assert_eq!(merged.xp_ledger.len(), 2);
        assert!(merged.xp_ledger.iter().all(|x| x.id != "xp-1-stale"));
    }
}
