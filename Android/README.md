<!-- [Diubah oleh Gemini - 2026-12-07] Panduan memasang, login 1-klik Google Drive, Floating Live Scroll Counter Overlay anti bolak-balik, dan membangun Stay Pro Android v1.1 -->

# Stay Pro — Aplikasi Android (Kotlin + Jetpack Compose)

Aplikasi Android native **Stay Pro** (`com.staypro.android`, minimal Android 8.0 / API 26) yang tersinkron **1:1 secara gratis & bebas bentrok** dengan **Stay Pro Desktop Windows** melalui folder tersembunyi **`appDataFolder`** di Google Drive pribadi Anda.

## Fitur Utama v1.1
- **Floating Live Scroll Counter Overlay (`ScrollCounterOverlayManager`):** Muncul otomatis di pojok kanan atas saat membuka **aplikasi native** maupun **website di browser Android** (Chrome, Brave, Edge, Firefox, Samsung Internet, Opera, Kiwi) pada **TikTok**, **YouTube Shorts**, dan **Instagram Reels**. Menampilkan total scroll harian vs batas, jumlah video unik sesi & ditonton hari ini, *progress bar* warna dinamis (hijau → kuning 80% → merah batas tercapai), tombol *minimize* (`−`/`+`) ke pil mungil, bisa digeser agar tidak menutup tombol video, dan otomatis menghilang begitu keluar dari feed atau masuk ke Stay Pro.
- **Sensor Anti-Doomscrolling Per-Video Unik & Anti Bolak-Balik (`AccessibilityService`):** Setiap video diidentifikasi dari ID video URL atau tanda tangan kreator + caption yang benar-benar tampil di layar (`bounds > 2 px`, *direct O(1) `url_bar` lookup*). Jika pengguna scroll bolak-balik ke video yang sudah pernah ditonton hari itu, hitungan **tidak bertambah (`+0`)** dan HUD menampilkan lencana emas **`Video sama · tidak dihitung (+0)`** (*cooldown* anti-spam **650 ms**).
- **Peringatan 80% & Layar Pemblokir Penuh (`BlockerOverlayActivity`):** Memberi notifikasi lembut saat 80% kuota gabungan (Android + Windows) terpakai, serta menahan akses dan menampilkan **Maskot Sora** + 1 **Aktivitas Pengganti berhadiah XP** saat batas harian habis atau **Focus Mode** aktif.
- **Sistem MMORPG Quest Rank E–S, Daily EXP Bar, & Level Sora:** Identik 1:1 dengan Windows (`E Ringan +15 XP` s.d. `S Boss +150 XP`, buku besar `xp_ledger` anti-exploit, kurva level `100 + (L-1)*50`).
- **Kalender Bulanan & Analitik 7 Hari Terpadu:** Menampilkan riwayat **Berapi-api / Api Sedang / Membeku 1–3 hari / Abu Gosong**, grafik batang gabungan Android vs Windows, catatan per tanggal, & agenda mendatang.
- **Onboarding Login Terarah & Panel Transparansi Data:** 1-Klik **"Masuk dengan Google"** (`appDataFolder` + sinkronisasi otomatis tiap 15 menit via `WorkManager`) serta **`Cadangkan JSON` / `Pulihkan JSON`** lokal.

---

## Cara Memasang di HP Android
1. Salin berkas **[Stay Pro.apk](../Stay%20Pro.apk)** dari folder paling depan proyek ke HP Android Anda (lewat kabel USB, WhatsApp/Telegram, atau Google Drive) lalu pasang (izinkan *Install unknown apps* bila diminta).
2. Buka **Stay Pro** → pada layar **Onboarding Langkah 1**, tap **`Masuk dengan Google`** menggunakan akun Google yang sama dengan Windows Anda.
3. Pada **Langkah 2**, pilih preset target harian lalu tap **`Buka Pengaturan Aksesibilitas`** → aktifkan **Stay Pro — Sensor Anti-Doomscrolling** agar sensor TikTok/Shorts/Reels bekerja otomatis.
4. *(Opsional untuk pemblokir penuh)* Di tab **Koneksi**, tap **`Izin Overlay`** agar layar pemblokir Sora selalu muncul mulus di atas aplikasi lain.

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
