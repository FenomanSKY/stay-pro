<!-- [Diubah oleh Gemini - 2026-12-08] Panduan Signed Release APK v1.2.1, ruang lingkup ketat AccessibilityService, pemasangan resmi ADB (USB/Wi-Fi), & panduan Play Protect Appeal -->

# Stay Pro — Aplikasi Android (Kotlin + Jetpack Compose)

Aplikasi Android native **Stay Pro** (`com.staypro.android`, minimal Android 8.0 / API 26) yang tersinkron **1:1 secara gratis & bebas bentrok** dengan **Stay Pro Desktop Windows** melalui folder tersembunyi **`appDataFolder`** di Google Drive pribadi Anda.

## Fitur & Penguatan Keamanan v1.2.1
- **Signed Release APK (`1,6 MB`, R8 Optimized, `debuggable=false`):** Ditandatangani dengan sertifikat rilis permanen (`CN=Stay Pro Open Source, OU=FenomanSKY`) — bukan build debug.
- **Izin Minimal & Ruang Lingkup Ketat (`android:packageNames`):** Izin `SYSTEM_ALERT_WINDOW` telah dihapus sepenuhnya (Floating HUD memakai `TYPE_ACCESSIBILITY_OVERLAY` bawaan). `DoomscrollAccessibilityService` dibatasi ketat di XML hanya pada TikTok, YouTube, Instagram, browser mobile, & Stay Pro (tidak pernah menerima event dari aplikasi bank, pesan, SMS, atau pengelola kata sandi), lengkap dengan *watchdog* auto-hide saat pindah ke Home/aplikasi lain.
- **Floating Live Scroll Counter Overlay (`ScrollCounterOverlayManager`):** Muncul otomatis di pojok kanan atas saat membuka **aplikasi native** maupun **website di browser Android** (Chrome, Brave, Edge, Firefox, Samsung Internet, Opera, Kiwi) pada **TikTok**, **YouTube Shorts**, dan **Instagram Reels**. Menampilkan total scroll harian vs batas, jumlah video unik sesi & ditonton hari ini, *progress bar* warna dinamis (hijau → kuning 80% → merah batas tercapai), tombol *minimize* (`−`/`+`) ke pil mungil, bisa digeser agar tidak menutup tombol video, dan otomatis menghilang begitu keluar dari feed atau masuk ke Stay Pro.
- **Sensor Anti-Doomscrolling Per-Video Unik & Anti Bolak-Balik (`AccessibilityService`):** Setiap video diidentifikasi dari ID video URL atau tanda tangan kreator + caption yang benar-benar tampil di layar (`bounds > 2 px`, *direct O(1) `url_bar` lookup*). Jika pengguna scroll bolak-balik ke video yang sudah pernah ditonton hari itu, hitungan **tidak bertambah (`+0`)** dan HUD menampilkan lencana emas **`Video sama · tidak dihitung (+0)`** (*cooldown* anti-spam **650 ms**).
- **Peringatan 80% & Layar Pemblokir Penuh (`BlockerOverlayActivity`):** Memberi notifikasi lembut saat 80% kuota gabungan (Android + Windows) terpakai, serta menahan akses dan menampilkan **Maskot Sora** + 1 **Aktivitas Pengganti berhadiah XP** saat batas harian habis atau **Focus Mode** aktif.
- **Sistem MMORPG Quest Rank E–S, Daily EXP Bar, & Level Sora:** Identik 1:1 dengan Windows (`E Ringan +15 XP` s.d. `S Boss +150 XP`, buku besar `xp_ledger` anti-exploit, kurva level `100 + (L-1)*50`).
- **Kalender Bulanan & Analitik 7 Hari Terpadu:** Menampilkan riwayat **Berapi-api / Api Sedang / Membeku 1–3 hari / Abu Gosong**, grafik batang gabungan Android vs Windows, catatan per tanggal, & agenda mendatang.
- **Onboarding Login Terarah & Panel Transparansi Data:** 1-Klik **"Masuk dengan Google"** (`appDataFolder` + sinkronisasi otomatis tiap 15 menit via `WorkManager`) serta **`Cadangkan JSON` / `Pulihkan JSON`** lokal.

---

## Cara Memasang di HP Android
> **Catatan Google Play Protect Indonesia (*Enhanced Fraud Protection*):** Karena Stay Pro menggunakan `AccessibilityService` (untuk menghitung scroll per video unik TikTok/Shorts/Reels), pemasangan APK *sideload* langsung dari browser di HP Indonesia dapat diblokir otomatis oleh Play Protect. Gunakan jalur developer resmi lewat **ADB (`install-to-phone.ps1`)** di bawah ini (USB atau Wi-Fi tanpa kabel, tanpa perlu mematikan Play Protect), atau lihat panduan pengajuan banding resmi di [`docs/PLAY-PROTECT-APPEAL.md`](../docs/PLAY-PROTECT-APPEAL.md).

### Opsi 1 — Pasang 1-Klik via ADB dari PC (Disarankan)
```powershell
# 1. Aktifkan USB Debugging di HP, colok kabel USB & izinkan pop-up di layar HP, lalu jalankan:
& "D:\Project Engineering\Stay Pro\Android\install-to-phone.ps1"

# Jika sebelumnya sudah terpasang versi Debug lama:
& "D:\Project Engineering\Stay Pro\Android\install-to-phone.ps1" -ReplaceDebug
```
### Opsi 2 — Sideload APK Langsung
1. Unduh **`Stay-Pro-v1.2.1-android.apk`** dari GitHub Releases atau salin **[Stay Pro.apk](../Stay%20Pro.apk)**.
2. Buka **Stay Pro** → pada layar **Onboarding Langkah 1**, tap **`Masuk dengan Google`** menggunakan akun Google yang sama dengan Windows Anda.
3. Pada **Langkah 2**, pilih preset target harian lalu tap **`Buka Pengaturan Aksesibilitas`** → aktifkan **Stay Pro — Sensor Anti-Doomscrolling** agar sensor & Floating HUD TikTok/Shorts/Reels bekerja otomatis (tanpa perlu izin Overlay tambahan).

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
# Otomatis mendeteksi JDK 17, Android SDK, dan Downloads\client_secret*.json (hanya di memori saat build),
# menjalankan seluruh unit test JVM, membangun APK, dan menyalinnya ke D:\Project Engineering\Stay Pro\Stay Pro.apk:
& "D:\Project Engineering\Stay Pro\Android\build-apk.ps1"
```
