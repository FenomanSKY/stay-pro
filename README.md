<!-- [Diubah oleh Gemini - 2026-12-08] Memperbarui README root untuk rilis Android Dual-Edition v1.3.0 (Standard bebas Play Protect + Full Accessibility HUD) -->

# Stay Pro

**Ekosistem produktivitas & anti-doomscrolling open-source lintas Android dan Windows — 0 server, gratis selamanya, privasi penuh di perangkat & Google Drive pribadi Anda.**

- **Unduh Rilis Terbaru (APK Android, Desktop Windows, & Browser Extension):** [GitHub Releases](https://github.com/FenomanSKY/stay-pro/releases/latest)
- **Kebijakan Privasi:** [`docs/site/privacy.html`](./docs/site/privacy.html)

---

## Fitur Utama

- **Floating Live Scroll Counter Overlay (Android + Windows):**
  Muncul otomatis saat membuka **TikTok** (aplikasi native maupun website), **YouTube Shorts**, dan **Instagram Reels**. Menampilkan jumlah scroll harian vs kuota, jumlah video unik sesi, *progress bar* warna adaptif (hijau → kuning 80% → merah batas tercapai), tombol *minimize* (`−`/`+`) ke pil mungil, dan bisa digeser.
- **Hitung Per Video Unik (Anti Bolak-Balik):**
  Setiap video diidentifikasi secara unik per hari. Jika Anda scroll bolak-balik ke video yang sudah pernah ditonton, hitungan **tidak bertambah (`+0`)** dan overlay menampilkan lencana **`Video sama · tidak dihitung (+0)`**.
- **Situs Distraksi Kustom & Kontrol Focus Mode 2-Arah (Windows Desktop ↔ Browser Extension):**
  Tambahkan domain pengganggu sendiri (`x.com`, `reddit.com`, `facebook.com`, `twitch.tv`, dll.) dari tab **Koneksi** Desktop — otomatis terkunci instan di seluruh tab browser saat **Mode Fokus** aktif atau kuota scroll habis. Popup Extension *Warm Graphite* memungkinkan mulai/akhiri Focus Mode, menyembunyikan/menampilkan Floating HUD seketika, serta klaim **Aktivitas Pengganti (`+XX XP`)** langsung dari browser atau layar pemblokir Sora.
- **Peringatan 80%, Focus Mode, & Layar Pemblokir Penuh:**
  Menahan akses feed pengganggu saat batas harian habis atau Focus Mode aktif, sambil menampilkan **Maskot Sora** (10 ekspresi) dan **Aktivitas Pengganti berhadiah XP**.
- **Sistem MMORPG Quest (Rank E–S), Daily EXP Bar, & Level Sora:**
  Ubah tugas (`E +15 XP` s.d. `S Boss +150 XP`), aktivitas sehat, dan sesi Focus Mode (`+2 XP/mnt`) menjadi progres Level Sora dengan buku besar `xp_ledger` anti-exploit.
- **Skor 3 Level Api & Streak Freeze/Thaw (Maks 3 Hari):**
  **Berapi-api** (quest tuntas + batas scroll aman), **Api Sedang** (bertahan), dan **Abu Gosong** (membeku maks 3 hari sebelum reset).
- **Sinkronisasi 1-Klik Google Drive (`appDataFolder`):**
  Tanpa server pusat dan tanpa biaya hosting — Android ↔ Windows tersinkron otomatis bebas bentrok melalui folder tersembunyi `appDataFolder` milik Google Drive Anda sendiri, plus **`Cadangkan JSON` / `Pulihkan JSON`** lokal.

---

## Unduh & Pasang

### Android (Dual-Edition Signed Release v1.3.0 — `1,58–1,60 MB`)
Tersedia **2 varian resmi** di halaman [Releases](https://github.com/FenomanSKY/stay-pro/releases/latest) (minimal Android 8.0 / API 26, R8 optimized, ditandatangani sertifikat rilis permanen):

1. **`Stay-Pro-v1.3.0-android-standard.apk` — Edisi Standard (Disarankan untuk Unduh Langsung di HP Indonesia):**
   - **Bebas blokir otomatis Google Play Protect *Enhanced Fraud Protection*** karena **0 `BIND_ACCESSIBILITY_SERVICE`** dan **0 `SYSTEM_ALERT_WINDOW`**.
   - Menggunakan izin resmi Android **Akses Penggunaan (`PACKAGE_USAGE_STATS` / `UsageStatsManager`)** untuk mengestimasi jumlah scroll TikTok, YouTube Shorts, dan Instagram Reels harian secara akurat tanpa *double-count*, lengkap dengan notifikasi 80%/100%, MMORPG Quest E–S, Focus Mode, Kalender 7 Hari, & Sinkronisasi 1-Klik Google Drive (`appDataFolder`) dengan Windows.
   - Cara pasang: unduh langsung dari browser HP → ketuk pasang → login Google → aktifkan **Akses Penggunaan (Usage Access)** untuk Stay Pro.
2. **`Stay-Pro-v1.3.0-android-full.apk` — Edisi Full (Accessibility + Floating HUD Per-Video Unik):**
   - Menyertakan **Floating Live Scroll Counter HUD** (`TYPE_ACCESSIBILITY_OVERLAY`) yang menghitung **per video unik (anti bolak-balik `+0`)** dan layar pemblokir instan di atas TikTok/Shorts/Reels (ruang lingkup `android:packageNames` ketat).
   - Karena kebijakan Play Protect Indonesia memblokir *sideload* browser untuk APK ber-`AccessibilityService`, pasang Edisi Full lewat jalur resmi developer **ADB USB / Wireless Debugging** menggunakan [`Android/install-to-phone.ps1`](./Android/install-to-phone.ps1), atau lihat [`docs/PLAY-PROTECT-APPEAL.md`](./docs/PLAY-PROTECT-APPEAL.md).

Panduan lengkap & build dari sumber: [`Android/README.md`](./Android/README.md) | [`docs/PLAY-PROTECT-APPEAL.md`](./docs/PLAY-PROTECT-APPEAL.md)

### Windows (`Stay Pro.exe` + Browser Extension MV3)
1. Unduh **`Stay-Pro-v1.2.0-windows.exe`** (aplikasi Desktop native Tauri 2) dan **`Stay-Pro-v1.2.0-extension.zip`** dari halaman [Releases](https://github.com/FenomanSKY/stay-pro/releases/latest).
2. Ekstrak **`Stay-Pro-v1.2.0-extension.zip`**, buka `chrome://extensions` (Chrome / Edge / Brave), aktifkan **Developer mode**, klik **Load unpacked**, lalu pilih folder hasil ekstrak.
3. Jalankan **`Stay-Pro-v1.2.0-windows.exe`**, salin **Token Lokal** di tab **Koneksi**, lalu tempel pada popup ekstensi browser. Status **Ekstensi aktif** akan menyala otomatis.

Panduan lengkap & pengujian: [`Windows/README.md`](./Windows/README.md)

---

## Struktur Proyek

```text
Stay Pro/
├── Android/         # Aplikasi Android native (Kotlin + Jetpack Compose + AccessibilityService)
├── Windows/
│   ├── desktop/     # Software desktop native Windows (Tauri 2: Rust + Vite/TypeScript + SQLite)
│   └── extension/   # Browser Extension Manifest V3 (Floating HUD + anti bolak-balik)
├── assets/          # Paket aset resmi Maskot Sora (11 SVG + manifest)
├── docs/            # PRD, Arsitektur, Roadmap v1–v4, Changelog, & halaman privasi
└── supabase/        # Skema SQL opsional (referensi self-host)
```

---

## Lisensi

Dirilis di bawah lisensi [MIT](./LICENSE).
