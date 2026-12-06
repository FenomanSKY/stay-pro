<!-- [Diubah oleh Gemini - 2026-12-06] Menyusun bank ide lengkap dan roadmap bertahap v1–v4 Stay Pro dari draf awal pengguna -->

# Roadmap & Bank Ide — Stay Pro

Dokumen ini menyimpan **visi utuh jangka panjang Stay Pro** dan seluruh ide dari draf awal pemilik proyek agar tidak pernah hilang dan bisa langsung diambil oleh agen/developer saat mengembangkan versi berikutnya tanpa perlu penjelasan ulang.

> **Prinsip Pengembangan:** Bangun bertahap per versi. Setiap versi harus stabil, terpakai nyata di **Android + Windows**, dan terhubung rapi dengan data **Supabase** sebelum membuka modul versi berikutnya.

---

## Visi Besar: 4 Pilar dalam 1 Ekosistem (Android + Windows)

Stay Pro diarahkan menjadi satu aplikasi produktivitas utuh yang melacak dan menjaga keseimbangan 4 pilar kehidupan:
1. **Otak & Fokus:** Kontrol *doomscrolling*, tugas harian, Focus Mode, dan saran aktivitas/hobi baru.
2. **Psikologis:** Memutus siklus dopamin instan (termasuk *doomscrolling* & *gooning*), umpan balik emosional sehat lewat **Skor 3 Level Api**, dan pengalihan kebiasaan.
3. **Fisik:** Jadwal olahraga (gym, workout, jogging, diet, bulking), kalori makanan, serta visualisasi progres tubuh.
4. **Keuangan:** Pelacakan pengeluaran (*budgeting*) agar konsumsi terarah dan tujuan menabung tercapai.

---

## Peta Versi (v1 → v4)

| Versi | Fokus Utama | Modul / Fitur | Status |
|---|---|---|---|
| **v1.0 (MVP)** | Kontrol Perhatian & Kebiasaan Dasar | Anti-Doomscrolling (Android + Windows Sync), Tugas + Focus Mode, Saran Aktivitas Pengganti, Dashboard Grafik + Skor 3 Level Api & Streak | **Sedang Dirancang** (lihat [PRD-stay-pro.md](./PRD-stay-pro.md)) |
| **v2.0** | Kebiasaan Fisik, Keuangan Dasar & Filter Konten | Jadwal Olahraga & Mode Target, Budgeting Manual + Auto-Notif Bank Android, Filter Anti-Gooning, Personalisasi Hobi | Backlog Terencana |
| **v3.0** | Nutrisi & Kalori Terintegrasi | Foto Makanan → Estimasi Kalori AI, Suggestion & Alert Kalori, Sinkron Otomatis Target Kalori dari Modul Olahraga | Backlog Terencana |
| **v4.0** | Visualisasi & Otomasi Lanjutan | Visualisasi Progres Tubuh, Opsi Parsing Transaksi Email Bank, Analitik & Skor Holistik Lintas 4 Pilar | Backlog Ide |

---

## Detail Bank Ide per Fitur (Dari Draf Awal Pengguna)

### 1. Fitur Doomscrolling (Counting, Alert, Blocking/Locking) — `Target: v1.0`
- **Ide Asli:** Menghitung jumlah scroll lintas Android (aplikasi TikTok, YouTube Shorts, Instagram Reels) dan Windows (website TikTok, YouTube Shorts, Instagram Reels), memberi peringatan, dan memblokir/mengunci akses.
- **Pengembangan Lanjutan (v1.5 / v2):**
  - Deteksi situs/aplikasi distraksi kustom tambahan dari user (X/Twitter, Facebook Reels, Reddit, dll.).
  - Aplikasi pendamping Windows native (*system tray*) untuk blokir aplikasi desktop (mis. game/launcher) selain browser.
  - Grafik perbandingan pola jam rawan *doomscrolling* (heatmap jam sibuk).

### 2. Fitur Jadwal / Catatan Tugas & Focus Mode — `Target: v1.0`
- **Ide Asli:** Memasukkan tugas dan menjalankan **Focus Mode** yang mengunci aplikasi pengganggu produktivitas hingga tugas selesai.
- **Pengembangan Lanjutan (v2):**
  - Tugas berulang (*recurring tasks* harian/mingguan).
  - Sinkronisasi *Focus Mode* lintas perangkat secara *real-time* (aktifkan Focus Mode di HP → browser Windows ikut terkunci otomatis lewat Supabase Realtime).

### 3. Fitur Saran Aktivitas Produktif / Hobi Baru — `Target: v1.0 (inti) + v2.0 (personalisasi)`
- **Ide Asli:** Memberi pilihan aktivitas lain atau mencoba hobi baru yang belum pernah dicoba sebagai pengganti *doomscrolling*.
- **Detail v1:** Kartu saran acak/berkategori (fisik, belajar, sosial, istirahat sehat, hobi) yang muncul tepat saat alert/blokir scroll aktif + daftar kustom user.
- **Detail v2:**
  - Pelacakan *"Hobi Baru Dicoba"* + rating apakah user suka aktivitas tersebut.
  - Saran berbasis konteks waktu & lokasi (mis. malam hari sarankan baca/jurnal, pagi/sore sarankan jogging/sosialisasi).

### 4. Fitur Tracking Produktivitas, Grafik & Streak 3 Level Api — `Target: v1.0 (inti) + v2–v4 (lintas pilar)`
- **Ide Asli:** Melacak produktivitas harian dari seluruh fitur aktif, menampilkannya dalam grafik, dan membangun *streak*.
- **Sistem Skor 3 Level Api & Mekanik Freeze/Thaw (Keputusan User 2026-12-06):**
  1. 🔥 **Berapi-api (Produktif):** Batas scroll tidak dilanggar **DAN** target produktivitas/tugas hari itu tercapai → *streak* lanjut/bertambah, dan menjadi syarat pencairan hari beku.
  2. 🟠 **Api Sedang (Bertahan):** Memenuhi salah satu saja — menyelesaikan minimal 1 tugas **ATAU** tidak melanggar batas scroll yang ditentukan sendiri → *streak* tetap lanjut di hari normal.
  3. 🪨 **Abu Gosong (Api Mati):** Tidak menyelesaikan apa pun (0 tugas) **DAN** melakukan *doomscrolling* → tanggal tersebut **membeku** (maksimal **3 hari beku**; harus dicairkan dengan hari **Berapi-api**, bila > 3 hari maka *streak* mulai dari 0 lagi).
- **Maskot Resmi — Sora (Konsep #20, Terkunci 2026-12-06):** Karakter awan minimalis yang fleksibel untuk seluruh modul:
  - **v1:** 10 state ekspresi lengkap (`Normal`, `Berapi-api`, `Api Sedang`, `Selesai`, `Fokus`, `Membeku 1/3–3/3`, `Abu Gosong`, `Bosan`) + App Icon & Tray Icon di `assets/mascot/sora/`.
  - **v2–v4:** Variasi pose Sora membawa properti tiap pilar (angkat barbel / lari untuk Olahraga, celengan / koin untuk Budgeting, mangkuk sehat untuk Kalori, serta kostum milestone *streak*).
- **Evolusi di v2–v4:** Bobot kontribusi dari jadwal olahraga selesai, pencatatan pengeluaran patuh budget, dan target kalori dapat diaktifkan secara opsional (*toggle* per pilar) agar pengguna memilih pilar mana yang ikut menghitung level api harian.

### 5. Fitur Olahraga (Scheduling, Visualisasi Tubuh, Alert) — `Target: v2.0 (Jadwal) & v4.0 (Visualisasi)`
- **Ide Asli:**
  - Membuat jadwal olahraga (gym, workout, jogging, olahraga luar ruangan) dengan pilihan mode tujuan: **gym**, **workout**, **diet**, atau **bulking**.
  - Pengingat/alert jadwal latihan.
  - **Ketergantungan Penting:** Mode tujuan (**diet / bulking / maintenance**) dan jadwal latihan di fitur ini **secara langsung memengaruhi target & pengingat kalori di Fitur Makanan**.
  - **Visualisasi Tubuh (v4):** Menampilkan progres fisik tubuh pengguna melalui visualisasi di aplikasi *(dengan catatan ekspektasi jujur dari user: visualisasi bersifat ilustratif/estimasi, tidak selalu 100% akurat secara medis)*.
- **Catatan Teknis:**
  - v2: Fokus pada jadwal, *log* latihan, pengingat, serta perhitungan estimasi TDEE / target kalori harian untuk diet vs bulking.
  - v4: Visualisasi tubuh aman & ringan bisa memakai **avatar 2D/3D parametrik** (berubah berdasarkan riwayat latihan, berat badan, dan konsistensi) tanpa perlu mengirim foto tubuh asli ke server (menjaga privasi pengguna open-source).

### 6. Fitur Budgeting / Tracking Uang (Counting, Suggestion, Alert) — `Target: v2.0 (Manual + Notif HP) & v4.0 (Opsi Email)`
- **Ide Asli:**
  - Fokus pada **uang keluar saja** (*expense tracking*) agar praktis, membantu kontrol konsumsi dan target menabung.
  - Dilengkapi **counting** (rekap pengeluaran), **suggestion** (saran penghematan/budget), dan **alert** (peringatan saat mendekati/melewati batas harian atau bulanan).
  - **2 Opsi Sumber Data:**
    1. **Mandiri / Manual:** Pengguna mencatat langsung pengeluaran di aplikasi.
    2. **Otomatis:** Membaca notifikasi transaksi bank/e-wallet atau email masuk *(tergantung apakah bank mengirim notifikasi/email)*.
- **Catatan Teknis & Mitigasi Risiko:**
  - **Jalur Terbaik untuk v2 (Android):** Gunakan `NotificationListenerService` di Android untuk membaca notifikasi transaksi dari aplikasi m-banking/e-wallet **secara lokal di perangkat** (parsing nominal + nama merchant dengan regex, lalu user tinggal konfirmasi/edit). Jauh lebih privat, gratis, dan tidak butuh verifikasi keamanan Google Gmail API yang berbayar.
  - **Jalur Email (v4 Opsional):** Karena proyek open-source, pembacaan email bank sebaiknya bersifat **opt-in lokal** (mis. konfigurasi IMAP/App Password sendiri oleh user *power-user* atau parser *self-hosted*), bukan akses OAuth terpusat ke inbox semua user.

### 7. Fitur Makanan (Kalori Tracking dari Foto, Suggestion, Alert) — `Target: v3.0`
- **Ide Asli:**
  - Pengguna memfoto makanan yang dikonsumsi → aplikasi mengestimasi dan menjumlahkan kalori harian.
  - Memberi **suggestion** (saran porsi/menu lanjutan) dan **alert** (peringatan jika kalori berlebih atau kurang dibanding target dari Fitur Olahraga: diet/bulking).
- **Catatan Teknis & Mitigasi Risiko:**
  - Karena aplikasi open-source (tanpa biaya langganan dari user), fitur foto → kalori sebaiknya memakai arsitektur **BYOK (Bring Your Own API Key)** — mis. pengguna memasukkan API Key Gemini/OpenAI gratis/pribadi mereka sendiri, atau memilih mode pencarian database makanan lokal (TKPI / OpenFoodFacts) secara gratis tanpa AI.
  - Selalu tampilkan hasil estimasi kalori sebagai **nilai dapat diedit** (*editable estimate*) agar pengguna mudah mengoreksi porsi.

### 8. Modul Tambahan dari Tujuan 4.1: Anti-Gooning / Filter Konten Dewasa — `Target: v2.0`
- **Ide Asli:** Disebutkan pada tujuan 4.1 (*"tidak terjebak lagi pada sistem doomscrolling dan gooning"*).
- **Rencana Implementasi:**
  - **Android:** Panduan/integrasi **Private DNS ramah keluarga** (mis. Cloudflare for Families `1.1.1.3` / NextDNS) + deteksi browser/kata kunci di `AccessibilityService` untuk memicu layar pengalihan & saran aktivitas.
  - **Windows:** Daftar blokir domain dewasa di Browser Extension + opsi integrasi DNS sistem.
  - **Prinsip Privasi:** Semua deteksi berjalan **100% lokal di perangkat**; tidak ada riwayat URL sensitif yang pernah diunggah ke Supabase.

---

## Cara Menggunakan Dokumen Ini di Sesi Berikutnya

Saat ingin mengaktifkan fitur dari v2, v3, atau v4:
1. Cukup sebutkan ke agen: *"Ayo kerjakan fitur [nama fitur] dari `docs/ROADMAP-AND-IDEAS.md`"* di folder `D:\Project Engineering\Stay Pro`.
2. Pecah fitur yang dipilih menjadi PRD tambahan (mis. `docs/PRD-v2-budgeting.md` atau perbarui `PRD-stay-pro.md`) sebelum mulai koding.
3. Catat setiap keputusan baru dan perubahan status di [CHANGELOG.md](./CHANGELOG.md).
