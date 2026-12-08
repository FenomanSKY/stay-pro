<!-- [Diubah oleh Gemini - 2026-12-08] Memperbarui panduan Android Dual-Edition v1.3.0 (Standard bebas Play Protect via UsageStatsManager + Full Accessibility HUD) -->

# Stay Pro — Aplikasi Android (Kotlin + Jetpack Compose)

Aplikasi Android native **Stay Pro** (`com.staypro.android`, minimal Android 8.0 / API 26) yang tersinkron **1:1 secara gratis & bebas bentrok** dengan **Stay Pro Desktop Windows** melalui folder tersembunyi **`appDataFolder`** di Google Drive pribadi Anda.

## Dual-Edition Signed Release v1.3.0 (`standard` vs `full`)
Mulai **v1.3.0**, Stay Pro Android dibangun dari 1 basis kode ke dalam **2 Product Flavor Gradle** yang sama-sama ditandatangani sertifikat rilis permanen (`CN=Stay Pro Open Source, OU=FenomanSKY`, R8 optimized, `debuggable=false`):

| Fitur | **Edisi Standard** (`Stay-Pro-v1.3.0-android-standard.apk`, `1,58 MB`) | **Edisi Full** (`Stay-Pro-v1.3.0-android-full.apk`, `1,60 MB`) |
|---|---|---|
| **Instalasi Langsung dari Browser HP Indonesia** | **Lolos Google Play Protect** (0 `BIND_ACCESSIBILITY_SERVICE`, 0 `SYSTEM_ALERT_WINDOW`, 0 kelas Accessibility di DEX) | Diblokir *sideload* browser di Indonesia; pasang lewat jalur resmi ADB (`install-to-phone.ps1`) |
| **Metode Deteksi Scroll** | **`UsageStatsManager` (`PACKAGE_USAGE_STATS`)** — mengonversi durasi foreground harian TikTok (`15 dtk/video`), IG Reels (`25 dtk`), & YT Shorts (`45 dtk`) via `UsageStatsEstimator` anti *double-count* | **`DoomscrollAccessibilityService`** (dibatasi ketat `android:packageNames`) — hitung **per video unik** + anti bolak-balik (`+0`) |
| **Floating Live HUD & Blocker Penuh** | Notifikasi lembut 80% & batas tercapai 100% + sinkron durasi manual/otomatis tiap 15 mnt | **Floating Live Scroll Counter HUD** (`TYPE_ACCESSIBILITY_OVERLAY`) + layar pemblokir Sora otomatis |
| **MMORPG Quest E–S, Focus Mode, Kalender 7 Hari, Google Drive Sync (`appDataFolder`)** | **100% Lengkap & Identik** | **100% Lengkap & Identik** |

## Ringkasan Fitur & Penguatan Keamanan v1.3.0
- **Signed Release APK R8 (`debuggable=false`):** Ditandatangani dengan sertifikat rilis permanen (`CN=Stay Pro Open Source, OU=FenomanSKY`) — bukan build debug.
- **Izin Minimal & Ruang Lingkup Ketat:** Izin `SYSTEM_ALERT_WINDOW` dihapus di kedua edisi. Pada **Edisi Standard**, seluruh kelas `AccessibilityService` dan `accessibility_service_config.xml` dipisahkan ke source set `src/full/` sehingga 0 jejak Accessibility masuk ke DEX Standard. Pada **Edisi Full**, `android:packageNames` dibatasi ketat hanya pada TikTok, YouTube, Instagram, browser mobile, & Stay Pro, lengkap dengan *watchdog* auto-hide 900 ms.
- **Floating Live Scroll Counter Overlay (Edisi Full — `ScrollCounterOverlayManager`):** Muncul otomatis di pojok kanan atas saat membuka **aplikasi native** maupun **website di browser Android** (Chrome, Brave, Edge, Firefox, Samsung Internet, Opera, Kiwi) pada **TikTok**, **YouTube Shorts**, dan **Instagram Reels**. Menampilkan total scroll harian vs batas, jumlah video unik sesi & ditonton hari ini, *progress bar* warna dinamis (hijau → kuning 80% → merah batas tercapai), tombol *minimize* (`−`/`+`) ke pil mungil, bisa digeser, dan anti bolak-balik (`Video sama · tidak dihitung (+0)`).
- **Peringatan 80% & Layar Pemblokir / Notifikasi:** Memberi notifikasi lembut saat 80% kuota gabungan (Android + Windows) terpakai; pada Edisi Full juga menahan akses feed dengan **Maskot Sora** + 1 **Aktivitas Pengganti berhadiah XP** saat batas harian habis atau **Focus Mode** aktif.
- **Sistem MMORPG Quest Rank E–S, Daily EXP Bar, & Level Sora:** Identik 1:1 dengan Windows (`E Ringan +15 XP` s.d. `S Boss +150 XP`, buku besar `xp_ledger` anti-exploit, kurva level `100 + (L-1)*50`).
- **Kalender Bulanan & Analitik 7 Hari Terpadu:** Menampilkan riwayat **Berapi-api / Api Sedang / Membeku 1–3 hari / Abu Gosong**, grafik batang gabungan Android vs Windows, catatan per tanggal, & agenda mendatang.
- **Onboarding Login Terarah & Panel Transparansi Data:** 1-Klik **"Masuk dengan Google"** (`appDataFolder` + sinkronisasi otomatis tiap 15 menit via `WorkManager`) serta **`Cadangkan JSON` / `Pulihkan JSON`** lokal.

---

## Cara Memasang di HP Android

### Opsi 1 — Unduh Langsung di Browser HP (Edisi Standard, Bebas Play Protect — Disarankan)
1. Unduh **`Stay-Pro-v1.3.0-android-standard.apk`** dari [GitHub Releases](https://github.com/FenomanSKY/stay-pro/releases/latest) (atau salin **[Stay Pro (Standard).apk](../Stay%20Pro%20(Standard).apk)**).
2. Ketuk berkas APK di HP untuk memasang secara normal.
3. Buka **Stay Pro** → **Langkah 1**: tap **`Masuk dengan Google`** dengan akun yang sama dengan Windows → **Langkah 2**: tap **`Buka Akses Penggunaan (Usage Access)`** lalu aktifkan **Stay Pro**.

### Opsi 2 — Pasang Edisi Full (Floating HUD Per-Video) via ADB 1-Klik dari PC
> **Catatan Google Play Protect Indonesia (*Enhanced Fraud Protection*):** Karena Edisi Full mendeklarasikan `BIND_ACCESSIBILITY_SERVICE`, *sideload* langsung dari browser di HP Indonesia akan diblokir otomatis oleh Play Protect. Gunakan jalur developer resmi **ADB (`install-to-phone.ps1`)** di bawah ini (USB atau Wi-Fi tanpa kabel), atau lihat panduan banding resmi di [`docs/PLAY-PROTECT-APPEAL.md`](../docs/PLAY-PROTECT-APPEAL.md).
```powershell
# 1. Aktifkan USB Debugging (+ 'Instal melalui USB' khusus Xiaomi/MIUI), colok kabel USB & izinkan pop-up di HP:
& "D:\Project Engineering\Stay Pro\Android\install-to-phone.ps1"

# Jika sebelumnya sudah terpasang versi Debug lama:
& "D:\Project Engineering\Stay Pro\Android\install-to-phone.ps1" -ReplaceDebug
```

---

## Cara Jalankan & Update Cepat di Android Emulator (Panel Emulator Orca)
Emulator `medium_phone` (Android 16 / API 36 + Google Play) sudah terpasang di mesin ini dan langsung terbaca oleh **panel Emulator bawaan Orca**:
```powershell
# 1. Jalankan / sambungkan emulator ke Orca & pasang Stay Pro.apk terbaru:
& "D:\Project Engineering\Stay Pro\Android\run-emulator.ps1"

# 2. Setelah mengubah kode/fitur Android — otomatis test JVM + build APK + salin ke root + delta-install & buka ulang di emulator:
& "D:\Project Engineering\Stay Pro\Android\run-emulator.ps1" -Rebuild
```

---

## Cara Build Ulang & Menjalankan Unit Test
```powershell
# Otomatis mendeteksi JDK 17, Android SDK, keystore rilis, dan Downloads\client_secret*.json (hanya di memori saat build),
# menjalankan seluruh unit test JVM pada kedua flavor, membangun & memverifikasi Signed Release APK Standard + Full,
# lalu menyalin ke root sebagai 'Stay Pro (Standard).apk' dan 'Stay Pro.apk':
& "D:\Project Engineering\Stay Pro\Android\build-apk.ps1"
```
