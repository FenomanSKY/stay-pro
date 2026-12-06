<!-- [Diubah oleh Gemini - 2026-12-07] Panduan lengkap menjalankan, situs distraksi kustom, jembatan 2-arah Extension MV3, build rilis 1-klik, dan pengujian ekosistem Windows Stay Pro v1.2 -->

# Stay Pro — Ekosistem Windows (Desktop + Browser Extension)

Ekosistem Windows **Stay Pro** dirancang **100% lokal tanpa hosting website, tanpa VPS, dan tanpa server database**:
1. **`desktop/`** — Software Desktop Native (**Tauri 2: Rust + Vite/TypeScript**) berisi **Onboarding Login Terarah (2 langkah)** saat pertama kali dibuka, UI 4-menu *fit* 100vh, Maskot **Sora (10 state)**, SQLite lokal + **Cadangkan/Pulihkan JSON**, **Sistem MMORPG Quest Rank E–S & Daily EXP Bar**, **Focus Mode**, **Situs Distraksi Kustom** (hingga 30 domain + preset 1-klik), **Indikator Live Browser Extension** (*heartbeat* `:47821` + tombol buka folder ekstensi), **Kalender & Analitik 7 Hari Terpadu**, **System Tray**, server loopback 2-arah `127.0.0.1:47821` (`/v1/health`, `/v1/state`, `/v1/scroll-event`, `/v1/focus`, `/v1/claim-activity`), dan sinkronisasi 1-klik **Google Drive (`appDataFolder`)**.
2. **`extension/`** — Browser Extension **Manifest V3 (v0.2.0)** (Chrome / Edge / Brave) dengan popup *Warm Graphite* yang terpadu: sensor scroll per video unik (**anti bolak-balik**) untuk **TikTok**, **YouTube Shorts**, dan **Instagram Reels**, **Floating Live Scroll Counter HUD** (bisa di-minimize, digeser, atau disembunyikan lewat toggle popup), **kontrol Focus Mode 2-arah** (`15 / 25 mnt` + hitung mundur live + `Selesai (+XP)`), **pemblokir instan situs distraksi kustom** di semua tab terbuka (*broadcast* `STATE_PUSH`), serta tombol **Klaim Aktivitas (`+XX XP`)** langsung dari popup maupun layar pemblokir Sora.

---

## Cara Menjalankan & Memasang

### 1. Menjalankan Software Desktop (`desktop/`)
```powershell
cd "D:\Project Engineering\Stay Pro\Windows\desktop"
npm install
npm run tauri dev          # mode pengembangan

# Build biner rilis native (.exe) lokal:
npx tauri build --no-bundle
```

### 2. Build Rilis 1-Klik untuk GitHub Releases (`build-release.ps1`)
Agar pengguna yang mengunduh `stay-pro.exe` dari **GitHub Releases** langsung disambut 1 tombol bersih **"Masuk dengan Google"** (tanpa perlu setup OAuth sendiri dan tanpa pernah meng-commit `client_secret*.json` ke Git):
```powershell
# Otomatis mendeteksi file client_secret*.json terbaru di folder Downloads,
# menyuntikkannya hanya di memori selama proses kompilasi, menjalankan seluruh tes, lalu membangun stay-pro.exe:
& "D:\Project Engineering\Stay Pro\Windows\build-release.ps1"

# Atau tunjuk file JSON spesifik:
& "D:\Project Engineering\Stay Pro\Windows\build-release.ps1" -GoogleClientJson "C:\path\client_secret.json"
```
Biner rilis disalin otomatis ke `Stay Pro.exe` di root proyek dan paket ekstensi siap distribusi ke `Windows/dist/Stay-Pro-Extension.zip`. Saat jendela ditutup, aplikasi bersembunyi ke **Windows System Tray** agar sensor loopback dan Focus Mode tetap aktif.

### 3. Memasang Browser Extension (`extension/` atau `Stay-Pro-Extension.zip`)
1. Buka `chrome://extensions` (Chrome), `edge://extensions` (Edge), atau `brave://extensions` (Brave).
2. Aktifkan **Developer mode** (pojok kanan atas).
3. Klik **Load unpacked** lalu pilih folder `Windows/extension` (atau folder hasil ekstrak `Stay-Pro-Extension.zip`).
4. Di aplikasi **Stay Pro Desktop** → tab **Koneksi** → klik **Salin** pada **Token Lokal** (tersedia juga tombol **Folder** untuk membuka lokasi ekstensi langsung).
5. Klik ikon **Stay Pro Sensor** di toolbar browser → tempel token → klik **Hubungkan ke Desktop**.

### 4. Login Terarah & Penyimpanan Data (`Google Drive appDataFolder` + SQLite)
- **Pertama kali buka (Onboarding 2 langkah):** Stay Pro langsung memandu pilihan penyimpanan data (Google Drive 1-klik atau Mode Lokal) lalu preset target harian (*Santai*, *Seimbang*, *Fokus ketat*). Panduan ini juga bisa dibuka kembali kapan saja lewat tombol **Panduan awal** di tab **Koneksi**.
- **Jika build lokal tanpa `Client ID` tertanam:** tersedia **4 tombol pintas langsung** ke halaman tepat di Google Cloud Console (`1. Buat Proyek`, `2. Aktifkan Drive API`, `3. Publish (Production)`, `4. Buat Desktop JSON`) + **deteksi otomatis `Downloads/client_secret*.json`** dengan 1 tombol **"Pakai file ini"**.
- **Gratis selamanya & tanpa kedaluwarsa 7 hari:** Scope `drive.appdata` adalah *non-sensitive scope*, sehingga mengubah Audience ke **In Production** di Google Cloud Console adalah **$0 (gratis)** dan membuat refresh token tidak mati tiap 7 hari.
- **Transparansi Penyimpanan & Backup:** Tab **Koneksi** menampilkan ukuran & isi SQLite lokal (`Cadangkan JSON` / `Pulihkan JSON`) serta daftar nyata berkas di `appDataFolder` (`staypro-shared-state.json`, `staypro-device-*.json`) beserta perangkat yang tersinkron.

---

## Menjalankan Pengujian Otomatis

```powershell
# 1. Unit & integration test Rust (25 test: PKCE S256, auto-detect JSON, merge CRDT Google Drive, RPG EXP/Level, 7 vektor streak, custom domains, extension heartbeat, microcopy Api sedang, SQLite, loopback 2-arah)
cargo test --manifest-path "Windows/desktop/src-tauri/Cargo.toml" --lib

# 2. Audit lint Rust tanpa warning
cargo clippy --manifest-path "Windows/desktop/src-tauri/Cargo.toml" --all-targets -- -D warnings

# 3. Unit test TypeScript streak & kurva RPG (10 test)
cd "Windows/desktop"
npm run test:unit

# 4. Unit test sensor per-video unik, domain distraksi kustom, & antrean offline Extension (6 test)
node --test "Windows/extension/tests/detector.test.mjs"
```
