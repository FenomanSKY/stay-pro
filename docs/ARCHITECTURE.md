<!-- [Diubah oleh Gemini - 2026-12-06] Menyusun spesifikasi arsitektur teknis v1 Stay Pro, protokol batch sync, kontrak Extension-Desktop, state machine Streak Freeze/Thaw 3 hari, dan spesifikasi Maskot -->

# Architecture Specification — Stay Pro (v1.0)

Dokumen ini menjadi kontrak teknis bersama untuk `Android/`, `Windows/`, dan `supabase/` agar seluruh komponen menghasilkan perhitungan scroll, pemblokiran, dan status *streak* yang **100% konsisten**.

---

## 1. Gambaran Besar Arsitektur (Tanpa VPS & Tanpa Hosting Web)

```mermaid
flowchart LR
    subgraph AND["Android App (Kotlin + Jetpack Compose)"]
        A1["AccessibilityService\n(Scroll Sensor + Debounce)"]
        A2["Overlay Blocker +\nSaran Aktivitas"]
        A3["Room SQLite\n(Local-First Store)"]
        A4["WorkManager\n(Batch Sync 5-15 mnt)"]
        A1 --> A3
        A3 --> A2
        A3 --> A4
    end

    subgraph WIN["Windows Ecosystem (Lokal, Tanpa Hosting Web)"]
        W1["Browser Extension MV3\n(Chrome / Edge / Brave\nScroll Sensor + Tab Blocker)"]
        W2["Stay Pro Desktop\n(Tauri 2: Rust + Vite/TS\nTray + Dashboard + Blocker)"]
        W3["SQLite Lokal\n(Windows Store)"]
        W4["Batch Sync Worker\n(5-15 mnt / On-Open)"]
        W1 <-->|"HTTP Loopback\n127.0.0.1 + Local Token"| W2
        W2 --> W3
        W3 --> W4
    end

    subgraph SB["Supabase (Cloud Free Tier / Bring-Your-Own-Supabase)"]
        S1["Supabase Auth\n(Email / Google)"]
        S2["PostgreSQL + RLS\n(scroll_buckets, tasks,\ndaily_scores, focus_sessions)"]
        S3["RPC upsert_scroll_bucket\n(Idempotent GREATEST)"]
        S4["Realtime Channel\n(Opsional: Focus Mode Sync)"]
    end

    A4 <-->|"HTTPS REST + JWT"| S2
    A4 -->|"Batch Upsert"| S3
    W4 <-->|"HTTPS REST + JWT"| S2
    W4 -->|"Batch Upsert"| S3
    S3 --> S2
    A1 -.->|"Focus Lock Sync"| S4
    W2 -.->|"Focus Lock Sync"| S4
```

### Prinsip Arsitektur Utama
1. **Tanpa Hosting Website & Tanpa VPS:** Seluruh antarmuka Windows berjalan sebagai **software desktop native (Tauri 2)** yang merender UI lokal (`tauri://localhost`). Pengguna hanya perlu mengunduh installer `.exe` dan APK Android dari GitHub Releases.
2. **Local-First & Offline-Safe:** Pelacakan scroll, alert, pemblokiran, dan Focus Mode **harus tetap bekerja 100% saat tidak ada internet**. Sinkronisasi ke Supabase berjalan asinkron di latar belakang.
3. **Bring-Your-Own-Supabase (Open-Source Friendly):** Endpoint `SUPABASE_URL` dan `SUPABASE_ANON_KEY` bisa dikonfigurasi lewat layar pengaturan / `.env`, sehingga pengguna komunitas bebas memakai proyek Supabase gratis masing-masing dengan privasi penuh.

---

## 2. Arsitektur per Platform

### 2.1 Android (`Android/`) — Kotlin + Jetpack Compose
- **UI & Navigasi:** Jetpack Compose + Material 3 (Dashboard, Maskot/Figure, Tugas + Focus Mode, Grafik & Kalender Api/Es, Saran Aktivitas, Pengaturan).
- **Sensor Scroll (`AccessibilityService`):**
  - Memantau aplikasi target awal:
    - TikTok: `com.zhiliaoapp.musically`, `com.ss.android.ugc.trill`
    - YouTube (khusus Shorts): `com.google.android.youtube` (cek node UI / tab Shorts agar tidak menghitung scroll beranda biasa)
    - Instagram (khusus Reels): `com.instagram.android` (cek kontainer Reels / ViewPager vertikal)
  - **Anti Double-Count (Debounce):** Satu gestur geser memicu banyak event `TYPE_VIEW_SCROLLED`. Sensor menghitung `1 scroll` hanya jika pergantian item/konten terdeteksi dengan cooldown minimal **650 ms** dan perpindahan indeks/elemen video nyata.
- **Alert & Overlay Blocker:** Menggunakan izin `SYSTEM_ALERT_WINDOW` (Draw over other apps) atau aksi `GLOBAL_ACTION_BACK` + overlay penuh berisi **Maskot Stay Pro**, hitungan scroll hari ini, dan **1 kartu Saran Aktivitas Pengganti**.
- **Penyimpanan & Sync:** Room (SQLite) + `WorkManager` (periodik 15 menit + *trigger* langsung saat dashboard dibuka atau Focus Mode berubah).

### 2.2 Windows (`Windows/`) — Software Desktop (Tauri 2) + Browser Extension Sensor
Folder `Windows/` dibagi menjadi 2 sub-modul yang saling melengkapi:
1. **`Windows/desktop/` (Tauri 2 — Rust + Vite/TypeScript):**
   - Software utama yang terpasang di Windows (berjalan ringan di *system tray* & mendukung autostart).
   - Menampilkan Dashboard penuh, Maskot/Figure, Grafik gabungan Android+Windows, Daftar Tugas, Focus Mode, Saran Aktivitas, dan pengaturan akun Supabase.
   - Menyimpan SQLite lokal dan menangani seluruh sinkronisasi Supabase.
   - Menjalankan server HTTP loopback ringan lokal (`127.0.0.1:47821`) agar Browser Extension bisa mengirim event scroll secara instan tanpa perlu login ulang di browser.
   - *(Opsional di akhir v1)* Native window/process watcher Rust untuk memblokir aplikasi desktop pengganggu saat Focus Mode aktif.
2. **`Windows/extension/` (Browser Extension Manifest V3 — Chrome/Edge/Brave):**
   - Berfungsi sebagai **sensor akurat website** (karena *global mouse hook* OS tidak bisa membedakan scroll YouTube Shorts vs membaca artikel atau scroll komentar).
   - Memantau pola URL & DOM video aktif:
     - `https://www.youtube.com/shorts/*` → hitung `1 scroll` setiap ID video Shorts pada URL berubah.
     - `https://www.tiktok.com/*` → hitung `1 scroll` setiap elemen `<video>` aktif di viewport berganti (`IntersectionObserver` + debounce 650 ms).
     - `https://www.instagram.com/reels/*` → hitung `1 scroll` setiap ID/elemen video Reels aktif berganti.
   - Menampilkan banner **Alert** lembut (80% kuota) atau halaman **Blokir + Maskot + Saran Aktivitas** langsung di tab saat kuota habis atau Focus Mode aktif.

#### Kontrak Loopback Lokal Extension ↔ Desktop Windows
- **Alamat:** `http://127.0.0.1:47821` (hanya mengikat `127.0.0.1`, tidak terekspos ke jaringan luar).
- **Autentikasi Lokal:** Header `X-StayPro-Token` (token acak 32-byte yang di-generate Desktop App dan dipasangkan sekali ke Extension) + validasi `Origin` hanya dari skema `chrome-extension://` / `moz-extension://`.
- **Endpoint:**
  - `POST /v1/scroll-event`
    - Request: `{ "platform": "yt_shorts" | "tiktok" | "ig_reels", "delta_scroll": 1, "delta_sec": 12, "bucket_hour": "2026-12-06T01:00:00Z" }`
    - Response: `{ "today_total_scroll": 28, "daily_limit": 40, "focus_mode_active": false, "alert_level": "none" | "warn_80" | "blocked", "suggested_activity": { "title": "Push-up 15x", "category": "fisik" } }`
  - `GET /v1/state` → dipakai saat membuka tab baru target untuk langsung mengecek status `alert_level` dan `focus_mode_active`.
- **Fallback jika Desktop App sedang tidak berjalan:** Extension tetap menyimpan hitungan ke `chrome.storage.local` lalu mengosongkan antrean (*flush*) ke Desktop App segera setelah koneksi `127.0.0.1:47821` kembali hidup.

---

## 3. Protokol Sinkronisasi *Local-First + Batch Upsert*

1. Setiap perangkat mendaftarkan `device_id` (UUID lokal persisten) ke tabel `devices` saat pertama kali login.
2. Semua scroll dicatat secara lokal dengan agregasi per jam UTC: `bucket_hour = date_trunc('hour', now() at time zone 'UTC')`.
3. Setiap **5–15 menit** (atau saat membuka dashboard / mengubah Focus Mode), perangkat mengirim baris lokal yang berstatus `dirty = true` ke RPC Supabase `upsert_scroll_bucket(...)`.
4. Di PostgreSQL, `upsert_scroll_bucket` menggunakan **`GREATEST(existing, incoming)`** pada `scroll_count` dan `duration_sec`:
   - **Idempotent:** Retry karena jaringan lemot tidak pernah menghasilkan double-count.
   - **Conflict-Free:** Android hanya menulis baris `device_id = android`, Windows hanya menulis baris `device_id = windows`. Total harian gabungan adalah hasil `SUM(scroll_count)` seluruh perangkat milik `user_id` pada rentang 24 jam tanggal lokal pengguna (`profiles.timezone`).

---

## 4. State Machine Deterministik: Skor 3 Level Api & Streak Freeze/Thaw

Logika di bawah ini **wajib identik** di Android (Kotlin) dan Windows (Rust/TS), serta dicakup penuh oleh unit test (TDD).

### 4.1 Konstanta
- `MAX_FROZEN_DAYS = 3` (batas maksimal hari membeku sebelum *streak* reset ke 0).
- `BERAPI_TASK_RATIO = 0.80` (asumsi v1: minimal 80% tugas harian selesai; untuk 1–2 tugas, seluruh tugas selesai; jika `tasks_total == 0`, cukup ≥ 1 sesi Focus Mode selesai).

### 4.2 Langkah 1 — Evaluasi Level Api Harian (`flame_level`)
Diberikan data akhir hari (atau *preview real-time* hari berjalan):
- `scroll_ok = (total_scroll <= daily_scroll_limit)`
- `any_task_done = (tasks_completed >= 1)`
- `task_target_met`:
  - Jika `tasks_total > 0`: `tasks_completed >= ceil(tasks_total * 0.80)`
  - Jika `tasks_total == 0`: `focus_sessions_completed >= 1`

Maka:
```text
IF scroll_ok AND task_target_met:
    flame_level = "berapi_api"      # 🔥 Produktif penuh
ELSE IF scroll_ok OR any_task_done:
    flame_level = "api_sedang"      # 🟠 Cukup / bertahan (1 tugas selesai ATAU batas scroll tidak dilanggar)
ELSE:
    flame_level = "abu_gosong"      # 🪨 Api mati (0 tugas selesai DAN melanggar batas scroll)
```

### 4.3 Langkah 2 — Transisi Streak & Freeze/Thaw

```mermaid
stateDiagram-v2
    [*] --> Zero: Streak = 0
    Zero --> Active: Berapi-api / Api Sedang (streak = 1)
    Zero --> Zero: Abu Gosong (tetap 0)

    Active --> Active: Berapi-api / Api Sedang (streak + 1)
    Active --> Frozen1: Abu Gosong (api mati -> beku 1/3)

    Frozen1 --> Active: Berapi-api (ES CAIR! streak + 1)
    Frozen1 --> Frozen2: Bukan Berapi-api (beku 2/3)

    Frozen2 --> Active: Berapi-api (ES CAIR! streak + 1)
    Frozen2 --> Frozen3: Bukan Berapi-api (beku 3/3 — hari terakhir!)

    Frozen3 --> Active: Berapi-api (ES CAIR! streak + 1)
    Frozen3 --> Zero: Bukan Berapi-api (> 3 hari -> RESET ke 0)
```

**Aturan Eksplisit Transisi `(prev_streak, prev_frozen) + flame_level -> (next_streak, next_frozen, streak_state)`:**

1. **Saat `prev_frozen == 0` (tidak sedang membeku):**
   - `berapi_api` → `next_streak = prev_streak + 1`, `next_frozen = 0`, `streak_state = "active"`
   - `api_sedang` → `next_streak = prev_streak + 1`, `next_frozen = 0`, `streak_state = "active"` *(Api Sedang tetap melanjutkan streak)*
   - `abu_gosong`:
     - Jika `prev_streak > 0` → `next_streak = prev_streak`, `next_frozen = 1`, `streak_state = "frozen"` *(Tanggal membeku, hari beku 1/3)*
     - Jika `prev_streak == 0` → `next_streak = 0`, `next_frozen = 0`, `streak_state = "reset"`
2. **Saat `1 <= prev_frozen <= 3` (sedang membeku):**
   - `berapi_api` → **CAIR!** `next_streak = prev_streak + 1`, `next_frozen = 0`, `streak_state = "thawed"`
   - `api_sedang` atau `abu_gosong` *(tidak memenuhi syarat pencairan karena harus hari Berapi-api)*:
     - Jika `prev_frozen < 3` → `next_streak = prev_streak`, `next_frozen = prev_frozen + 1`, `streak_state = "frozen"`
     - Jika `prev_frozen == 3` *(sudah > 3 hari tidak ada pencairan)* → `next_streak = 0`, `next_frozen = 0`, `streak_state = "reset"`

### 4.4 Tabel Test Vector Resmi (Wajib Dipakai di Unit Test Kotlin & Rust/TS)

| # | `prev_streak` | `prev_frozen` | `flame_level` | `next_streak` | `next_frozen` | `streak_state` | Keterangan |
|---|---:|---:|---|---:|---:|---|---|
| 1 | 0 | 0 | `abu_gosong` | 0 | 0 | `reset` | Belum punya streak, tetap 0 |
| 2 | 5 | 0 | `api_sedang` | 6 | 0 | `active` | Api Sedang tetap melanjutkan streak |
| 3 | 6 | 0 | `abu_gosong` | 6 | 1 | `frozen` | Api mati → membeku hari 1/3 |
| 4 | 6 | 1 | `berapi_api` | 7 | 0 | `thawed` | Besoknya Berapi-api → es cair, streak lanjut |
| 5 | 6 | 2 | `api_sedang` | 6 | 3 | `frozen` | Sedang beku, Api Sedang belum mencairkan (beku 3/3) |
| 6 | 6 | 3 | `berapi_api` | 7 | 0 | `thawed` | Hari terakhir penyelamatan berhasil mencairkan es |
| 7 | 6 | 3 | `abu_gosong` | 0 | 0 | `reset` | Lewat batas 3 hari beku → streak mulai dari 0 lagi |

---

## 5. Spesifikasi Maskot Resmi — Sora (ala Duolingo)

**Sora** adalah karakter maskot resmi Stay Pro (awan minimalis berkaki pendek, outline navy tegas, wajah simpel ekspresif — konsep #20). Paket aset bersama tersimpan di `assets/mascot/sora/` (`manifest.json`, 10 file `.svg` siap pakai, dan lembar referensi high-res di `assets/mascot/sora/sheets/`) agar `Android/` dan `Windows/` memakai visual yang 100% seragam.

| State ID | File SVG | Pemicu Kondisi | Bahasa Visual Sora | Pesan Mikro (Contoh) |
|---|---|---|---|---|
| `mascot_normal` | `sora-normal.svg` | Default / awal hari / belum ada pelanggaran | Awan putih-biru langit cerah melayang ramah | *"Siap jalani hari produktif bersama Sora?"* |
| `mascot_berapi` | `sora-berapi-api.svg` | `flame_level == berapi_api` atau `streak_state == thawed` | Awan senja oranye berkobar api & mata berapi | *"Menyala! Streak hari ke-7 aman."* / *"Es berhasil dicairkan!"* |
| `mascot_api_sedang` | `sora-api-sedang.svg` | `flame_level == api_sedang` & `frozen_days == 0` | Awan krem-oranye hangat + percikan api kecil tenang | *"Api masih hidup—selesaikan 1 target lagi biar makin menyala!"* |
| `mascot_selesai` | `sora-selesai.svg` | Tugas baru dicentang selesai / sesi Focus tuntas | Awan putih cerah + pelangi mini + bintang & centang hijau | *"Keren! Satu langkah lebih dekat ke targetmu."* |
| `mascot_focus` | `sora-focus.svg` | `focus_mode_active == true` / overlay pemblokir | Awan memakai ikat kepala fokus navy + perisai | *"Mode Fokus aktif! Selesaikan tugas dulu atau coba aktivitas ini."* |
| `mascot_frozen_1` | `sora-frozen-1.svg` | `frozen_days == 1` | Awan biru es mulai menggigil + es tipis di tepi bawah | *"Hari beku 1/3. Raih Berapi-api besok untuk mencairkan streak!"* |
| `mascot_frozen_2` | `sora-frozen-2.svg` | `frozen_days == 2` | Setengah terbungkus kristal es biru + keping salju | *"Hari beku 2/3. Jangan biarkan streak-mu padam!"* |
| `mascot_frozen_3` | `sora-frozen-3.svg` | `frozen_days == 3` | Terbungkus penuh kubus es tebal & icicles | *"Kesempatan terakhir (3/3)! Raih Berapi-api hari ini atau mulai dari 0."* |
| `mascot_abu_gosong` | `sora-abu-gosong.svg` | `streak_state == reset` / `streak == 0` & `abu_gosong` | Awan arang/abu gelap padam sedih + asap tipis | *"Api padam. Yuk nyalakan lagi percikan pertama hari ini."* |
| `mascot_bosan` | `sora-bosan.svg` | Idle / mendekati batas scroll / *alert* bosan | Awan mendung kelabu pucat mengantuk + hembusan napas | *"Bosan scroll terus? Coba aktivitas baru sebentar yuk!"* |

---

## 6. Rencana Struktur Kode Berikutnya

```text
D:\Project Engineering\Stay Pro\
├── AGENTS.md
├── docs\
│   ├── PRD-stay-pro.md
│   ├── ARCHITECTURE.md
│   ├── ROADMAP-AND-IDEAS.md
│   └── CHANGELOG.md
├── assets\
│   └── mascot\               # Aset SVG/Lottie bersama (7 state maskot)
├── supabase\
│   └── schema.sql            # Skema database + RLS + RPC siap deploy
├── Android\                  # Proyek Gradle Kotlin + Jetpack Compose
└── Windows\
    ├── desktop\              # Aplikasi Tauri 2 (Rust + Vite/TypeScript)
    └── extension\            # Browser Extension Manifest V3 (TypeScript)
```
