// [Diubah oleh Gemini - 2026-12-06] Jembatan HTTP loopback lokal (127.0.0.1:47821) untuk Browser Extension MV3
use crate::db::Database;
use serde::Deserialize;
use std::sync::{Arc, Mutex};
use tokio::io::{AsyncReadExt, AsyncWriteExt};
use tokio::net::{TcpListener, TcpStream};

pub const DEFAULT_LOOPBACK_PORT: u16 = 47821;
const MAX_HTTP_BYTES: usize = 16 * 1024;

#[derive(Debug, Deserialize)]
struct ScrollEventRequest {
    platform: String,
    #[serde(default = "default_delta")]
    delta_scroll: u32,
    #[serde(default)]
    delta_sec: u32,
    bucket_hour: Option<String>,
}

fn default_delta() -> u32 {
    1
}

pub type StateChangedHook = Arc<dyn Fn() + Send + Sync>;

pub async fn start_loopback_server(
    db: Arc<Mutex<Database>>,
    port: u16,
    on_change: Option<StateChangedHook>,
) -> Result<(u16, tokio::task::JoinHandle<()>), String> {
    let listener = TcpListener::bind(("127.0.0.1", port))
        .await
        .map_err(|e| format!("bind 127.0.0.1:{port} gagal: {e}"))?;
    let actual_port = listener
        .local_addr()
        .map_err(|e| format!("local_addr: {e}"))?
        .port();

    let handle = tokio::spawn(async move {
        while let Ok((stream, _)) = listener.accept().await {
            let db_clone = Arc::clone(&db);
            let hook_clone = on_change.clone();
            tokio::spawn(async move {
                let _ = handle_connection(stream, db_clone, hook_clone).await;
            });
        }
    });

    Ok((actual_port, handle))
}

fn constant_time_eq(a: &[u8], b: &[u8]) -> bool {
    if a.len() != b.len() {
        return false;
    }
    let mut diff = 0u8;
    for (x, y) in a.iter().zip(b.iter()) {
        diff |= x ^ y;
    }
    diff == 0
}

fn is_allowed_origin(origin: Option<&str>) -> bool {
    match origin {
        None => true,
        Some(o) => {
            o.starts_with("chrome-extension://")
                || o.starts_with("moz-extension://")
                || o.starts_with("edge-extension://")
        }
    }
}

async fn handle_connection(
    mut stream: TcpStream,
    db: Arc<Mutex<Database>>,
    on_change: Option<StateChangedHook>,
) -> Result<(), String> {
    let mut buf = vec![0u8; MAX_HTTP_BYTES];
    let n = stream.read(&mut buf).await.map_err(|e| format!("read: {e}"))?;
    if n == 0 {
        return Ok(());
    }
    let raw = String::from_utf8_lossy(&buf[..n]);
    let mut sections = raw.splitn(2, "\r\n\r\n");
    let head = sections.next().unwrap_or("");
    let body = sections.next().unwrap_or("");

    let mut lines = head.lines();
    let req_line = lines.next().unwrap_or("");
    let mut parts = req_line.split_whitespace();
    let method = parts.next().unwrap_or("");
    let path = parts.next().unwrap_or("");

    let mut origin: Option<String> = None;
    let mut token: Option<String> = None;
    for line in lines {
        if let Some((k, v)) = line.split_once(':') {
            let key = k.trim().to_ascii_lowercase();
            let val = v.trim().to_string();
            if key == "origin" {
                origin = Some(val);
            } else if key == "x-staypro-token" {
                token = Some(val);
            }
        }
    }

    if !is_allowed_origin(origin.as_deref()) {
        return write_json(&mut stream, 403, origin.as_deref(), r#"{"error":"forbidden_origin"}"#)
            .await;
    }

    if method == "OPTIONS" {
        return write_cors_preflight(&mut stream, origin.as_deref()).await;
    }

    if method == "GET" && path == "/v1/health" {
        return write_json(
            &mut stream,
            200,
            origin.as_deref(),
            r#"{"ok":true,"app":"stay-pro","version":"0.1.0"}"#,
        )
        .await;
    }

    let expected_token = {
        let guard = db.lock().map_err(|_| "db lock".to_string())?;
        guard.local_token()
    };

    let provided = token.as_deref().unwrap_or("");
    if expected_token.is_empty() || !constant_time_eq(provided.as_bytes(), expected_token.as_bytes()) {
        return write_json(&mut stream, 401, origin.as_deref(), r#"{"error":"unauthorized"}"#)
            .await;
    }

    match (method, path) {
        ("GET", "/v1/state") => {
            let payload = {
                let guard = db.lock().map_err(|_| "db lock".to_string())?;
                guard.get_extension_state()?
            };
            let json = serde_json::to_string(&payload).map_err(|e| format!("json: {e}"))?;
            write_json(&mut stream, 200, origin.as_deref(), &json).await
        }
        ("POST", "/v1/scroll-event") => {
            let req: ScrollEventRequest = match serde_json::from_str(body.trim()) {
                Ok(r) => r,
                Err(_) => {
                    return write_json(
                        &mut stream,
                        400,
                        origin.as_deref(),
                        r#"{"error":"invalid_json"}"#,
                    )
                    .await;
                }
            };
            let payload = {
                let guard = db.lock().map_err(|_| "db lock".to_string())?;
                guard.record_scroll(
                    &req.platform,
                    req.delta_scroll.min(500),
                    req.delta_sec.min(3600),
                    req.bucket_hour.as_deref(),
                )?
            };
            if let Some(hook) = on_change {
                hook();
            }
            let json = serde_json::to_string(&payload).map_err(|e| format!("json: {e}"))?;
            write_json(&mut stream, 200, origin.as_deref(), &json).await
        }
        _ => write_json(&mut stream, 404, origin.as_deref(), r#"{"error":"not_found"}"#).await,
    }
}

async fn write_cors_preflight(stream: &mut TcpStream, origin: Option<&str>) -> Result<(), String> {
    let allow_origin = origin.unwrap_or("*");
    let resp = format!(
        "HTTP/1.1 204 No Content\r\nAccess-Control-Allow-Origin: {allow_origin}\r\nAccess-Control-Allow-Methods: GET, POST, OPTIONS\r\nAccess-Control-Allow-Headers: Content-Type, X-StayPro-Token\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
    );
    stream
        .write_all(resp.as_bytes())
        .await
        .map_err(|e| format!("write preflight: {e}"))
}

async fn write_json(
    stream: &mut TcpStream,
    status: u16,
    origin: Option<&str>,
    body: &str,
) -> Result<(), String> {
    let reason = match status {
        200 => "OK",
        400 => "Bad Request",
        401 => "Unauthorized",
        403 => "Forbidden",
        404 => "Not Found",
        _ => "Internal Server Error",
    };
    let cors = origin
        .map(|o| format!("Access-Control-Allow-Origin: {o}\r\n"))
        .unwrap_or_default();
    let resp = format!(
        "HTTP/1.1 {status} {reason}\r\nContent-Type: application/json\r\n{cors}Content-Length: {}\r\nConnection: close\r\n\r\n{body}",
        body.len()
    );
    stream
        .write_all(resp.as_bytes())
        .await
        .map_err(|e| format!("write json: {e}"))
}

#[cfg(test)]
mod tests {
    use super::*;

    async fn send_raw(port: u16, req: &str) -> String {
        let mut s = TcpStream::connect(("127.0.0.1", port)).await.unwrap();
        s.write_all(req.as_bytes()).await.unwrap();
        let mut resp = String::new();
        s.read_to_string(&mut resp).await.unwrap();
        resp
    }

    #[tokio::test]
    async fn test_loopback_auth_origin_and_scroll_event() {
        let db = Arc::new(Mutex::new(Database::open_in_memory(0).unwrap()));
        let token = db.lock().unwrap().local_token();
        db.lock().unwrap().set_setting("daily_scroll_limit", "5").unwrap();

        let (port, handle) = start_loopback_server(Arc::clone(&db), 0, None).await.unwrap();

        // 1. Unauthorized without token
        let unauth = send_raw(port, "GET /v1/state HTTP/1.1\r\nHost: 127.0.0.1\r\n\r\n").await;
        assert!(unauth.starts_with("HTTP/1.1 401"));

        // 2. Forbidden for random website origin
        let evil = send_raw(
            port,
            &format!(
                "GET /v1/state HTTP/1.1\r\nHost: 127.0.0.1\r\nOrigin: https://evil.example\r\nX-StayPro-Token: {token}\r\n\r\n"
            ),
        )
        .await;
        assert!(evil.starts_with("HTTP/1.1 403"));

        // 3. Valid chrome-extension scroll event increments & triggers block at limit 5
        let body = r#"{"platform":"yt_shorts","delta_scroll":5,"delta_sec":42}"#;
        let ok = send_raw(
            port,
            &format!(
                "POST /v1/scroll-event HTTP/1.1\r\nHost: 127.0.0.1\r\nOrigin: chrome-extension://abcdef\r\nX-StayPro-Token: {token}\r\nContent-Type: application/json\r\nContent-Length: {}\r\n\r\n{body}",
                body.len()
            ),
        )
        .await;
        assert!(ok.starts_with("HTTP/1.1 200"));
        assert!(ok.contains(r#""today_total_scroll":5"#));
        assert!(ok.contains(r#""alert_level":"blocked""#));

        handle.abort();
    }
}
