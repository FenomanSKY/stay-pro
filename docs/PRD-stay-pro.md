<!-- [Diubah oleh Gemini - 2026-12-06] Mengunci mekanik streak freeze/thaw 3 hari, maskot figure ala Duolingo, stack Kotlin Android + Desktop Windows Tauri + Extension, serta tautan ARCHITECTURE.md & schema.sql -->

# PRD — Stay Pro (v1.0)

> **Status:** v1 Terkunci — Siap Masuk Implementasi  
> **Distribusi:** Open-Source di GitHub (Komunitas — Android APK & Software Desktop Windows + Extension)  
> **Dokumen Terkait:** [ARCHITECTURE.md](./ARCHITECTURE.md) | [schema.sql](../supabase/schema.sql) | [ROADMAP-AND-IDEAS.md](./ROADMAP-AND-IDEAS.md) | [CHANGELOG.md](./CHANGELOG.md) | [AGENTS.md](../AGENTS.md)

---

## 1. Summary

**Stay Pro** adalah aplikasi produktivitas open-source lintas ekosistem (**Android + Windows**) yang menghitung, mengingatkan, dan membatasi kebiasaan *doomscrolling* secara tersinkronisasi antara HP dan komputer. Alih-alih sekadar memblokir media sosial, Stay Pro menggabungkan kontrol *doomscrolling* dengan daftar tugas, **Focus Mode**, saran aktivitas pengganti, serta **Skor Produktivitas 3 Level Api** agar pengguna bisa memutus kecanduan scroll dan mulai membangun hari yang terarah.

---

## 2. Contacts

- **Product Owner / Maintainer:** Pemilik Proyek (GitHub Open-Source)
- **Kontributor:** Komunitas Open-Source (setelah rilis publik di GitHub)

---

## 3. Background

Banyak orang sadar mereka membuang waktu berjam-jam karena *doomscrolling* di TikTok, YouTube Shorts, dan Instagram Reels, tetapi tetap kembali ke pola lama karena kecanduan dopamin cepat. Masalah utamanya bersifat **lintas perangkat**: saat HP diletakkan atau dibatasi, kebiasaan scroll sering berpindah ke browser komputer (Windows), sehingga pelacak bawaan satu perangkat saja tidak pernah memberi gambaran utuh.

Selain itu, pemblokir aplikasi biasa hanya melarang tanpa memberi arah pengganti. Pengguna yang sedang ingin berubah membutuhkan sistem yang langsung menghubungkan pembatasan scroll dengan tugas nyata, ide aktivitas produktif, dan umpan balik visual harian yang jujur.

**Mengapa sekarang:**
- Dengan merilis sebagai proyek **open-source komunitas di GitHub**, Stay Pro bisa memanfaatkan `AccessibilityService` Android dan Browser Extension Windows secara penuh tanpa terhambat pembatasan kebijakan komersial Google Play Store.
- Layanan *Backend-as-a-Service* seperti **Supabase** memungkinkan sinkronisasi lintas Android dan Windows secara gratis dan *self-hostable* tanpa perlu menyewa VPS.

---

## 4. Objective

Membantu pengguna menurunkan kebiasaan *doomscrolling* lintas Android dan Windows secara nyata dalam hitungan minggu, sekaligus membangun konsistensi menyelesaikan tugas harian.

**Penyelarasan Visi Jangka Panjang:**  
Versi 1 berfokus pada akar masalah utama (**kontrol perhatian & *doomscrolling***). Modul pilar lain (fisik/olahraga, kalori makanan, keuangan/budgeting, dan filter konten dewasa) dicatat lengkap di [ROADMAP-AND-IDEAS.md](./ROADMAP-AND-IDEAS.md) untuk dibangun bertahap di v2–v4 di atas fondasi yang sama.

**Key Results (setelah 30 hari pemakaian aktif):**
- **KR1 (Penurunan Doomscrolling):** Rata-rata jumlah scroll harian gabungan (Android + Windows) turun **≥ 35%** dibanding rata-rata 7 hari pertama (*baseline*).
- **KR2 (Eksekusi Tugas & Fokus):** Minimal **60%** pengguna aktif menyelesaikan **≥ 3 sesi Focus Mode** atau **≥ 1 tugas utama per hari** dalam minimal 4 hari per minggu.
- **KR3 (Konsistensi Produktivitas):** Minimal **50%** pengguna aktif mempertahankan hari berstatus **Berapi-api** atau **Api Sedang** minimal **20 dari 30 hari** (dan menekan hari **Abu Gosong** < 30%).

---

## 5. Market Segments

1. **Pelajar & Mahasiswa yang Mudah Terdistraksi Lintas Perangkat**  
   Sering berniat belajar atau mengerjakan tugas di laptop Windows, lalu tanpa sadar beralih ke TikTok/Shorts/Reels di HP maupun tab browser hingga tugas tertunda.
2. **Pekerja Kantoran / *Knowledge Worker* yang Ingin Memperbaiki Rutinitas**  
   Memiliki kesadaran ingin hidup lebih produktif dan mengurangi waktu layar pasif di jam kerja maupun waktu luang, tetapi berulang kali kambuh ke pola *doomscrolling* karena tidak ada batas gabungan dan sistem akuntabilitas harian.

**Batasan v1:**  
Target awal adalah pengguna komunitas/tech-friendly yang bersedia memasang APK Android dari GitHub Releases dan ekstensi browser Windows secara mandiri.

---

## 6. Value Propositions

### Segmen 1 & 2 — Pengguna Android + Windows yang Ingin Memutus Doomscrolling

- **Who:** Mahasiswa dan pekerja kantoran pengguna Android + Windows yang sering kehilangan waktu akibat *doomscrolling* di HP dan komputer.
- **Why:** Ingin mengembalikan kendali waktu, menyelesaikan tugas penting, dan mengganti kebiasaan scroll pasif dengan aktivitas yang bermakna.
- **What before:** Mengandalkan Digital Wellbeing di HP saja atau ekstensi pemblokir terpisah di PC. Batas di HP mudah diakali dengan pindah ke browser PC (dan sebaliknya), tidak ada hitungan scroll gabungan yang jujur, dan saat aplikasi diblokir pengguna bingung harus melakukan apa sehingga akhirnya mematikan blokir.
- **How:** Stay Pro menghitung jumlah scroll dari aplikasi HP (TikTok, YT Shorts, IG Reels) dan browser Windows secara tersinkronisasi, memberi peringatan/blokir otomatis saat melewati batas atau saat Focus Mode aktif, menyodorkan saran aktivitas pengganti di momen krusial, lalu menilai setiap hari dengan **Skor 3 Level Api** dan *streak*.
- **What after:** Pengguna melihat angka nyata kebiasaan scroll gabungan HP + PC, merasakan friksi sehat sebelum kebablasan, menyelesaikan tugas harian lebih konsisten, dan melihat progres perubahan secara visual tiap minggu.
- **Alternatives:** Digital Wellbeing (hanya Android, berbasis durasi bukan jumlah scroll), StayFree/ScreenZen (tertutup/berbayar untuk fitur sync penuh), Cold Turkey (hanya desktop/berbayar), atau mencatat manual di Notion. Pengguna memilih Stay Pro karena **gratis & open-source**, melacak **jumlah scroll lintas Android + Windows**, bisa *self-host* data sendiri (privasi terjaga), dan langsung menyatukan blokir + tugas + saran aktivitas + skor api dalam satu alur.

> **Pernyataan Nilai:** Untuk mahasiswa dan pekerja pengguna Android + Windows yang terjebak *doomscrolling*, **Stay Pro** adalah pelacak dan pengendali produktivitas open-source yang menyinkronkan hitungan scroll HP dan komputer, mengunci distraksi saat fokus, dan mengubah setiap hari menjadi target visual **Berapi-api** tanpa biaya langganan.

---

## 7. Solution

### 7.1 Alur Pengguna Utama (Key Flow)
1. **Onboarding & Sinkronisasi:** Pengguna login akun (Supabase Auth / konfigurasi Supabase sendiri), menetapkan **batas scroll harian** (mis. maks 50 scroll/hari), memilih aplikasi/situs target, dan memberi izin pelacakan di Android (`AccessibilityService`) serta memasang Browser Extension di Windows.
2. **Perencanaan Hari:** Pengguna menambahkan daftar tugas harian (minimal 1 tugas prioritas).
3. **Pelacakan Otomatis & Sync:** Saat pengguna membuka TikTok, YouTube Shorts, atau Instagram Reels di Android maupun browser Windows, setiap perpindahan video/scroll dicatat di penyimpanan lokal lalu di-`upsert` berkala ke Supabase.
4. **Intervensi di Momen Distraksi:**
   - Mendekati batas (mis. 80%) → muncul **Alert** lembut.
   - Melewati batas atau saat **Focus Mode** aktif → layar **Blocking/Locking** muncul menampilkan total scroll hari itu + **1 kartu Saran Aktivitas Produktif** sebagai pengganti.
5. **Penilaian Harian & Grafik:** Di akhir hari (dan *real-time* di dashboard), Stay Pro menghitung status hari (**Berapi-api**, **Api Sedang**, atau **Abu Gosong**), memperbarui grafik gabungan Android vs Windows, dan mencatat riwayat *streak*.

### 7.2 Fitur Wajib v1 (MVP)

1. **Pelacak & Pengendali Doomscrolling Lintas OS (Android + Windows)**
   - **Counting:** Menghitung jumlah scroll/perpindahan konten pendek pada TikTok, YouTube Shorts, dan Instagram Reels di aplikasi Android dan website Windows (Chrome/Edge/Brave).
   - **Alert:** Peringatan saat mencapai ambang tertentu (mis. 50%, 80%, 100% dari batas harian gabungan).
   - **Blocking / Locking:** Memblokir akses ke aplikasi/tab target saat kuota scroll harian habis atau saat Focus Mode berjalan.
2. **Catatan Tugas & Focus Mode**
   - Manajemen tugas harian ringan (tambah, centang selesai, tandai prioritas/jadwal).
   - **Focus Mode:** Mengunci seluruh aplikasi & situs pengganggu di perangkat yang aktif sampai tugas ditandai selesai atau timer fokus berakhir.
3. **Saran Aktivitas Produktif (Pengalihan Kebiasaan)**
   - Pustaka ide aktivitas produktif & hobi baru (olahraga ringan, membaca, belajar skill, jalan keluar, merapikan meja, dll.) + kemampuan user menambah daftar aktivitas sendiri.
   - Tampil otomatis di layar peringatan/blokir agar pengguna punya aksi pengganti instan saat dorongan scroll muncul.
4. **Dashboard Tracking Produktivitas, Maskot/Figure, Grafik & Skor 3 Level Api**
   - Grafik gabungan harian & mingguan: total scroll (pecahan Android vs Windows), jumlah tugas selesai, dan durasi Focus Mode.
   - **Maskot / Figure Resmi — Sora (ala Duolingo):** Stay Pro memiliki karakter maskot awan minimalis bernama **Sora** yang menjadi wajah aplikasi (di dashboard, widget/tray, alert, dan layar blokir) dan berubah ekspresi secara dinamis di 10 kondisi (**Normal**, **Berapi-api**, **Api Sedang**, **Selesai**, **Fokus**, **Membeku 1/3–3/3**, **Abu Gosong**, dan **Bosan**), serta mudah diperluas ke modul v2–v4 (olahraga, budgeting, kalori).
   - **Sistem Skor Produktivitas 3 Level Api:**
     - 🔥 **Level 1 — Berapi-api (Produktif):** Pengguna **tidak melanggar batas scroll harian** **DAN** menyelesaikan target tugas harian. Menambah *streak* (`+1`) dan **menjadi satu-satunya syarat untuk mencairkan hari yang membeku**.
     - 🟠 **Level 2 — Api Sedang (Bertahan):** Pengguna memenuhi **salah satu syarat saja** — menyelesaikan minimal 1 tugas **ATAU** berhasil tidak melanggar batas scroll yang ia tentukan sendiri. Pada kondisi normal, **streak tetap lanjut**.
     - 🪨 **Level 3 — Abu Gosong (Api Mati / Tidak Produktif):** Pengguna **tidak menyelesaikan tugas apa pun (0 tugas)** **DAN** melakukan *doomscrolling* (melanggar batas scroll harian).
   - **Mekanik Streak, Pembekuan (Freeze) & Pencairan (Thaw):**
     - Jika api mati (**Abu Gosong**) saat pengguna memiliki *streak*, tanggal tersebut **membeku** (bukan langsung reset).
     - **Batas maksimal hari beku adalah 3 hari.** Selama belum melewati 3 hari beku, *streak* masih bisa diselamatkan dengan cara mencapai hari **Berapi-api** untuk mencairkan es dan melanjutkan *streak*.
     - Jika tidak ada hari **Berapi-api** hingga **lebih dari 3 hari beku** (hari ke-4 masih tidak produktif/belum cair), maka ***streak* padam dan mulai dari 0 lagi**.
   - **Kalender Api & Es:** Tampilan kalender riwayat harian (Berapi-api / Api Sedang / Membeku / Abu Gosong) untuk menjaga motivasi.

### 7.3 Arsitektur & Teknologi (Terkunci v1 — Detail di [ARCHITECTURE.md](./ARCHITECTURE.md))

- **Sinkronisasi Tanpa VPS & Tanpa Hosting Website:** Menggunakan **Supabase** (PostgreSQL + Auth + Row Level Security, lihat [`supabase/schema.sql`](../supabase/schema.sql)). Mendukung *Bring-Your-Own-Supabase* sehingga komunitas tidak perlu menyewa server atau hosting web.
- **Pola *Local-First + Batch Sync*:**
  - Data scroll dicatat dulu di lokal (Room/SQLite di `Android/`, SQLite lokal di software `Windows/`).
  - Sinkronisasi mengirim rekap `UPSERT` setiap **5–15 menit** (atau saat dashboard dibuka) berdasarkan kunci unik `(user_id, device_id, platform, bucket_hour)` sehingga bebas bentrok dan tidak terhitung ganda meski sempat offline.
- **Stack Platform:**
  - `Android/`: **Kotlin + Jetpack Compose** + `AccessibilityService` (pelacakan scroll & overlay blocker) + Room (SQLite) + WorkManager (batch sync).
  - `Windows/`: **Software Desktop Native (Tauri 2 — Rust + Vite/TypeScript)** yang berjalan ringan di *system tray* tanpa perlu hosting website, dipadukan dengan **Browser Extension ringan (Manifest V3)** sebagai sensor scroll akurat untuk website (TikTok, YouTube Shorts, Instagram Reels) yang mengirim event secara lokal ke software desktop Windows.

### 7.4 Asumsi & Pertanyaan Terbuka

- **[Asumsi] Ambang "Berapi-api":** Untuk v1 diasumsikan *Berapi-api* tercapai jika `batas_scroll_tidak_dilanggar == true` **DAN** `tugas_selesai >= 1` dengan minimal **≥ 80% tugas harian** (atau seluruh tugas prioritas) selesai.
- **[Asumsi] Perilaku "Api Sedang" saat Sedang Membeku:** Karena syarat mencairkan es adalah hari **Berapi-api**, diasumsikan jika pengguna sedang berada di status beku (mis. hari beku ke-1) lalu besoknya hanya meraih **Api Sedang**, es belum mencair dan penghitung hari beku tetap berlanjut (hingga batas maks 3 hari) sampai tercapai hari **Berapi-api**. *(Lihat detail state machine di [ARCHITECTURE.md](./ARCHITECTURE.md)).*
- **[Asumsi] Batas Default Scroll:** Jika pengguna belum mengatur batas sendiri, sistem memberi nilai awal 40 scroll/hari gabungan yang dapat diubah kapan saja.
- **[Terkunci] Maskot Resmi:** **Sora** (karakter awan minimalis, konsep #20) — seluruh 10 state ekspresi dan variasi ikon aplikasi tersimpan di `assets/mascot/sora/`.
- **[Open Question] Mode *Emergency Unlock*:** Saat aplikasi terkunci di Focus Mode atau batas scroll habis, apakah boleh ada tombol darurat berfriksi (mis. tunggu 30 detik / ketik alasan), atau terkunci penuh?
- **[Open Question] Lisensi GitHub:** Pemilihan lisensi open-source (mis. MIT, Apache-2.0, atau GPLv3).

---

## 8. Release

### Masuk v1 (MVP)
- Deteksi, hitung, alert, dan blokir *doomscrolling* (TikTok, YouTube Shorts, Instagram Reels) di **Android** dan **Browser Windows**.
- Sinkronisasi otomatis lintas perangkat lewat **Supabase** (*local-first + batch upsert*).
- Daftar tugas harian + **Focus Mode** (kunci aplikasi/situs pengganggu).
- Saran aktivitas produktif / hobi pengganti saat alert/blokir muncul.
- Dashboard grafik gabungan + **Skor 3 Level Api (Berapi-api / Api Sedang / Abu Gosong)** + *streak*.
- Dokumentasi setup Supabase & rilis publik pertama di GitHub.

### Ditunda ke v2–v4 (Detail lengkap di [ROADMAP-AND-IDEAS.md](./ROADMAP-AND-IDEAS.md))
- **v2:** Modul Olahraga (jadwal gym/workout/diet/bulking), Modul Budgeting (manual + baca notifikasi bank Android), dan Modul Anti-Gooning / Filter Konten Dewasa.
- **v3:** Modul Makanan & Kalori AI (foto makanan → estimasi kalori, terhubung dengan target olahraga v2).
- **v4:** Visualisasi progres tubuh, opsi baca transaksi dari email bank lokal/opsional, dan analitik holistik 4 pilar (Fisik, Psikologis, Keuangan, Otak).

### Non-Goals v1 (Eksplisit Tidak Dikerjakan)
- Tidak mendaftar ke Google Play Store (distribusi via GitHub Releases APK).
- Tidak menyewa VPS atau mengelola server backend sendiri.
- Tidak menggunakan API AI berbayar (Vision/LLM) di v1.
- Tidak membaca inbox email pengguna di v1.
- Tidak mendukung iOS atau macOS di v1.

### Estimasi Waktu Relatif (v1)
- **Minggu 1:** Finalisasi stack teknis, desain UI dasar, dan skema database Supabase + RLS.
- **Minggu 2–4:** Pengembangan inti pelacak & blocker Android (`AccessibilityService`) + Browser Extension Windows + batch sync Supabase.
- **Minggu 5–6:** Fitur Tugas, Focus Mode, Saran Aktivitas Pengganti, Dashboard Grafik, dan mesin Skor 3 Level Api + Streak.
- **Minggu 7–8:** Pengujian penggunaan nyata harian (Android + Windows), perbaikan bug, dokumentasi README/setup, dan rilis v1.0 di GitHub.
