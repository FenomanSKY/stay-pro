<!-- [Diubah oleh Gemini - 2026-12-08] Memperbarui panduan Google Play Protect & Dual-Edition v1.3.0 (Edisi Standard bebas blokir + Edisi Full Appeal/ADB) -->

# Panduan Google Play Protect Appeal & Pemasangan Android — Stay Pro

## Mengapa Google Play Protect Memblokir APK Sideload di Indonesia?

Sejak Februari 2025, Google mengaktifkan **Google Play Protect Enhanced Fraud Protection** di Indonesia. Kebijakan otomatis ini memblokir pemasangan APK yang diunduh langsung dari browser/File Manager (*sideload* di luar Play Store) apabila APK tersebut mendeklarasikan salah satu izin berisiko tinggi (`BIND_ACCESSIBILITY_SERVICE`, `READ_SMS`, `RECEIVE_SMS`, atau `BIND_NOTIFICATION_LISTENER_SERVICE`).

**Stay Pro** 100% open-source (MIT), tidak mengumpulkan data pribadi, dan tidak memiliki server eksternal. Stay Pro menggunakan `BIND_ACCESSIBILITY_SERVICE` **secara ketat** (dibatasi `android:packageNames` hanya pada TikTok, YouTube, Instagram, dan browser mobile) semata-mata untuk menghitung jumlah scroll per video unik serta menahan feed saat batas harian atau Mode Fokus aktif.

---

## Cara 0 (Paling Praktis) — Gunakan Edisi Standard (`Stay-Pro-v1.3.0-android-standard.apk`)

Mulai **v1.3.0**, Stay Pro menyediakan **`Stay-Pro-v1.3.0-android-standard.apk`** yang **tidak mendeklarasikan `BIND_ACCESSIBILITY_SERVICE` maupun `SYSTEM_ALERT_WINDOW`** (0 kelas `AccessibilityService` di DEX). Edisi Standard memakai API resmi **`UsageStatsManager` (`PACKAGE_USAGE_STATS`)** sehingga dapat diunduh & dipasang langsung dari browser HP Indonesia tanpa terblokir aturan 4-izin *Enhanced Fraud Protection*, sembari tetap membawa 100% fitur MMORPG Quest, Focus Mode, Kalender, dan Sinkronisasi Google Drive dengan Windows.

Gunakan **Cara 1** atau **Cara 2** di bawah ini hanya bila Anda ingin memasang **Edisi Full** (`Stay-Pro-v1.3.0-android-full.apk`) yang menyertakan Floating HUD per-video unik berbasis `AccessibilityService`.

---

## Cara 1 — Pasang Edisi Full ke HP Sendiri via ADB (USB / Wi-Fi)

Jalur developer Android melalui **USB Debugging** atau **Wireless Debugging (Wi-Fi tanpa kabel)** adalah jalur resmi pemasangan aplikasi yang dibangun sendiri tanpa perlu mematikan Google Play Protect di HP Anda.

### Persiapan di HP Android (1 kali saja)
1. Buka **Pengaturan → Tentang Ponsel** → ketuk **Nomor Build** 7 kali hingga **Opsi Developer** aktif.
2. Masuk ke **Pengaturan → Sistem → Opsi Developer**.
3. Pilih salah satu:
   - **Kabel USB:** aktifkan **USB Debugging**, colok HP ke PC, lalu ketuk **Izinkan (Allow)** pada pop-up layar HP.
   - **Wi-Fi Tanpa Kabel (Android 11+):** pastikan HP & PC berada di 1 Wi-Fi, aktifkan **Wireless Debugging**, ketuk **Pair device with pairing code** untuk melihat `IP:PORT` dan kode 6 digit.

### Jalankan Skrip 1-Klik dari PC Windows
```powershell
# Jika HP terhubung lewat kabel USB:
& "D:\Project Engineering\Stay Pro\Android\install-to-phone.ps1"

# Jika sebelumnya sudah terpasang versi Debug lama (kunci berbeda):
& "D:\Project Engineering\Stay Pro\Android\install-to-phone.ps1" -ReplaceDebug

# Jika memakai Wi-Fi tanpa kabel (Wireless Debugging):
& "D:\Project Engineering\Stay Pro\Android\install-to-phone.ps1" `
  -WirelessPair "192.168.1.15:37123" -PairCode "123456" -WirelessConnect "192.168.1.15:41234"
```

---

## Cara 2 — Mengajukan Banding Resmi ke Google Play Protect (*Play Protect Appeal*)

Agar APK Signed Release dari GitHub Releases dapat ditinjau ulang oleh tim Google Play Protect, kirimkan formulir banding resmi developer Google:

- **Formulir Resmi:** https://support.google.com/googleplay/android-developer/contact/protectappeals

### Data Teknis Siap Salin (`v1.3.0` Signed Release APK — Edisi Full)
| Kolom Formulir | Nilai |
|---|---|
| **App Name** | Stay Pro |
| **Package Name** | `com.staypro.android` |
| **Version** | `1.3.0` (`versionCode: 4`, Signed Release, `debuggable=false`, R8 optimized) |
| **Signing Certificate DN** | `CN=Stay Pro Open Source, OU=FenomanSKY, O=Stay Pro, L=Indonesia, C=ID` |
| **Certificate SHA-256** | `f21e4289902f8671653c0800cf0da0d3784d232c33eb6333c673a1595171ff3c` |
| **APK SHA-256 (`v1.3.0` Full)** | `07296e25b983082f503dbbdff2db2fa033992f6158383118e31867495c5edcc5` |
| **APK SHA-256 (`v1.3.0` Standard)** | `674279ed9ea9027d00388f2e1ca84f94f6f1580b00ca9b3d9370ac9c75164320` |
| **Public Source Code** | `https://github.com/FenomanSKY/stay-pro` |
| **Release Download URL** | `https://github.com/FenomanSKY/stay-pro/releases/tag/v1.3.0` |
| **Privacy Policy URL** | `https://fenomansky.github.io/stay-pro/privacy.html` |

### Teks Penjelasan Siap Salin (*Appeal Justification — English*)
```text
Stay Pro (com.staypro.android) is an open-source (MIT license) digital wellbeing and anti-doomscrolling application distributed via GitHub Releases (https://github.com/FenomanSKY/stay-pro).

Why BIND_ACCESSIBILITY_SERVICE is declared in the Full edition (a Standard edition without AccessibilityService is also published):
1. Stay Pro helps users curb compulsive short-form video scrolling on TikTok, YouTube Shorts, and Instagram Reels by counting unique video scrolls per day, showing an unobtrusive TYPE_ACCESSIBILITY_OVERLAY floating counter, and displaying a blocking overlay when the user's self-configured daily quota or Focus Mode is reached.
2. Strict least-privilege scope: android:packageNames in accessibility_service_config.xml is strictly restricted to TikTok, YouTube, Instagram, mobile browsers, and Stay Pro itself. The service never monitors banking, messaging, SMS, authentication, or password manager apps.
3. No SYSTEM_ALERT_WINDOW, SMS, Call Log, Contacts, or Location permissions are requested.
4. Zero data collection & zero third-party servers: all scroll detection runs 100% locally on-device. Optional cross-device sync uses only the user's own hidden Google Drive appDataFolder via standard OAuth 2.0 PKCE. Full source code is publicly auditable at https://github.com/FenomanSKY/stay-pro and our privacy policy is published at https://fenomansky.github.io/stay-pro/privacy.html.

This release APK (v1.3.0 Full, versionCode 4) is a production signed release build (non-debuggable, R8 optimized). Please review and clear the false-positive Play Protect warning.
```

> **Catatan Penting Keystore:** Jangan hapus atau timpa berkas keystore rilis lokal di `%USERPROFILE%\.staypro-keys\staypro-release.jks`. Semua pembaruan versi Stay Pro Android selanjutnya wajib ditandatangani dengan sertifikat yang sama (`SHA-256: f21e4289...171ff3c`) agar status kepercayaan & pembaruan langsung tetap terjaga.
