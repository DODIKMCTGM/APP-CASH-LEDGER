# Nabung Lock (v2.0.0 — Kotlin + Material Design 3 + MVVM)

Project Android Studio lengkap yang telah disempurnakan dari prototipe Java awal menjadi arsitektur produksi modern berbasis **Kotlin**, **Material Design 3**, **Room Database**, **DataStore**, **CameraX**, **WorkManager**, **ViewBinding**, dan **MVVM**.

## 1. Struktur Fitur (12 Halaman)
1. **Splash Screen** (`SplashActivity`)
2. **Onboarding** (`OnboardingActivity`) — 3 slide edukasi fitur & izin
3. **Dashboard** (`DashboardFragment`) — total tabungan, target, progress, jatah hari ini, status setoran, hari berhasil/terlewat, tombol cepat
4. **Buat / Ubah Target** (`CreateTargetActivity`) — Target Fleksibel & Target Wajib (dengan dialog peringatan khusus)
5. **Detail Target** (`TargetDetailActivity`) — hapus target fleksibel atau prosedur khusus penghentian target wajib (alasan tertulis + PIN)
6. **Kalender** (`CalendarFragment`) — referensi libur nasional, hari raya, semester, kenaikan kelas, pengaturan provinsi/kabupaten, dan tambah/hapus libur manual
7. **Foto Bukti** (`CameraProofActivity`) — CameraX preview, simpan foto lokal (`filesDir/proofs/`), validasi jatah harian wajib
8. **Riwayat** (`HistoryFragment`) — daftar transaksi + thumbnail foto bukti + dialog pratinjau & prosedur koreksi transparan
9. **Statistik** (`StatisticsFragment` + `SavingsChartView`) — total tabungan, grafik perkembangan setoran, ekspor laporan CSV
10. **Pengaturan** (`SettingsFragment`) — PIN, pembatasan aplikasi, Backup/Restore JSON lokal, muat ulang referensi libur
11. **Pengaturan Aplikasi yang Dibatasi** (`AppLockSettingsActivity`) — pemilih manual (WhatsApp, TikTok, Mobile Legends, Free Fire, PUBG Mobile, & aplikasi pengguna lain) + izin Usage Access & Overlay
12. **Halaman PIN** (`PinActivity`) — 6 digit PIN yang di-hash dengan **PBKDF2WithHmacSHA256 + salt acak 16-byte** (bukan teks biasa)

Plus `LockOverlayActivity` yang ditampilkan secara sopan ketika pengguna membuka aplikasi pilihan saat setoran wajib hari ini belum tercatat.

## 2. Daftar Izin Android
- `CAMERA`: Mengambil foto bukti celengan melalui CameraX.
- `POST_NOTIFICATIONS`: Pengingat setoran harian dan notifikasi status layanan pembatasan.
- `PACKAGE_USAGE_STATS` (Usage Access — diaktifkan manual pengguna): Mendeteksi aplikasi pilihan yang dibuka.
- `SYSTEM_ALERT_WINDOW` (Display over other apps — diaktifkan manual pengguna): Menampilkan pengingat saat aplikasi dibatasi dibuka.
- `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_SPECIAL_USE`: Menjalankan layanan pemantauan pembatasan aplikasi.
- `RECEIVE_BOOT_COMPLETED`: Memulihkan sinkronisasi kewajiban dan layanan setelah HP restart.
- `QUERY_ALL_PACKAGES`: Menampilkan daftar aplikasi terinstal agar pengguna dapat memilih sendiri aplikasi yang dibatasi.

**Catatan Keamanan:** Aplikasi ini **tidak** menggunakan Accessibility Service tersembunyi, **tidak** mengunci seluruh HP, serta memiliki *safety allowlist* permanen sehingga **Telepon, Panggilan Darurat, Settings, SystemUI, dan Launcher** tidak pernah dibatasi.

## 3. Cara Build APK (Debug & Release) di Android Studio
> Catatan: Project ini telah divalidasi secara statis (XML, referensi resource, struktur Kotlin), namun build binary APK tidak dijalankan di lingkungan pembuatan karena ketiadaan Android SDK/Gradle dan akses internet di sandbox.

### Melalui Android Studio:
1. Ekstrak `NabungLock_AndroidStudio_v2.zip`.
2. Buka folder `NabungLock` di Android Studio (Ladybug 2024.2+ atau lebih baru disarankan).
3. Tunggu **Gradle Sync** selesai (pastikan internet aktif untuk mengunduh dependency AndroidX, Room, CameraX, dll.).
4. **Build Debug APK:** `Build > Build Bundle(s) / APK(s) > Build APK(s)` -> hasil di `app/build/outputs/apk/debug/app-debug.apk`.
5. **Build Release APK:**
   - Salin `keystore.properties.example` menjadi `keystore.properties` dan isi kredensial keystore release Anda (buat melalui `Build > Generate Signed Bundle / APK...`).
   - Pilih `Build > Build Bundle(s) / APK(s) > Build APK(s)` dengan Build Variant `release` -> hasil di `app/build/outputs/apk/release/app-release.apk`.

### Melalui Terminal (dengan Gradle / Android Studio JDK):
```bash
# Jalankan unit test
./gradlew testDebugUnitTest

# Build APK Debug
./gradlew assembleDebug

# Build APK Release (setelah keystore.properties diisi)
./gradlew assembleRelease
```

## 4. Batasan Platform Android & Alternatif Aman
- **Penguncian Aplikasi:** Android membatasi penghentian paksa aplikasi lain demi keamanan sistem. Nabung Lock menggunakan `UsageStatsManager` + `LockOverlayActivity` sebagai alternatif yang sah, ringan, dan transparan dengan persetujuan pengguna.
- **Kalender Libur Daerah:** Jadwal libur semester/kenaikan kelas berbeda antarprovinsi dan kabupaten/kota. Data awal 2025–2027 disertakan sebagai referensi nasional; pengguna dapat menyesuaikan provinsi/kabupaten dan menambah tanggal manual sesuai SK Dinas Pendidikan setempat.
- **Verifikasi Foto:** Foto bukti disimpan sebagai dokumentasi pribadi di penyimpanan lokal. Aplikasi tidak mengklaim foto dapat memverifikasi secara otomatis bahwa uang benar-benar masuk ke celengan.

## 5. Daftar Uji Manual (Setelah Build di Perangkat)
- [ ] Buat Target Fleksibel, ubah nominal, dan hapus target.
- [ ] Buat Target Wajib -> pastikan dialog peringatan muncul sebelum mulai.
- [ ] Coba hentikan Target Wajib -> pastikan wajib alasan ≥ 10 karakter + verifikasi PIN.
- [ ] Uji setoran hari wajib dengan nominal sesuai jatah (diterima) & tidak sesuai jatah (ditolak).
- [ ] Uji hari Minggu / tambah tanggal libur sekolah manual -> pastikan status berubah menjadi Hari Bebas tanpa tunggakan.
- [ ] Pastikan hari wajib sebelumnya yang terlewat tercatat `MISSED` dan tidak terhapus.
- [ ] Ambil foto bukti via CameraX -> cek pratinjau di Riwayat.
- [ ] Ekspor CSV di Statistik & Backup/Restore JSON di Pengaturan.
- [ ] Aktifkan Usage Access & Overlay -> pilih aplikasi (WhatsApp/game) -> pastikan pengingat muncul saat belum setor dan terbuka otomatis setelah setor.
- [ ] Restart HP -> pastikan layanan dan data lokal tetap aman.


## 6. Pembaruan v3.0.0 (Revisi)
1. **Penguncian Aplikasi Lebih Ketat (`AppLockMonitorService`, `UsageStatsHelper`, `LockOverlayActivity`)**:
   - Polling dipercepat menjadi **400ms** saat layar menyala (`PowerManager.isInteractive`) dan **2500ms** saat layar mati agar hemat baterai.
   - Fallback `INTERVAL_BEST` jika aplikasi terkunci sudah terbuka sebelumnya.
   - Tombol **Back** pada layar penguncian langsung mengembalikan pengguna ke Layar Utama (`CATEGORY_HOME`).
   - *Safety allowlist* tetap aktif (Telepon, Panggilan Darurat, Settings, SystemUI, Launcher).
2. **Pengingat & Kunci Otomatis Jam 06:00 Pagi (Khusus Target Wajib)**:
   - `DailyReminderScheduler` & `DailyReminderReceiver` menjadwalkan notifikasi harian jam **06:00** (ikut dipulihkan saat HP restart).
   - Mulai jam 06:00, jika ada **Target Wajib** yang belum menyetor foto bukti pada hari wajib (Senin–Sabtu non-libur), membuka aplikasi terkunci memunculkan overlay + notifikasi:
     `Mohon anda menabung dulu Rp [terkumpul] sampai Rp [target]`
   - **Target Fleksibel** tidak pernah memicu kunci aplikasi maupun kewajiban jam 06:00.
3. **Kartu Akun TikTok & Dark Mode**:
   - Kartu akun TikTok `@da_fd5` (`https://www.tiktok.com/@da_fd5?lang=id-ID`) tampil di **Dashboard** dan **Pengaturan** dan dapat diketuk langsung.
   - Untuk memakai foto profil asli Anda, cukup ganti file `app/src/main/res/drawable/ic_tiktok_avatar.xml` dengan gambar `ic_tiktok_avatar.png` / `.jpg` bernama sama.
   - **Dark Mode** penuh (`values-night/colors.xml` & `values-night/themes.xml`) dengan pilihan **Sistem / Terang / Gelap** di menu Pengaturan.
4. **Perbaikan Bug Input Nominal**:
   - Penambahan `Formatters.parseRupiahInput()` agar input berformat titik/koma (mis. `10.000`) tidak gagal dibaca.
   - Validasi kini mengecek tipe target secara tepat: **WAJIB** (hari wajib) terkunci tepat sama dengan jatah harian (tidak boleh lebih/kurang), sedangkan **FLEKSIBEL** (atau hari bebas) bebas nominal `> Rp0`.
5. **Multi-Target & Tambah/Kurangi Total Tabungan (Wajib Alasan)**:
   - Mendukung **2 atau lebih target aktif sekaligus** dengan kewajiban harian per target (composite primary key Room v2).
   - Tombol **+ Tambah** dan **− Kurangi** langsung di kartu Total Tabungan pada Dashboard dengan kolom **Alasan wajib diisi**.
   - Seluruh pemasukan (`+`) dan pengeluaran (`−`) masuk ke **Riwayat** lengkap dengan alasan, nama target, dan chip filter (**Semua / Pemasukan / Pengeluaran**).
   - Backup/Restore JSON & ekspor CSV diperbarui untuk menyertakan tipe transaksi (`DEPOSIT` / `WITHDRAWAL`).
