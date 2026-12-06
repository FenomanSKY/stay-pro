<!-- [Diubah oleh Gemini - 2026-12-06] Membuat indeks konteks proyek Stay Pro agar semua agen langsung memahami PRD, roadmap, dan keputusan arsitektur -->

# Stay Pro — Panduan Konteks Proyek & Agen

**Stay Pro** adalah aplikasi produktivitas open-source komunitas (GitHub) lintas ekosistem **Android** dan **Windows** yang melacak, mengingatkan, dan membatasi *doomscrolling* secara tersinkronisasi serta mendorong pengguna membangun kebiasaan produktif.

> **Penting bagi setiap agen (Claude, Codex, Gemini, OpenCode):** Baca dokumen di bawah ini sebelum mengubah kode atau merencanakan fitur baru agar pengguna tidak perlu menjelaskan ulang visi proyek.

---

## Indeks Dokumen Proyek

| Dokumen | Isi & Kapan Dibaca |
|---|---|
| [`docs/PRD-stay-pro.md`](./docs/PRD-stay-pro.md) | **PRD utama v1.0 (MVP):** tujuan, metrik keberhasilan, target segmen, value proposition, 4 fitur inti v1, aturan Skor 3 Level Api + Freeze/Thaw 3 hari, maskot figure, asumsi terbuka, dan non-goals. |
| [`docs/ARCHITECTURE.md`](./docs/ARCHITECTURE.md) | **Spesifikasi teknis & state machine v1:** arsitektur Android (Kotlin) ↔ Windows Desktop (Tauri 2) + Extension ↔ Supabase, protokol batch sync, kontrak lokal Extension↔Desktop, aturan deterministik Streak Freeze/Thaw, dan spesifikasi 5 state Maskot. |
| [`supabase/schema.sql`](./supabase/schema.sql) | **Skema PostgreSQL + RLS Supabase siap pakai:** tabel `profiles`, `devices`, `scroll_buckets`, `tasks`, `focus_sessions`, `activity_suggestions`, `daily_scores`, serta RPC `upsert_scroll_bucket`. |
| [`docs/ROADMAP-AND-IDEAS.md`](./docs/ROADMAP-AND-IDEAS.md) | **Visi 4 pilar & bank ide v2–v4:** modul olahraga & visualisasi tubuh, kalori dari foto makanan (terhubung ke target olahraga), budgeting (manual + notif bank + opsi email), anti-gooning, dan pengembangan lanjutan. |
| [`docs/CHANGELOG.md`](./docs/CHANGELOG.md) | **Riwayat keputusan & status pengembangan:** selalu perbarui setiap selesai mengerjakan tugas atau saat ada ide/perubahan baru. |

---

## Struktur Folder

```text
D:\Project Engineering\Stay Pro\
├── AGENTS.md                 # Indeks konteks utama proyek (file ini)
├── docs\
│   ├── PRD-stay-pro.md       # Spesifikasi produk v1 (MVP)
│   ├── ARCHITECTURE.md       # Arsitektur teknis, sync & state machine streak
│   ├── ROADMAP-AND-IDEAS.md  # Bank ide & peta rilis v1 -> v4
│   └── CHANGELOG.md          # Catatan perubahan & keputusan desain
├── supabase\
│   └── schema.sql            # Skema database PostgreSQL + RLS + RPC Supabase
├── Android\                  # Kotlin + Jetpack Compose (AccessibilityService, blocker, Room, WorkManager)
└── Windows\                  # Software Desktop Native (Tauri 2: Rust + Vite/TS) + Browser Extension (Manifest V3)
```

---

## Keputusan Kunci yang Sudah Ditetapkan

1. **Model Rilis:** Gratis & **open-source di GitHub** untuk komunitas (distribusi APK Android + Installer Desktop Windows & Browser Extension via GitHub Releases, tanpa target Play Store dan tanpa hosting website).
2. **Stack Teknis v1:**
   - **Android (`Android/`):** Kotlin + Jetpack Compose + `AccessibilityService` + Room (SQLite) + WorkManager.
   - **Windows (`Windows/`):** Software Desktop Native **Tauri 2 (Rust + Vite/TypeScript)** — ringan, lokal tanpa hosting web — dipadukan dengan **Browser Extension (Manifest V3)** sebagai sensor scroll akurat website (TikTok, YT Shorts, IG Reels).
   - **Sync, Guided Login & Penyimpanan Data (v1.4–v1.5 — Keputusan User 2026-12-06):** **Google Drive `appDataFolder`** (OAuth 2.0 PKCE 1-Klik **"Masuk dengan Google"**, 0 server, 0 biaya, gratis selamanya untuk jumlah pengguna tak terbatas; status **In Production** $0 menghilangkan batas token 7 hari). Dilengkapi **Onboarding Login Terarah (2 langkah)** saat pertama kali dibuka (4 tombol pintas Google Cloud Console + deteksi otomatis `Downloads/client_secret*.json` 1 klik + preset target harian), **Panel Transparansi Penyimpanan Data** di tab Koneksi (SQLite lokal + `Cadangkan JSON` / `Pulihkan JSON` + daftar berkas `appDataFolder` & perangkat tersinkron), serta skrip **`Windows/build-release.ps1`** untuk menanamkan `STAYPRO_GOOGLE_CLIENT_ID` hanya di memori saat build GitHub Releases tanpa pernah menyimpan rahasia di Git. Sinkronisasi bebas bentrok lewat `staypro-device-<device_id>.json` (bucket scroll 14 hari) + `staypro-shared-state.json` (merge deterministik tugas + soft-delete, catatan harian, aktivitas, pengaturan, & `xp_ledger` anti-exploit). (`supabase/schema.sql` tetap disimpan sebagai referensi opsional.)
3. **Strategi Bertahap:** Kerjakan **v1 (MVP)** terlebih dahulu sampai stabil dipakai harian:
   - Anti-Doomscrolling (counting, alert, blocking) sinkron Android + Windows
   - Catatan Tugas + Focus Mode (kunci aplikasi/situs pengganggu)
   - Saran Aktivitas Produktif / Hobi Pengganti
   - Dashboard Grafik + **Maskot/Figure Ikonik (ala Duolingo)** + **Skor 3 Level Api & Streak Freeze/Thaw**
4. **Sistem Skor Produktivitas Harian (3 Level Api) & Mekanik Streak:**
   - 🔥 **Berapi-api:** Produktif penuh (tidak melanggar batas scroll **DAN** target tugas hari itu terpenuhi) → *streak* bertambah (`+1`), dan **wajib dicapai untuk mencairkan hari yang membeku**.
   - 🟠 **Api Sedang:** Bertahan (menyelesaikan minimal 1 tugas **ATAU** berhasil tidak melanggar batas scroll) → pada hari normal ***streak* tetap lanjut**.
   - 🪨 **Abu Gosong (Api Mati):** 0 tugas selesai **DAN** melanggar batas scroll → tanggal tersebut **membeku** (bukan langsung reset).
   - ❄️ **Batas Beku Maksimal 3 Hari:** Jika mencair dengan hari **Berapi-api** dalam ≤ 3 hari beku, *streak* berlanjut utuh. Jika lebih dari 3 hari tidak ada produktivitas (belum cair sampai hari ke-4), ***streak* reset ke 0**.
5. **Maskot Resmi — Sora:** Stay Pro menggunakan maskot awan minimalis bernama **Sora** (konsep #20, dipilih user 2026-12-06) yang tampil di Android & Windows dengan 10 kondisi visual standar (`mascot_normal`, `mascot_berapi`, `mascot_api_sedang`, `mascot_selesai`, `mascot_focus`, `mascot_frozen_1..3`, `mascot_abu_gosong`, `mascot_bosan`). Aset resmi & manifest tersimpan di `assets/mascot/sora/`.
6. **Sistem MMORPG Quest, EXP, Level & Target Poin Harian (v1.3):**
   - **5 Rank Berat Tugas (`tasks.difficulty` / `exp_reward`):** `E · Ringan (+15 XP)`, `D · Sedang (+30 XP)`, `C · Berat (+60 XP)`, `B · Epik (+100 XP)`, `S · Boss (+150 XP)`. Pengguna memilih berat tugas saat membuat quest di Beranda maupun Kalender; mencentang selesai memberi XP, membatalkan centang otomatis menarik XP (`xp_ledger`, anti-exploit).
   - **Poin Aktivitas & Focus Mode:** Setiap aktivitas pengganti memiliki bobot XP yang bisa diatur (`+10` s.d. `+50 XP`), dan Focus Mode tuntas memberi `+2 XP/menit` (maks 300 XP).
   - **Daily Quest EXP Bar (`daily_exp_target`, default `100 XP`):** Target poin harian bisa diatur bebas oleh pengguna (inline di Beranda atau di tab Koneksi), dengan peringkat harian `E · Pemanasan` → `C · Terjaga` → `A · Hampir Tuntas` → `S · Daily Clear` (≥100%). Mencapai target EXP harian juga membantu memenuhi syarat **Berapi-api**.
   - **Kurva Level & Gelar Karakter Sora:** Level `L` membutuhkan `100 + (L - 1) × 50` XP menuju `L + 1`, dengan kelas/rank: `Novice (E)` → `Apprentice (D)` → `Ranger (C)` → `Vanguard (B)` → `Paladin (A)` → `Grandmaster (S)` → `Mythic Sovereign (SS)`.

---

## Aturan Kerja Pengembangan

- Komunikasi dengan pemilik proyek menggunakan **Bahasa Indonesia** (istilah teknis/kode boleh Inggris).
- Setiap ada ide baru, keputusan arsitektur, atau perubahan fitur: **selalu catat** di `docs/ROADMAP-AND-IDEAS.md` dan `docs/CHANGELOG.md`.
- Debugging aplikasi/website wajib mengikuti disiplin **superpowers** (`systematic-debugging` → `test-driven-development` → `verification-before-completion`).
- Jangan pernah mengunggah kunci rahasia (`SUPABASE_SERVICE_ROLE_KEY`, API key pribadi, token) ke repository GitHub; sediakan `.env.example` dan dukung konfigurasi *self-hosted* oleh pengguna.
- Setiap selesai membangun ulang aplikasi Windows atau Android, **selalu salin biner terbarunya ke paling depan folder proyek** sebagai `D:\Project Engineering\Stay Pro\Stay Pro.exe` dan `D:\Project Engineering\Stay Pro\Stay Pro.apk` agar pemilik proyek tidak perlu mencari ke folder build internal (keduanya sudah di-ignore di `.gitignore` dan otomatis oleh `Windows/build-release.ps1` serta `Android/build-apk.ps1`).
- **Iterasi Android via Panel Emulator Bawaan Orca (`D:\Project Engineering`):** AVD `medium_phone` (Android 16 / API 36 + Google Play, WHPX) sudah terpasang. Untuk menguji/memperbarui fitur Android langsung ke panel Emulator Orca di workspace `D:\Project Engineering`, cukup jalankan: `& "D:\Project Engineering\Stay Pro\Android\run-emulator.ps1" -Rebuild` (otomatis test JVM + build + salin `Stay Pro.apk` + attach Orca + Delta Install + buka aplikasi).
- Jangan melakukan `git push` atau rilis publik ke GitHub tanpa persetujuan eksplisit pemilik proyek.
