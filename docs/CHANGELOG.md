<!-- [Diubah oleh Gemini - 2026-12-08] Menambahkan rilis Android Dual-Edition v1.3.0 (Standard bebas Google Play Protect via UsageStatsManager + Full Accessibility HUD) -->

# Changelog & Log Keputusan — Stay Pro

Catat setiap perubahan penting, keputusan desain, dan kemajuan implementasi di sini (terbaru di paling atas).

---

## 2026-12-08 — Rilis Android Dual-Edition v1.3.0: Edisi Standard (Bebas Google Play Protect via `UsageStatsManager`) + Edisi Full (`AccessibilityService` + Floating HUD) `[Gemini]`

### Keputusan Arsitektur (Opsi 2 User)
- Karena *Google Play Protect Enhanced Fraud Protection* di Indonesia secara otomatis memblokir *sideload* browser untuk APK apa pun yang mendeklarasikan `BIND_ACCESSIBILITY_SERVICE` (termasuk HP Xiaomi MIUI yang menahan `adb install` dengan `INSTALL_FAILED_USER_RESTRICTED` bila *Instal melalui USB* nonaktif), Stay Pro Android kini dirilis dalam **2 Product Flavor Gradle** dari 1 basis kode (`versionCode = 4`, `versionName = "1.3.0"`):
  1. **`standard` (`Stay-Pro-v1.3.0-android-standard.apk`, `1,58 MB`):** **0 `BIND_ACCESSIBILITY_SERVICE`**, **0 `SYSTEM_ALERT_WINDOW`**, dan **0 kelas `AccessibilityService` di DEX** — memakai izin resmi Android `PACKAGE_USAGE_STATS` (`UsageStatsManager`) agar dapat diunduh & dipasang langsung dari browser HP Indonesia tanpa blokir otomatis Play Protect.
  2. **`full` (`Stay-Pro-v1.3.0-android-full.apk`, `1,60 MB`):** Edisi lengkap dengan `DoomscrollAccessibilityService` (ruang lingkup `android:packageNames` ketat), Floating Live Scroll Counter HUD (`TYPE_ACCESSIBILITY_OVERLAY`, hitung per video unik anti bolak-balik), dan `BlockerOverlayActivity` untuk pemasangan via ADB / Play Protect Appeal.

### Perubahan Utama (`superpowers` TDD RED→GREEN)
- **Mesin Estimasi UsageStats Anti Double-Count (`Android/app/src/main/java/com/staypro/android/engine/UsageStatsEstimator.kt`):**
  - Fungsi murni `aggregateForegroundSecondsByPlatform` & `computeDelta` yang mengonversi durasi foreground harian TikTok (`15 dtk/video`), Instagram Reels (`25 dtk/video`), dan YouTube Shorts (`45 dtk/video`) menjadi delta scroll tanpa pernah menghitung ganda saat disinkronkan berulang kali.
- **Pemisahan Source Set & Manifest per Flavor (`Android/app/build.gradle.kts`, `src/main/`, `src/standard/`, `src/full/`):**
  - Memindahkan `DoomscrollAccessibilityService.kt`, `ScrollCounterOverlayManager.kt`, `BlockerOverlayActivity.kt`, dan `res/xml/accessibility_service_config.xml` sepenuhnya ke `src/full/` sehingga 0 referensi `AccessibilityService` masuk ke DEX Edisi Standard.
  - Memisahkan `PlatformSensorBridge.kt` per flavor (`src/standard/` membaca `AppOpsManager.OPSTR_GET_USAGE_STATS` & `UsageStatsManager.queryUsageStats` → `StayProDatabase.recordAndroidScroll` + notifikasi 80%/100%; `src/full/` menghubungkan ke `DoomscrollAccessibilityService`).
  - Memperbarui `MainActivity.kt`, `StayProViewModel.kt` (`syncUsageNow()`), `SyncWorker.kt`, `OnboardingScreen.kt`, dan `SettingsScreen.kt` (tombol `Sync Durasi` & badge edisi pada Edisi Standard).
  - Memperbarui `Android/build-apk.ps1` untuk otomatis menguji & merakit kedua Signed Release APK (`Stay Pro (Standard).apk` & `Stay Pro.apk`) serta melakukan *hard-assert* audit `0 BIND_ACCESSIBILITY_SERVICE / 0 SYSTEM_ALERT_WINDOW` pada APK Standard.

### Verifikasi & Bukti Nyata
- **Unit Test JVM (`StayProEngineTest`, termasuk test #16 `UsageStatsEstimator`):** **16 / 16 PASS** pada flavor `standard` DAN **16 / 16 PASS** pada flavor `full` (`0` failures, `0` errors) + `lintVitalStandardRelease` & `lintVitalFullRelease` lolos.
- **Audit Biner & Manifest (`apksigner`, `aapt2`, `R8 mapping`, `ZipFile`):**
  - `Stay Pro (Standard).apk` (`1,58 MB`, SHA-256 `674279ed9ea9027d00388f2e1ca84f94f6f1580b00ca9b3d9370ac9c75164320`): `versionCode=4`, `versionName=1.3.0-standard`, `HAS_DEBUGGABLE=False`, `HAS_ACCESSIBILITY=False`, `HAS_SYSTEM_ALERT_WINDOW=False`, `HAS_PACKAGE_USAGE_STATS=True`, **0 kelas Accessibility Stay Pro di R8 mapping**, **11/11 SVG Sora utuh**.
  - `Stay Pro.apk` (`1,60 MB`, SHA-256 `07296e25b983082f503dbbdff2db2fa033992f6158383118e31867495c5edcc5`): `versionCode=4`, `versionName=1.3.0`, `HAS_DEBUGGABLE=False`, `HAS_ACCESSIBILITY=True`, `HAS_SYSTEM_ALERT_WINDOW=False`, **11/11 SVG Sora utuh**.
  - Kedua APK terverifikasi `apksigner verify --print-certs` dengan sertifikat rilis permanen yang sama (`f21e4289902f8671653c0800cf0da0d3784d232c33eb6333c673a1595171ff3c`).
- **Uji Live Emulator R8 (`emulator-5554`):** Kedua Signed Release APK terpasang bersih (`Success`), cold start mulus (`standard`: `2,9 s`, `PID 1963`; `full`: `4,3 s`, `PID 2799`), **`0 FATAL EXCEPTION`**, 10 komponen Jetpack Compose Onboarding terverifikasi via `uiautomator dump`, dan screenshot visual lulus inspeksi.

---

## 2026-12-08 — Penguatan Keamanan Android v1.2.1 (Signed Release APK, Izin Minimal, `android:packageNames` Ketat) + ADB Installer & Panduan Google Play Protect Appeal `[Gemini]`

### Akar Masalah Blokir Google Play Protect Indonesia
- Google Play Protect *Enhanced Fraud Protection* (aktif di Indonesia sejak Feb 2025) memblokir otomatis APK *sideload* dari browser/File Manager yang mendeklarasikan `BIND_ACCESSIBILITY_SERVICE`, diperburuk oleh APK v1.2.0 sebelumnya yang masih berupa `app-debug.apk` (`debuggable=true` + debug keystore), masih menyertakan `SYSTEM_ALERT_WINDOW`, dan belum membatasi `android:packageNames`.

### Perbaikan & Peningkatan (`superpowers` TDD RED→GREEN)
- **Signed Release APK R8 (`Android/app/build.gradle.kts`, `Android/app/proguard-rules.pro`, `Android/build-apk.ps1`):**
  - Upgrade ke `versionCode = 3`, `versionName = "1.2.1"`, `isMinifyEnabled = true`, `isShrinkResources = true`, `debuggable = false`, dengan penandatanganan keystore rilis permanen di luar Git (`%USERPROFILE%\.staypro-keys\staypro-release.jks`, sertifikat `CN=Stay Pro Open Source, OU=FenomanSKY`, SHA-256 `f21e4289902f8671653c0800cf0da0d3784d232c33eb6333c673a1595171ff3c`).
  - Ukuran APK menyusut **91%** dari `17,81 MB` → **`1,6 MB`** (seluruh 11 SVG Sora tetap utuh, aturan R8 keep WorkManager/Room `WorkDatabase_Impl` & `kotlinx.serialization` terverifikasi live).
- **Hapus Izin `SYSTEM_ALERT_WINDOW` (`AndroidManifest.xml`, `ScrollCounterOverlayManager.kt`, `SettingsScreen.kt`):**
  - Menghapus deklarasi `SYSTEM_ALERT_WINDOW` dan tombol `Izin Overlay` yang tak terpakai karena Floating HUD sudah menggunakan `TYPE_ACCESSIBILITY_OVERLAY` murni.
- **Ruang Lingkup Ketat `android:packageNames` + Watchdog Auto-Hide (`accessibility_service_config.xml`, `ScrollDebouncer.kt`, `DoomscrollAccessibilityService.kt`, `strings.xml`):**
  - Membatasi event AccessibilityService secara ketat di XML hanya pada TikTok, YouTube, Instagram, browser mobile, dan Stay Pro sendiri (tidak pernah menerima event dari aplikasi perbankan, pesan, SMS, atau pengelola kata sandi).
  - Menambahkan `TargetAppClassifier.MONITORED_PACKAGES`, `shouldKeepOverlayVisibleForActiveRoot(...)`, dan watchdog 900 ms (aktif hanya saat HUD tampil) agar Floating HUD tetap otomatis menghilang ketika pengguna keluar ke Home atau aplikasi non-target.
- **Skrip ADB 1-Klik & Panduan Banding Resmi (`Android/install-to-phone.ps1`, `docs/PLAY-PROTECT-APPEAL.md`):**
  - Menambahkan `Android/install-to-phone.ps1` (USB / Wireless Debugging, mendukung `-ReplaceDebug`) dan dokumen siap salin `docs/PLAY-PROTECT-APPEAL.md` berisi fingerprint sertifikat, hash APK, dan teks pengajuan banding Google Play Protect.

### Verifikasi & Bukti Nyata
- **Unit Test JVM (`StayProEngineTest`):** **15 / 15 PASS** (`0` failures, `0` errors) + `lintVitalRelease` lolos.
- **Verifikasi Biner Rilis:** `apksigner verify --print-certs` valid (`CN=Stay Pro Open Source`), `aapt2 dump badging` & `permissions` memastikan `HAS_DEBUGGABLE=False`, `0` `SYSTEM_ALERT_WINDOW`, dan `11/11` SVG Sora terpaket.
- **PowerShell 5.1 AST:** `Android/build-apk.ps1` dan `Android/install-to-phone.ps1` **0 error**.

---

## 2026-12-07 — Pengembangan Windows Desktop v1.2 & Browser Extension MV3 v0.2 + Rilis Publik GitHub (`FenomanSKY/stay-pro`) `[Gemini]`

### 1. Pengembangan Aplikasi Desktop Windows (`Windows/desktop/`)
- **Jembatan 2-Arah Loopback (`loopback.rs`, `db.rs`):**
  - Menambahkan endpoint **`POST /v1/focus`** (`start` / `finish` / `cancel`) dan **`POST /v1/claim-activity`** (`{ id }`) sehingga Browser Extension dapat mengontrol Focus Mode serta mencatat klaim XP aktivitas pengganti secara *real-time* langsung ke SQLite Desktop dan memicu refresh UI otomatis.
  - Memperkaya `ExtensionStateResponse` dengan rincian platform (`tiktok_scroll`, `yt_shorts_scroll`, `ig_reels_scroll`), `focus_remaining_sec`, level/EXP RPG harian (`rpg_level`, `rpg_title`, `daily_exp_earned`, `daily_exp_target`), serta `custom_blocked_domains`.
  - Menambahkan pelacakan *heartbeat* koneksi Extension (`record_extension_heartbeat()`, `extension_connected` ≤ 120 dtk, `extension_last_seen_at`) yang tampil sebagai indikator hijau **Ekstensi aktif** di footer sidebar dan kartu Pairing tab **Koneksi**, lengkap dengan tombol **`Folder`** (`open_extension_folder`).
- **Situs Distraksi Kustom (`db.rs`, `lib.rs`, `ui.ts`, `main.ts`, `styles.css`):**
  - Menambahkan normalisasi domain aman (`normalize_domain`, maks 30 domain, deduplikasi) + IPC `update_custom_blocked_domains` + UI ringkas di tab **Koneksi** (form input, chip hapus `×`, dan preset 1-klik `x.com`, `reddit.com`, `facebook.com`, `twitch.tv`) tetap *fit 100vh* (`0` scroll luar di `1120×740`, `1440×860`, `1920×1040`).
- **Konsistensi Perbaikan Microcopy `Api sedang` (`db.rs`, `api.ts`):**
  - Menyamakan perilaku dengan Android v1.1: ketika `total_scroll > daily_scroll_limit` namun quest selesai menahan status `Api sedang`, microcopy Sora menjelaskan secara akurat bahwa batas scroll terlampaui.
- **Pembersihan & Packaging Otomatis (`Windows/build-release.ps1`):**
  - Menghapus berkas lama tidak terpakai `Windows/desktop/src-tauri/src/sync.rs` (bekas klien Supabase lama sebelum migrasi ke Google Drive `appDataFolder`) serta seluruh artefak build & QA sementara (~5 GB ruang disk dibebaskan).
  - Memperbarui `Windows/build-release.ps1` agar otomatis menjalankan seluruh gerbang test (Extension + Desktop TS + Rust + `clippy -D warnings`), membangun `Stay Pro.exe`, dan mengemas **`Windows/dist/Stay-Pro-Extension.zip`** (22 berkas bersih tanpa folder `tests/`).

### 2. Pengembangan Browser Extension MV3 v0.2 (`Windows/extension/`)
- **Redesign Total Popup ke *Warm Graphite* (`popup.html`, `popup.css`, `popup.js`):**
  - Selaras dengan Desktop & Android (`340px`, 0 scrollbar vertikal/horizontal): menampilkan Sora live + `Lv. X · XP`, kuota scroll + progress bar bertanda 80% + rincian `TikTok · Shorts · Reels`, **Kontrol Focus Mode cepat** (`Fokus 15 mnt` / `Fokus 25 mnt` → hitung mundur live + `Selesai (+XP)` / `Batalkan`), **Toggle Floating Counter HUD** (`Aktif / Sembunyi`), status antrean + `Sync sekarang`, kartu klaim cepat **Side-quest (+XX XP)**, daftar situs kustom aktif, serta panel Pairing `<details>` yang terlipat rapi saat sudah terhubung.
- **Pemblokiran Instan Situs Distraksi Kustom & Klaim XP dari Layar Pemblokir (`manifest.json`, `detector.mjs`, `background.js`, `content.js`):**
  - Menambahkan `normalizeDomain`, `matchCustomBlockedDomain` (mendukung subdomain seperti `old.reddit.com`), dan `shouldBlockPage` di `detector.mjs` (TDD RED→GREEN).
  - Menambahkan broadcast instan `STATE_PUSH` ke semua tab terbuka (`chrome.tabs.query` + `sendMessage`) ketika Focus Mode, toggle HUD, atau daftar situs kustom berubah.
  - Menambahkan tombol **Klaim Aktivitas (`+XX XP`) & Tinggalkan** langsung pada layar pemblokir penuh Sora (`#sp-claim-btn`) dengan konfirmasi XP/Naik Level sebelum menutup halaman.

### Verifikasi & Bukti Nyata
- **Extension MV3:** `node --check` semua skrip (`0` error), `manifest.json` valid, `node --test Windows/extension/tests/detector.test.mjs` → **6 / 6 PASS**.
- **Desktop Windows:** `npm run test:unit` → **10 / 10 PASS**, `tsc --noEmit && vite build` → **0 error**, `cargo test --lib` → **25 / 25 PASS**, `cargo clippy --all-targets -- -D warnings` → **0 warning**, PowerShell 5.1 AST `build-release.ps1` → **0 error**.
- **QA Visual & E2E Chromium CDP:** **0 console errors**, **0 overflow** di `1120×740`, `1440×860`, `1920×1040` (Dark & Light), popup Warm Graphite `340×590` bersih tanpa scrollbar, E2E domain kustom `x.com` terkunci instan + klaim `+15 XP` + toggle HUD TikTok lulus 100%, seluruh 6 screenshot terinspeksi visual via `read_file`.
- **Rilis Native & GitHub:** `Stay Pro.exe` (`14,67 MB`) lulus live smoke test `GET http://127.0.0.1:47821/v1/health` → `{"ok":true,"app":"stay-pro","version":"1.2.0"}`, `Stay-Pro-Extension.zip` (`52,2 KB`, 22 entri bersih), serta diterbitkan di GitHub publik **`https://github.com/FenomanSKY/stay-pro`**.

---

## 2026-12-07 — Floating Live Scroll Counter Overlay & Hitung Per-Video Unik Anti Bolak-Balik (Android + Windows) + 3 Perbaikan Live QA Android (v1.1) `[Gemini]`

### 1. Fitur Baru — Floating Live Scroll Counter HUD & Anti Bolak-Balik Per Video (Lintas OS)
- **Windows Browser Extension MV3 (`Windows/extension/src/detector.mjs`, `content.js`, `background.js`, `manifest.json`, `Windows/README.md`):**
  - Menambahkan **Floating Live Scroll Counter HUD** (Shadow DOM terisolasi) di pojok kanan atas saat membuka **TikTok**, **YouTube Shorts**, atau **Instagram Reels** di browser Windows: menampilkan ikon Sora, total scroll harian (`N / batas`), rincian sesi (`Sesi ini +N video unik · M ditonton`), *progress bar* warna adaptif, dan tombol *minimize* (`−`/`+`) ke pil mungil.
  - Menerapkan pelacakan **per-video unik** dengan daftar video yang sudah ditonton per hari (`rememberedKeys`, auto-reset tiap pergantian tanggal): video pembuka saat masuk feed dicatat (`+0`), video baru unik dihitung `+1`, dan jika pengguna scroll bolak-balik ke video lama maka hitungan **tetap (`+0`)** dengan lencana emas **`Video sama · tidak dihitung (+0)`** (langsung hilang begitu pindah ke video unik baru).
- **Android Native + Browser Mobile (`ScrollDebouncer.kt`, `ScrollCounterOverlayManager.kt`, `DoomscrollAccessibilityService.kt`, `MainActivity.kt`, `accessibility_service_config.xml`, `Android/README.md`):**
  - Menambahkan **Floating Live HUD Overlay** (`TYPE_ACCESSIBILITY_OVERLAY`, dapat digeser & di-minimize ke pil mungil, *progress bar* sudut bulat terbingkai `clipToOutline = true`, auto-hide instan saat berpindah aplikasi atau masuk `MainActivity`).
  - Memperluas detektor agar mencakup **aplikasi native** maupun **website TikTok / YouTube Shorts / Instagram Reels di browser Android** (Chrome, Brave, Edge, Firefox, Samsung Internet, Opera, Kiwi) dengan *direct O(1) `url_bar` lookup* (`findAccessibilityNodeInfosByViewId`), *browser stickiness* saat `url_bar` menyusut sewaktu scroll, dan filter elemen *off-screen* WebView (`isRectActuallyVisible`, menolak node `bounds height == 0`).
  - Menerapkan `VideoSignatureExtractor` + `ScrollDebouncer` anti bolak-balik per video unik per hari (maks 500 entri/hari, cooldown 650 ms) yang langsung tersinkron ke SQLite & Beranda Stay Pro.

### 2. Perbaikan Bug Hasil Live QA & Uji Emulator (Disiplin `superpowers` TDD RED→GREEN)
- **Bug #1 — Cold Start Lambat & `ANR: No response to onStartJob` (`StayProViewModel.kt`, `StayProDatabase.kt`, `MainActivity.kt`):** Memindahkan inisialisasi SQLite & kalender dari *main thread* ke `Dispatchers.IO` dengan *loading placeholder* non-blocking dan mengganti loop 31× query per tanggal menjadi **1 batch query** (`buildCalendarMonthGrid`). Cold start `pm clear` turun dari **`36,6 s` + ANR** menjadi **`10,99 s` (`3,3×` lebih cepat) & `0` ANR**.
- **Bug #2 — Kontradiksi Microcopy `Api sedang` pada `45/40` (`StreakEngine.kt`, `HomeScreen.kt`):** Membedakan pesan `Api sedang` ketika `scrollExceeded == true` (*"Quest hari ini tuntas, tapi batas scroll terlewati. Jaga kuota scroll besok untuk Berapi-api."*) vs aman.
- **Bug #3 — Snackbar Putih Mencolok di Mode Gelap (`MainActivity.kt`):** Mengganti `SnackbarHost` bawaan ke `StayProSnackbarHost` berpalet *Warm Graphite* dengan border halus dan teks terang.
- **Bug #4 & #5 (Uji Live Chrome Emulator) — Self-Overlay Event Loop & Keterlambatan Deteksi `url_bar` (`ScrollDebouncer.kt`, `DoomscrollAccessibilityService.kt`, `ScrollCounterOverlayManager.kt`):**
  - Menambahkan `TargetAppClassifier.isOwnFloatingOverlayEvent(...)` + `IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS` agar `AccessibilityEvent` dari HUD sendiri tidak menutup HUD `0,65 s` kemudian.
  - Menambahkan *direct O(1) `url_bar` lookup* + `selectBestUrlHint(...)` + `isRectActuallyVisible(...)` agar `url_bar` Chrome tidak kalah urutan DFS oleh pohon `WebView` dan slide *off-screen* `height == 0` tersaring bersih.

### Verifikasi & Bukti Nyata
- **Android Unit Tests & APK:** `& "D:\Project Engineering\Stay Pro\Android\build-apk.ps1"` → **14 / 14 PASS** (`TEST-com.staypro.android.StayProEngineTest.xml`, `0` failures, `0` errors), `Stay Pro.apk` (`17,81 MB`) terbarui paling depan.
- **Android Live Emulator (`emulator-5554`, Panel Mobile Emulator Orca):** Terverifikasi langsung lewat **6 screenshot live** (`v4-01..v4-06b`) + `adb logcat` (**`0` crash / `0` ANR**): HUD tampil stabil di TikTok Web Chrome, bertambah `+1` untuk tiap video baru, **menahan `+0` + lencana emas `Video sama · tidak dihitung (+0)` saat scroll bolak-balik**, menghilang otomatis saat masuk `MainActivity`, dan Beranda Stay Pro sinkron langsung (`4 / 40 scroll · Android: 4 · TikTok 4`).
- **Windows Extension Unit Tests & Chromium CDP E2E:** `node --check content.js` & `background.js` `0` error, `node --test Windows/extension/tests/detector.test.mjs` → **4 / 4 PASS**, dan uji E2E Chromium (`chromium-1248`) pada simulasi `https://www.tiktok.com/` → **ALL CHECKS PASSED (`0` console errors, 7 screenshot terinspeksi visual)**: buka HUD, scroll unik, bolak-balik `+0` + lencana kuning, video baru menghapus notice, *minimize* pil, *warning* 80%, dan pemblokir penuh 100%.

---

## 2026-12-06 — Setup Android Emulator (`medium_phone` API 36) di Panel Emulator Bawaan Orca, QA Visual Live, & Skrip Iterasi 1-Klik (`run-emulator.ps1`) `[Gemini]`

### Fitur & Perbaikan Hasil Inspeksi Emulator Live
- **Alur Iterasi 1-Klik Emulator + Orca (`Android/run-emulator.ps1`, `Android/build-apk.ps1`, `Android/README.md`):**
  - Membuat AVD **`medium_phone`** (Android 16 / API 36 + Google Play `x86_64`, akselerasi perangkat keras **WHPX** aktif) dan menyambungkannya langsung ke **panel Emulator bawaan Orca** (`orca emulator attach`).
  - Memperbarui `Android/run-emulator.ps1` (`-Rebuild`) agar otomatis menjalankan unit test JVM + build APK + menyalin ke `Stay Pro.apk` di root + menyambungkan emulator ke Orca + **Delta Install** (hemat `97,11%` transfer: `530 KB` patch vs `17,92 MB` APK penuh) + membuka `MainActivity`.
  - Menggabungkan `testDebugUnitTest assembleDebug` dalam 1 pemanggilan Gradle di `Android/build-apk.ps1` untuk memangkas waktu *rebuild* iterasi.
- **4 Perbaikan UI Nyata dari QA Visual Emulator:**
  - `Theme.kt`: Menyinkronkan kontras ikon *status bar* & *navigation bar* secara otomatis via `WindowCompat.getInsetsController` (`isAppearanceLightStatusBars = !darkTheme`) dan menimpa seluruh token `secondaryContainer`/`surfaceContainer` Material 3 agar tidak pernah memunculkan warna ungu bawaan.
  - `ActivitiesScreen.kt` & `HomeScreen.kt`: Menyelaraskan warna `FilterChip` (kategori Aktivitas & tombol Prioritas) dengan palet **Warm Graphite / Warm Paper** (`accentSoft`/`amberSoft`).
  - `CalendarAnalyticsScreen.kt`: Memperbaiki perhitungan `Rata2` 7 hari dari pembagian integer (`5 / 7 = 0/h`) menjadi pembulatan 1 desimal rapi (`0.7/h`, menghilangkan `.0` bila bilangan bulat).

### Verifikasi & Bukti Nyata
- **Emulator Live & Delta Install:** `Android/run-emulator.ps1 -Rebuild` lulus AST PowerShell 5.1 (`0` error), `./gradlew testDebugUnitTest` + `assembleDebug` `BUILD SUCCESSFUL`, Delta Install (`530,89 KB` patch, `97,11% savings`), dan `0` crash pada `adb logcat`.
- **Inspeksi Visual Langsung (9 Screenshot Emulator `1080×2400`):** Terverifikasi manual lewat `read_file` pada Onboarding Langkah 1 & 2, Beranda (Dark + Warm Paper Light + hasil live `+5 Shorts` + scrolled Quest), Kalender & Analitik 7 Hari (`Total 5 · Rata2 0.7/h` + batang oranye), Aktivitas (chip Warm Graphite oranye), dan Koneksi — seluruh SVG Sora tajam, kontras status bar otomatis di Dark & Light, 0 overflow.

---

## 2026-12-06 — Rilis Penuh Stay Pro Android v1.0 (`Stay Pro.apk`) + Rilis 1-Klik Windows (`Stay Pro.exe`) & Halaman Privasi GitHub Pages `[Gemini]`

### 1. Windows v1.5.1 — Rilis 1-Klik Login Google & Peningkatan Panduan
- **Petunjuk Mini Tombol 1–4 (`Windows/desktop/src/ui.ts`, `styles.css`):** Menambahkan baris petunjuk singkat di dalam 4 tombol pintas Google Cloud Console (`Nama bebas, mis. Stay Pro`, `Klik tombol Enable`, `Branding → Publish app`, `Desktop app → Unduh JSON`) dan diverifikasi visual `0` elipsis dan `0` scroll luar di `1120×740`–`1920×1040`.
- **Rilis 1-Klik Terkini (`Stay Pro.exe`):** Dibangun lewat `Windows/build-release.ps1` dengan `STAYPRO_GOOGLE_CLIENT_ID` tertanam hanya di memori saat kompilasi (0 rahasia di repo Git) dan disalin otomatis paling depan ke `D:\Project Engineering\Stay Pro\Stay Pro.exe` (`14,7 MB`), lulus live smoke test `GET http://127.0.0.1:47821/v1/health` → `HTTP 200`.

### 2. Android v1.0 (`Android/` — Kotlin + Jetpack Compose + Material 3)
- **Mesin Deterministik 1:1 dengan Windows (`Android/app/src/main/java/com/staypro/android/engine/`):**
  - `RpgEngine.kt`: 5 Rank Quest (`E Ringan +15` s.d. `S Boss +150 XP`), kurva Level Sora (`100 + (L-1)*50`), Daily Quest Rank (`E` → `S · Daily Clear`), dan bonus Focus Mode (`+2 XP/mnt`).
  - `StreakEngine.kt`: Skor 3 Level Api + Streak Freeze/Thaw maksimal 3 hari + pemetaan 10 state Maskot **Sora** (seluruh 11 aset SVG resmi di-bundle di `assets/mascot/sora/` via Coil SVG + ikon adaptif launcher Sora).
  - `ScrollDebouncer.kt`: Klasifikasi **TikTok**, **YouTube Shorts** (khusus player Shorts, tidak menghitung beranda/video panjang), dan **Instagram Reels** + *debounce* anti-double-count **650 ms**.
  - `CloudSyncModels.kt`: Kontrak JSON 1:1 dengan `Windows/desktop/src-tauri/src/gdrive.rs` (`staypro-device-<id>.json` + `staypro-shared-state.json`), PKCE `S256` (RFC 7636), & `mergeSharedState` bebas bentrok + *soft-delete* + anti-exploit `xp_ledger`.
- **Lapisan Data, Sync & Sensor (`data/`, `service/`):**
  - `StayProDatabase.kt`: SQLite lokal-pertama lengkap (scroll, quest soft-delete, catatan harian, aktivitas pengganti, `xp_ledger`, Focus Mode, kalender, backup/restore JSON).
  - `GoogleDriveSyncClient.kt` + `SyncWorker.kt`: Login 1-klik Google via Chrome Custom Tabs + Loopback PKCE `S256` + deep-link pengembali otomatis `staypro://oauth-done` + sinkronisasi periodik `WorkManager` tiap 15 menit ke folder `appDataFolder` yang sama persis dengan Windows.
  - `DoomscrollAccessibilityService.kt` + `BlockerOverlayActivity.kt`: Sensor scroll aktif, notifikasi lembut saat 80% kuota, dan layar pemblokir penuh Sora + klaim aktivitas `+XX XP` saat kuota habis atau Focus Mode aktif.
- **UI Jetpack Compose (`ui/`):** Tema **Warm Graphite** (Dark) & **Warm Paper** (Light), Onboarding 2 langkah terarah, dan 4 tab utama (**Beranda**, **Kalender & Analitik 7 Hari**, **Aktivitas**, **Koneksi** + panel transparansi penyimpanan & `Cadangkan/Pulihkan JSON`).
- **Skrip Build & Rilis Depan (`Android/build-apk.ps1`):** Otomatis mendeteksi JDK 17, Android SDK 35, & `Downloads/client_secret*.json` (hanya di memori saat build), menjalankan unit test JVM, merakit APK, dan menyalinnya paling depan ke `D:\Project Engineering\Stay Pro\Stay Pro.apk` (`17,72 MB`).
- **Halaman Statis GitHub Pages (`docs/site/index.html`, `docs/site/privacy.html`):** Siap dipakai untuk tautan Home Page & Privacy Policy (`fenomansky.github.io/stay-pro/`) pada Google Auth Platform Branding.

### Verifikasi & Bukti Nyata
- **Windows:** `npm run test:unit` **10 / 10 PASS**, `cargo test --lib` **22 / 22 PASS**, Playwright **12 / 12** layar + Onboarding E2E **0 error**, `Stay Pro.exe` (`14,7 MB`) smoke test live `HTTP 200`.
- **Android:** `./gradlew testDebugUnitTest` → **8 / 8 PASS** (`0` failures, `0` errors — mencakup 7 vektor streak resmi, kurva RPG, debouncer 650 ms, RFC 7636 PKCE, merge konflik + anti-exploit XP, dan agregasi scroll Windows), `./gradlew assembleDebug` → `BUILD SUCCESSFUL`, `aapt2 dump badging` (`com.staypro.android`, `minSdk 26`, `targetSdk 35`), `apksigner verify` → **PASS (`exit 0`)**, dan **11 / 11** SVG Sora terverifikasi di dalam `Stay Pro.apk` (`17,72 MB`).

---

## 2026-12-06 — Guided First-Run Onboarding Login, Panel Transparansi Penyimpanan Data, & Builder Rilis 1-Klik (v1.5) `[Gemini]`

### Fitur & Penyempurnaan Utama
- **Layar Onboarding Login Terarah 2 Langkah (`Windows/desktop/src/ui.ts`, `main.ts`, `styles.css`, `db.rs`):**
  - Saat Stay Pro dibuka pertama kali (`onboarding_completed == false`), aplikasi langsung menampilkan layar sambutan terarah yang *fit* 100vh tanpa harus mencari menu Pengaturan:
    - **Langkah 1 (Login & Cloud):** Jika `Client ID` sudah tertanam (build rilis GitHub), pengguna hanya melihat 1 tombol bersih **"Masuk dengan Google"** + opsi *"Lanjut Mode Lokal dulu"*. Untuk build lokal/self-host, tampil **4 tombol pintas langsung ke Google Cloud Console** (`1. Buat Proyek`, `2. Aktifkan Drive API`, `3. Publish (Production)`, `4. Buat Desktop JSON` via `open_google_console_step` dengan allowlist URL resmi) + **deteksi otomatis `Downloads/client_secret*.json`** (`detect_downloads_google_json`, path guard ketat di dalam `%USERPROFILE%\Downloads`) dengan 1 tombol **"Pakai file ini"**.
    - **Langkah 2 (Target Harian):** 3 preset cepat (**Santai** `60 scroll · 80 XP`, **Seimbang** `40 scroll · 100 XP`, **Fokus ketat** `20 scroll · 150 XP`) + input target scroll/EXP bebas sebelum masuk ke Beranda.
  - Dapat dibuka ulang kapan saja lewat tombol **`Panduan awal`** di tab **Koneksi**.
- **Panel Transparansi Penyimpanan Data & Backup JSON (`db.rs`, `gdrive.rs`, `lib.rs`, `ui.ts`):**
  - Tab **Koneksi** kini menampilkan ringkasan nyata **Penyimpanan lokal (SQLite)** (ukuran KB, jumlah quest, catatan, & entri XP) beserta tombol **`Cadangkan JSON`** (ekspor) dan **`Pulihkan JSON`** (impor *conflict-free merge*).
  - Saat Google Drive terhubung, menampilkan daftar nyata berkas di **`appDataFolder`** (`staypro-shared-state.json`, `staypro-device-*.json` + ukuran KB) serta badge perangkat yang tersinkron.
- **Skrip Rilis 1-Perintah (`Windows/build-release.ps1`):**
  - Otomatis mendeteksi `Downloads/client_secret*.json` (atau via `-GoogleClientJson`), menyuntikkan `STAYPRO_GOOGLE_CLIENT_ID` & `STAYPRO_GOOGLE_CLIENT_SECRET` hanya di memori selama proses build, menjalankan seluruh unit test JS & Rust, membangun `stay-pro.exe`, lalu membersihkan variabel environment secara otomatis (tidak pernah disimpan ke Git).

### Verifikasi & Bukti Nyata
- **Rust Tests & Lint:** `cargo test --lib` → **22 / 22 PASS** (termasuk test baru `test_detect_google_json_in_dir_finds_valid_client_secret`), `cargo clippy --all-targets -- -D warnings` → **0 warning**.
- **Frontend & Extension Tests + Build:** Desktop `npm run test:unit` → **10 / 10 PASS**, Extension `detector.test.mjs` → **3 / 3 PASS**, `tsc --noEmit && vite build` → **0 error**, validasi AST PowerShell 5.1+ untuk `Windows/build-release.ps1` → **0 parse error**.
- **Playwright Audit & Inspeksi Visual:** **12 / 12** kombinasi layar utama (`4 tab × 3 resolusi: 1120×740, 1440×860, 1920×1040`) + E2E Onboarding Langkah 1 (setup & ready) → Langkah 2 → Koneksi Terhubung + Panel Penyimpanan Data lulus `0` scroll luar & `0` error runtime; **10 screenshot** (Dark & Light) terinspeksi manual via `read_file`.
- **Native Release Binary:** `stay-pro.exe` (`14,7 MB`, `2026-12-06 13:35:49`) lulus smoke test live `GET http://127.0.0.1:47821/v1/health` → `HTTP 200 {"ok":true,"app":"stay-pro","version":"0.1.0"}`.

---

## 2026-12-06 — Sinkronisasi 1-Klik Google Drive `appDataFolder` (v1.4 — 0 Server & Gratis Selamanya) `[Gemini]`

### Perubahan Arsitektur & Fitur Utama
- **Penggantian Cloud Sync ke Google Drive `appDataFolder` (`Windows/desktop/src-tauri/src/gdrive.rs`):**
  - Mengganti alur manual Supabase di aplikasi desktop dengan **1-Klik "Masuk dengan Google"** berbasis **OAuth 2.0 + PKCE (`S256`)** lewat server callback loopback lokal ephemeral (`127.0.0.1:<port>/oauth2/callback`) dan auto-refresh token tanpa login ulang.
  - Menggunakan ruang khusus **`drive.appdata`** di Google Drive milik pengguna sendiri (tersembunyi dari My Drive biasa, tidak bisa dibaca aplikasi lain, 0 biaya server, dan tanpa batas jumlah pengguna komunitas).
  - **Sinkronisasi Bebas Bentrok Android ↔ Windows:**
    - `staypro-device-<device_id>.json`: snapshot bucket scroll 14 hari per perangkat (tiap perangkat hanya menulis berkas miliknya sendiri — nol konflik tulis!).
    - `staypro-shared-state.json`: merge deterministik (`merge_shared_state`) untuk pengaturan harian, quest/tugas (mendukung *soft-delete* `deleted_at` agar penghapusan tersinkron antar perangkat), catatan harian (`updated_at` terbaru menang), saran aktivitas (deduplikasi otomatis starter bawaan antar OS), dan `xp_ledger` (anti-exploit pruning bila tugas dibatalkan di perangkat lain).
  - Mendukung 2 mode konfigurasi OAuth: **Embedded Client ID saat build rilis** (`STAYPRO_GOOGLE_CLIENT_ID` via `option_env!()`) sehingga pengguna rilis GitHub langsung 1 klik, serta tombol **Impor `client_secret.json`** (tipe Desktop App dari Google Cloud Console) untuk *self-host* / dev lokal.
- **UI Tab Koneksi (`Windows/desktop/src/ui.ts`, `main.ts`, `styles.css`, `icons.ts`):**
  - Kartu **Sinkronisasi Google Drive** dengan tombol **"Masuk dengan Google"** berikon resmi Google G, kotak konfigurasi OAuth + impor `client_secret.json` ringkas, kartu status akun terhubung (`drive.appdata`), dan indikator `Google Drive` di footer sidebar.

### Verifikasi & Bukti Nyata
- **Rust Tests & Lint:** `cargo test --lib` → **21 / 21 PASS** (termasuk NIST SHA-256 + vektor resmi RFC 7636 PKCE `S256`, parser `client_secret.json`, uji merge bebas bentrok + anti-exploit XP, dan roundtrip ekspor/impor SQLite), `cargo clippy --all-targets -- -D warnings` → **0 warning**.
- **Frontend Tests & Build:** `npm run test:unit` → **10 / 10 PASS**, `tsc --noEmit && vite build` → **0 error**.
- **Playwright Audit 12 Kombinasi + E2E Login Google:** **12 / 12 PASS** (`docY=0`, `docX=0`, `mainY=0`, `footerClip=false`, `errors=[]`), 4 screenshot state belum terhubung & terhubung (Dark & Light, `1120×740`–`1920×1040`) lulus inspeksi visual.
- **Native Release Binary:** `stay-pro.exe` (`14,54 MB`, `2026-12-06 13:05:40`) lulus smoke test live `GET http://127.0.0.1:47821/v1/health` → `HTTP 200 {"ok":true,"app":"stay-pro","version":"0.1.0"}`.

---

## 2026-12-06 — Sistem MMORPG Quest, EXP, Rank E–S, & Daily Quest Bar (v1.3) `[Gemini]`

### Fitur & Mekanik Baru
- **Modul RPG Deterministik (`Windows/desktop/src-tauri/src/rpg.rs` & `src/rpg.ts`):**
  - **5 Rank Berat Tugas (`difficulty` / `exp_reward`):** `E · Ringan (+15 XP)`, `D · Sedang (+30 XP)`, `C · Berat (+60 XP)`, `B · Epik (+100 XP)`, dan `S · Boss (+150 XP)`. Pengguna memilih tingkat berat saat menambah quest di **Beranda** maupun **Kalender & Analitik**.
  - **Poin Aktivitas Pengganti & Focus Mode:** Setiap aktivitas pengganti memiliki bobot poin EXP yang bisa diatur saat pembuatan (`+10`, `+15`, `+20`, `+30`, `+50 XP`) dan diklaim lewat tombol `Lakukan (+XX XP)` / `Klaim`. Sesi Focus Mode tuntas juga memberi bonus `+2 XP/menit` (maks 300 XP).
  - **Buku Besar XP Anti-Exploit (`xp_ledger` di SQLite + `supabase/schema.sql`):** Mencentang quest menambah entri `xp_ledger`, sedangkan membatalkan centang (*uncheck*) atau menghapus quest otomatis menarik kembali XP-nya. Migrasi kolom otomatis (`ensure_column`) menjamin `stay-pro.db` versi lama langsung ter-upgrade tanpa kehilangan data.
  - **Daily Quest EXP Bar yang Bisa Diatur (`daily_exp_target`, default `100 XP`):** Tampil langsung di kartu Sora pada Beranda lengkap dengan segmen bar RPG, peringkat harian (`E · Pemanasan` → `C · Terjaga` → `A · Hampir Tuntas` → `S · Daily Clear`), rincian `Tugas / Aktivitas / Fokus`, serta tombol **`Atur`** inline (selain pengaturan di tab **Koneksi**). Mencapai target EXP harian saat scroll dalam batas juga memenuhi syarat **Berapi-api**.
  - **Level & Gelar Karakter Sora:** Character Plate permanen di sidebar menampilkan `Lv. X · Class` (`Novice` → `Apprentice` → `Ranger` → `Vanguard` → `Paladin` → `Grandmaster` → `Mythic Sovereign`), Rank badge, serta bar progres menuju level berikutnya (`100 + (L - 1) × 50` XP) + notifikasi toast **Naik Level**.

### Verifikasi & Bukti Nyata
- **Rust Tests & Lint:** `cargo test --lib` → **17 / 17 PASS** (termasuk 3 unit test `rpg::tests::*` dan integration test `test_mmorpg_xp_tasks_activities_uncheck_and_level_up`), `cargo clippy --all-targets -- -D warnings` → **0 warning**.
- **Desktop Node Tests & Build:** `npm run test:unit` → **10 / 10 PASS** (`streak.test.mjs` + `rpg.test.mjs`), `tsc --noEmit && vite build` → **0 error**.
- **Playwright Audit 12 Kombinasi (`4 tab × 3 resolusi: 1120×740, 1440×860, 1920×1040`) + E2E RPG:** **12 / 12 PASS** (`docY=0`, `docX=0`, `mainY=0`, `footerClip=false`, `errors=[]`), E2E edit target inline → `150 XP`, tambah & selesaikan quest Boss `+150 XP` → `225 / 150 XP · S · Daily Clear` + toast **Naik Level Lv. 5 Apprentice**, dan klaim poin aktivitas terverifikasi.
- **Inspeksi Visual Screenshot (Dark & Light):** 7 screenshot terinspeksi manual via `read_file` (menangkap & memperbaiki tabrakan label `Poin harian` dan lipatan tombol Focus Mode di `1120×740` hingga lulus penuh pada putaran ulang).
- **Native Release Binary:** `stay-pro.exe` (`14,17 MB`, `2026-12-06 12:23:27`) lulus smoke test live `GET http://127.0.0.1:47821/v1/health` → `HTTP 200 {"ok":true,"app":"stay-pro","version":"0.1.0"}`.

---

## 2026-12-06 — UI v1.2: Penggabungan Menu Kalender & Analitik + Layout Fit 100vh Tanpa Scroll Halaman `[Gemini]`

### Perubahan Utama
- **Penggabungan Menu (4 Menu Utama):** Menu **Kalender** dan **Analitik** digabung menjadi satu menu terpadu **`Kalender & Analitik`** (`Windows/desktop/src/ui.ts`, `styles.css`, `main.ts`), menyisakan 4 menu ringkas di sidebar: **Beranda**, **Kalender & Analitik**, **Aktivitas**, dan **Koneksi**.
  - Sisi kiri `Kalender & Analitik` menampilkan kalender bulanan dinamis (`--cal-weeks` 5–6 baris menyesuaikan tinggi layar) di atas dan panel **Analitik 7 hari** (grafik batang stacked Windows vs Android + garis batas harian + rata-rata/total) tepat di bawahnya.
  - Sisi kanan menampilkan inspektor tanggal terpadu: status Sora & streak tanggal terpilih, **Catatan tanggal ini** (`textarea` responsif `clamp(54px, 7.5vh, 84px)`), **Tugas pada tanggal ini**, dan **Agenda mendatang**.
- **Fit 100% Luas Layar (Zero Outer Page Scroll):**
  - Seluruh 4 tampilan dikunci ke `100vw × 100vh` (`html, body, #app { height: 100%; overflow: hidden }`, `.view-body { flex: 1 1 0; min-height: 0 }`) agar otomatis menyesuaikan ukuran jendela (default `1120×740`, laptop `1440×860`, hingga `1920×1040` maximized) tanpa scrollbar halaman luar; scroll hanya terjadi di dalam daftar terbatas (`.row-list`, `.activity-grid`) jika item banyak.
  - Menambahkan footer aturan 3 Level Api ringkas pada kartu **Aktivitas pengganti scroll** di Beranda agar kolom kanan tetap seimbang pada layar tinggi (`1920×1040`).

### Verifikasi & Bukti Nyata
- **Playwright Audit 12 Kombinasi (4 Tab × 3 Resolusi: `1120×740`, `1440×860`, `1920×1040`):** **12 / 12 PASS** (`docY=0`, `docX=0`, `mainY=0`, `footerClip=false`, `brokenImg=0`, `navWrap=false`, `errors=[]`, `cal=true`, `chart=true`, dan tinggi daftar tugas & agenda mendatang selalu terlihat penuh di panel kanan).
- **Inspeksi Visual Screenshot (Dark & Light):** 8 screenshot terinspeksi manual via `read_file` (menemukan & memperbaiki 3 detail di putaran 1: `.upcoming-block` sempat menyusut ke `0px` karena tanpa `flex-grow`, tombol `< Hari ini >` terlipat di `1120px`, serta rasio tugas/agenda di Beranda `1120×740`).
- **Rust & JS Tests + Lint:** `npm run test:unit` **8 / 8 PASS**, `cargo test --lib` **13 / 13 PASS**, `cargo clippy --all-targets -- -D warnings` **0 warning**.
- **Native Release Binary:** `stay-pro.exe` (`14,21 MB`, build `2026-12-06 11:40:57`) lulus smoke test live `GET http://127.0.0.1:47821/v1/health` → `HTTP 200 {"ok":true,"app":"stay-pro","version":"0.1.0"}`.

---

## 2026-12-06 — Redesign UI v1.1 (`unslop` + `app-screens`) & Kalender Bulanan Interaktif + Catatan/Tugas Mendatang `[Gemini]`

### Perubahan Visual & Fungsional Utama
- **Redesign Total UI (`Windows/desktop/src/styles.css`, `ui.ts`, `icons.ts`, `main.ts`):**
  - Menerapkan prinsip skill `unslop`, `design-taste-frontend/references/app-screens.md`, `frontend-design`, dan `frontend-ui-engineering`: skala jarak 4px ketat, palet *Warm-Graphite* netral gelap (`#0E0F11`/`#141518`/`#1A1C20`) + tombol **Tema Terang (*Warm Paper*)**, hairline 8% tenang, bobot tipografi `400–600` berjenjang tanpa huruf kapital berjarak dan tanpa tanda seru berlebih, angka `tabular-nums`, kontrol *Prioritas* kustom, serta 18 ikon garis seragam `16px` (`stroke 1.6`).
  - Memperbaiki proporsi layar penuh (`height: 100vh; overflow: hidden` pada shell agar footer sidebar tidak pernah terpotong di `1440×900` maupun `1920×1080` maximized, serta kanvas fluid `max-width: 1440px` rata tengah tanpa ruang kosong berlebih di kanan).
- **Kalender Bulanan Interaktif & Catatan/Tugas Mendatang (`db.rs`, `lib.rs`, `supabase/schema.sql`, `ui.ts`):**
  - Tab baru **Kalender** menampilkan 1 bulan penuh (navigasi `‹ / Hari ini / ›`), menandai hari lalu/hari ini dengan status **Berapi-api / Api sedang / Membeku 1–3 hari / Abu gosong** + ikon mini Sora dan jumlah scroll, sekaligus menandai **tanggal mendatang** yang memiliki tugas atau catatan.
  - Panel inspektor kanan (`384px`): klik tanggal mana saja (masa lalu, hari ini, maupun masa depan) untuk menulis & menyimpan **Catatan tanggal ini** (`daily_notes` SQLite + `supabase/schema.sql`), menambah/mencentang **Tugas pada tanggal itu**, dan lompat cepat lewat daftar **Agenda mendatang** (juga tampil ringkas di Beranda).
  - Menjamin tugas masa depan (`date > today`) tidak membuat baris `daily_scores` prematur sebelum harinya tiba.

### Verifikasi & Bukti Nyata
- **Rust Tests:** `cargo test --lib` → **13 / 13 PASS** (termasuk test baru `test_calendar_month_future_tasks_notes_and_upcoming`).
- **Rust Lint:** `cargo clippy --all-targets -- -D warnings` → **0 warning**.
- **Desktop Node Tests:** `npm run test:unit` → **8 / 8 PASS**.
- **Playwright Multi-Viewport Audit (`1440×900` & `1920×1040`, Dark & Light):** `errors: []`, `allImgs: true`, `sidebarClipped: false` (`footerBottom: 884/900` & `1024/1040`), 5 screenshot lulus inspeksi visual.
- **Native Release Binary:** `stay-pro.exe` (`14,21 MB`) dibuild ulang dan lulus smoke test live `GET http://127.0.0.1:47821/v1/health` → `{"ok":true,"app":"stay-pro","version":"0.1.0"}`.

---

## 2026-12-06 — Implementasi Penuh Ekosistem Windows v1 (Desktop Tauri 2 + Extension MV3) `[Gemini]`

### Fitur & Komponen Selesai Dibangun
- **`Windows/desktop/` (Software Desktop Native Tauri 2 — Rust + Vite/TypeScript, tanpa hosting website):**
  - `src-tauri/src/streak.rs` — Mesin deterministik Skor 3 Level Api (**Berapi-api / Api Sedang / Abu Gosong**) & **Streak Freeze/Thaw maks. 3 hari** + pemetaan 10 state **Sora** (dibangun dengan disiplin **TDD RED → GREEN**).
  - `src-tauri/src/db.rs` — Penyimpanan *local-first* **SQLite (`rusqlite` bundled WAL)** untuk `local_scroll_buckets`, `tasks`, `focus_sessions`, `activity_suggestions`, `daily_scores`, dan `app_settings`.
  - `src-tauri/src/loopback.rs` — Server HTTP loopback lokal `127.0.0.1:47821` dilindungi header `X-StayPro-Token` (perbandingan constant-time) & validasi `Origin` ekstensi browser (`GET /v1/health`, `GET /v1/state`, `POST /v1/scroll-event`).
  - `src-tauri/src/sync.rs` — Klien **Supabase** (*Bring-Your-Own-Supabase*, tanpa VPS): login Auth, registrasi device, push bucket via RPC idempotent `upsert_scroll_bucket`, pull ringkasan Android via `get_scroll_summary`, dan push `daily_scores`.
  - `src-tauri/src/lib.rs` — 13 IPC commands, **Windows System Tray** (tutup jendela = sembunyi ke tray agar sensor & blokir tetap aktif), dan background sync 10 menit.
  - `src/` (`ui.ts`, `styles.css`, `api.ts`, `main.ts`, `streak.ts`, `types.ts`) — UI 4-tab (*Beranda & Fokus*, *Grafik & Kalender Api*, *Aktivitas Pengganti*, *Koneksi & Supabase*) memakai 11 aset vektor SVG resmi **Sora**.
- **`Windows/extension/` (Browser Extension Manifest V3 — Chrome / Edge / Brave):**
  - `src/detector.mjs` — Deteksi platform akurat khusus feed pendek (`youtube.com/shorts/*`, `tiktok.com`, `instagram.com/reels/*`) tanpa false positive di YouTube reguler / DM Instagram, *debounce* 650 ms, dan penggabungan antrean offline.
  - `src/background.js` — Service worker dengan antrean `chrome.storage.local`, auto-flush ke `127.0.0.1:47821`, dan badge warna live.
  - `src/content.js` — Sensor perubahan URL/video + Shadow DOM **Toast Peringatan 80% (`sora-bosan.svg`)** + **Overlay Blokir Layar Penuh (`sora-focus.svg` / `sora-abu-gosong.svg`)** yang langsung menjeda video & menampilkan Saran Aktivitas Pengganti.
  - `src/popup.{html,css,js}` — Popup status & pairing Token Lokal sekali tempel.
- **`Windows/README.md`** — Panduan lengkap pemasangan Extension (*Load Unpacked*), pairing token, build `.exe`, dan setup Supabase.

### Verifikasi & Bukti Nyata
- **Rust TDD & Integration Tests:** `cargo test --lib` → **12/12 PASS** (7 test vector streak, SQLite freeze/thaw & focus lock, loopback HTTP auth/origin/block).
- **Rust Lint:** `cargo clippy --all-targets -- -D warnings` → **0 warning**.
- **Desktop Node Tests:** `npm run test:unit` → **8/8 PASS**.
- **Extension Node Tests:** `node --test Windows/extension/tests/detector.test.mjs` → **3/3 PASS**.
- **Frontend Build & Playwright UI Audit:** `npm run build` sukses (`31,34 kB` JS), Playwright 4 tab + Focus Mode → **`errors=0`, `allImgsLoaded=true`**, seluruh 4 screenshot lulus inspeksi visual.
- **Native Release Binary:** `npx tauri build --no-bundle` sukses menghasilkan `Windows/desktop/src-tauri/target/release/stay-pro.exe` dan lulus smoke test live `GET http://127.0.0.1:47821/v1/health`.

### Langkah Berikutnya
- Lanjut ke tahap 2: membangun **`Android/`** (Kotlin + Jetpack Compose + `AccessibilityService` pendeteksi scroll + overlay Sora + Room SQLite + WorkManager sync Supabase).

---

## 2026-12-06 — Maskot Resmi Sora (#20) Terkunci & Paket Aset Produksi 10 State + App Icon `[Gemini]`

### Keputusan & Aset Resmi
- **Maskot Resmi Terpilih:** **Sora** (konsep #20 — karakter awan minimalis fleksibel yang mudah diadaptasi untuk seluruh modul v1–v4).
- **10 State Ekspresi Standar Dikunci:** `mascot_normal`, `mascot_berapi`, `mascot_api_sedang`, `mascot_selesai`, `mascot_focus`, `mascot_frozen_1`, `mascot_frozen_2`, `mascot_frozen_3`, `mascot_abu_gosong`, `mascot_bosan`.
- **Paket Aset Produksi Tersimpan di `assets/mascot/sora/`:**
  - `manifest.json` — Pemetaan resmi `state_id` → file SVG, warna aksen, dan *microcopy* Bahasa Indonesia.
  - 11 file vektor SVG ringan siap pakai (2,5–4 KB/file, terverifikasi visual via audit render Chrome): `sora-normal.svg`, `sora-berapi-api.svg`, `sora-api-sedang.svg`, `sora-selesai.svg`, `sora-focus.svg`, `sora-frozen-1.svg`, `sora-frozen-2.svg`, `sora-frozen-3.svg`, `sora-abu-gosong.svg`, `sora-bosan.svg`, dan `sora-app-icon.svg`.
  - 3 lembar master di `assets/mascot/sora/sheets/`: `sora-official-10-states.jpg`, `sora-app-icons-and-tray.jpg`, dan `sora-svg-kit-preview.png`.
- **Dokumen & Database Diselaraskan:** `supabase/schema.sql` (`mascot_name DEFAULT 'Sora'` + constraint 10 `mascot_state`), `docs/PRD-stay-pro.md`, `docs/ARCHITECTURE.md`, `docs/ROADMAP-AND-IDEAS.md`, dan `AGENTS.md`.

### Langkah Berikutnya
- Mulai implementasi kode v1: scaffold `Windows/desktop/` (Tauri 2) + `Windows/extension/` (MV3) dan `Android/` (Kotlin + Jetpack Compose) dengan TDD state machine *streak* terlebih dahulu.

---

## 2026-12-06 — Kunci Mekanik Streak Freeze/Thaw, Maskot, Stack Native & Skema Supabase `[Gemini]`

### Keputusan Baru yang Dikunci
- **Mekanik Streak Freeze/Thaw (Maksimal 3 Hari Beku):**
  - **Api Sedang** tetap melanjutkan *streak* di hari normal.
  - Saat api mati (**Abu Gosong**), tanggal membeku (tidak langsung reset) hingga batas maksimal **3 hari beku**.
  - Syarat mencairkan es agar *streak* berlanjut: wajib mencapai hari **Berapi-api**. Jika lebih dari 3 hari tidak ada pencairan/produktivitas, *streak* reset ke 0.
- **Maskot / Figure Ikonik (ala Duolingo):** Stay Pro memiliki karakter maskot resmi dengan 7 state ekspresi (`mascot_berapi`, `mascot_api_sedang`, `mascot_frozen_1..3`, `mascot_abu_gosong`, `mascot_focus`) untuk Android & Windows.
- **Stack Teknis Dikunci:**
  - `Android/`: **Kotlin + Jetpack Compose** + `AccessibilityService` + Room + WorkManager.
  - `Windows/`: **Software Desktop Native Tauri 2 (Rust + Vite/TypeScript)** — berjalan lokal tanpa hosting website — + **Browser Extension Manifest V3** sebagai sensor scroll website yang terhubung ke Desktop App lewat HTTP loopback lokal `127.0.0.1:47821`.
  - Backend/Sync: **Supabase** (`supabase/schema.sql`).

### Berkas Ditambahkan / Diperbarui
- `docs/ARCHITECTURE.md` — Arsitektur lengkap Android ↔ Windows Desktop + Extension ↔ Supabase, kontrak loopback lokal, state machine deterministik Streak + 7 test vector TDD, dan spesifikasi 7 state Maskot.
- `supabase/schema.sql` — Skema PostgreSQL siap deploy (7 tabel, RLS penuh per user, trigger auto-onboarding + 5 saran aktivitas bawaan, RPC `upsert_scroll_bucket` berbasis `GREATEST`, dan RPC `get_scroll_summary`).
- `docs/PRD-stay-pro.md`, `AGENTS.md`, `docs/ROADMAP-AND-IDEAS.md` — Diselaraskan penuh dengan keputusan di atas.

### Langkah Berikutnya
1. Menentukan konsep visual & nama **Maskot/Figure Stay Pro** (mis. api kecil / rubah api / phoenix / karakter geometris) + membuat paket aset 7 state di `assets/mascot/`.
2. Inisialisasi kerangka proyek + TDD state machine *streak* di `Windows/desktop/` (Tauri 2) + `Windows/extension/` (MV3) dan `Android/` (Kotlin + Compose).

---

## 2026-12-06 — Inisiasi Dokumentasi Proyek & PRD v1 `[Gemini]`

### Keputusan Produk & Arsitektur
- **Nama & lokasi proyek ditetapkan:** **Stay Pro** di `D:\Project Engineering\Stay Pro` (dengan folder `Android/`, `Windows/`, dan `docs/`).
- **Model distribusi ditetapkan:** Open-source di GitHub untuk komunitas (APK Android + Windows/Browser Extension), tanpa target rilis awal ke Google Play Store.
- **Strategi rilis bertahap ditetapkan:** Fokus penuh pada **v1 (MVP)** (Anti-Doomscrolling Android + Windows, Tugas + Focus Mode, Saran Aktivitas Pengganti, Dashboard Grafik + Skor 3 Level Api & Streak), sementara ide pilar lain (Olahraga & Visualisasi Tubuh, Kalori Foto Makanan, Budgeting, Anti-Gooning) disimpan terstruktur di `docs/ROADMAP-AND-IDEAS.md` untuk v2–v4.
- **Sinkronisasi lintas perangkat ditetapkan:** Menggunakan **Supabase** (tanpa VPS) dengan pola *local-first + batch upsert* per `(user_id, device_id, platform, bucket_hour)`.
- **Sistem Skor Produktivitas 3 Level Api ditetapkan:**
  - 🔥 **Berapi-api** (produktif penuh)
  - 🟠 **Api Sedang** (menyelesaikan 1 tugas ATAU tidak melanggar batas scroll)
  - 🪨 **Abu Gosong** (tidak menyelesaikan tugas DAN melakukan *doomscrolling*)

### Berkas Dibuat
- `AGENTS.md` — Indeks konteks utama untuk semua agen AI.
- `docs/PRD-stay-pro.md` — PRD final v1.0 (8 bagian, standar lean + 6-part JTBD Value Proposition).
- `docs/ROADMAP-AND-IDEAS.md` — Bank ide lengkap v1–v4 yang merangkum seluruh isi draf awal pengguna (`Aplikasi produktifitas PRD.txt`) beserta ketergantungan antar-fitur & catatan teknis.
- `docs/CHANGELOG.md` — Log perubahan & keputusan ini.

### Langkah Berikutnya (Belum Diputuskan)
- Memutuskan detail kecil di bagian `7.4 Asumsi & Pertanyaan Terbuka` pada `docs/PRD-stay-pro.md` (stack `Android/` & `Windows/`, aturan detail *streak* pada **Api Sedang**, dan lisensi GitHub).
- Menyusun spesifikasi arsitektur & skema SQL Supabase (`docs/ARCHITECTURE.md` + `supabase/schema.sql`) sebelum mulai koding v1.
