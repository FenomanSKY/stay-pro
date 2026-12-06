<!-- [Diubah oleh Gemini - 2026-12-07] README root open-source Stay Pro untuk GitHub -->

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

### Android (`Stay Pro.apk`)
1. Unduh **`Stay-Pro-v1.1.0-android.apk`** dari halaman [Releases](https://github.com/FenomanSKY/stay-pro/releases/latest) langsung di HP Android Anda (minimal Android 8.0 / API 26).
2. Pasang APK (izinkan *Install unknown apps* bila diminta).
3. Buka **Stay Pro** → login 1-klik Google Drive (atau *Lanjut Mode Lokal*) → aktifkan **Stay Pro — Sensor Anti-Doomscrolling** di Pengaturan Aksesibilitas agar overlay & penghitung scroll TikTok/Shorts/Reels berjalan otomatis.

Panduan lengkap & build dari sumber: [`Android/README.md`](./Android/README.md)

### Windows (`Stay Pro.exe` + Browser Extension MV3)
1. Unduh biner desktop **`Stay Pro.exe`** (Tauri 2 native) dan ekstensi browser **`Windows/extension/`** (Chrome / Edge / Brave — *Developer mode* → *Load unpacked*).
2. Jalankan **Stay Pro Desktop**, salin **Token Lokal** di tab **Koneksi**, lalu tempel di popup ekstensi browser.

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
