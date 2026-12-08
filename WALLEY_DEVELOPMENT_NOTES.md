# Walley Mobile Apps - Catatan Pengembangan

Catatan status pengembangan Walley berdasarkan audit source code aktual. Perbarui file ini setiap kali
ada fitur yang selesai, bug yang diperbaiki, atau hasil pengujian baru.

- Terakhir diperbarui: 7 Desember 2026
- Dasar: audit source code 7 Desember 2026 (termasuk perubahan yang belum di-commit)
- Commit terakhir: `bac196a` (2 Desember 2026). Saat audit ada 35 file berubah/baru yang belum di-commit.

## Cara membaca

Tanda status:

- `[x]` Sudah selesai (terbukti lewat pengujian atau terlihat berjalan)
- `[ ]` Belum dikerjakan
- `[~]` Sedang dikerjakan / sebagian (kode ada tetapi belum lengkap)
- `[!]` Perlu diperbaiki atau diverifikasi

Tanda bukti:

- **E** = terlihat langsung di emulator
- **U** = ada unit test yang lulus
- **L** = ada layout test (instrumented) yang lulus
- **K** = hanya ditemukan di kode, belum terbukti berjalan

Lokasi file kode ditulis relatif terhadap `app/src/main/java/com/example/walley/`, kecuali disebut lain.
Test berada di `app/src/test/...` (unit) dan `app/src/androidTest/...` (instrumented).

## Gambaran teknis

- Satu modul `app`, Kotlin + Jetpack Compose (Material3, BOM 2026.02.01), AGP 9.4.1, minSdk 24, targetSdk 35.
- `applicationId` = `com.example.walleyapp`, `namespace` = `com.example.walley`.
- Arsitektur: halaman Compose -> `TransactionsViewModel` (satu instance bersama, scope Activity) -> Repository -> SQLite (`WalleySQLiteHelper`, bukan Room) + SharedPreferences (`AppPreferences`), dengan StateFlow.
- `AuthViewModel` -> `AuthRepository` (Firebase Auth + Credential Manager) dan `CloudSyncRepository` (Firestore).
- Navigasi (`ui/navigation/WalleyNavGraph.kt`): Onboarding, tiga tab (Transaksi, Ringkasan, Anggaran), Tinjau, Tambah, Pengaturan & Sumber.
- Firebase: plugin `google-services` hanya aktif jika `app/google-services.json` ada. Saat audit file ini **tidak ada**.

---

## 1. Fitur yang sudah selesai

### Transaksi (`ui/screens/transactions/TransactionsScreen.kt`, `TransactionsViewModel.kt`)
- [x] Daftar transaksi per bulan dengan tombol bulan sebelumnya/berikutnya. **E**
- [x] Kartu header navy: total pengeluaran, pemasukan, dan sisa anggaran bulanan. **E**
- [x] Kelompok per hari ("Hari ini", "Kemarin", tanggal), dihitung ulang saat aplikasi kembali aktif (`util/DayGroupLabel.kt`, `MainActivity.onResume`). **U (11 test), E**
- [x] Subtotal per hari dengan tanda + atau -. **E**
- [x] Tombol + ke Tambah Transaksi dan ikon pengaturan ke Pengaturan & Sumber. **E**
- [x] Logika pencarian merchant/catatan dan filter jenis, kategori, sumber (`util/TransactionFilter.kt`). **U (11 test)**

### Ringkasan (`ui/screens/summary/SummaryScreen.kt`)
- [x] Pemilih bulan, total pengeluaran, total pemasukan, selisih bersih, jumlah transaksi, persen dari anggaran. **E**
- [x] Rincian per kategori, urut terbesar, persen Largest Remainder (total 100%), porsi kecil "<1%" (`util/CategoryBreakdown.kt`). **U (10 test), E**
- [x] Daftar batas anggaran per kategori dengan status hampir habis / melebihi. **E**
- [x] Penyimpanan batas anggaran bulanan dan per kategori; nilai bawaan tidak pernah ditulis ke penyimpanan (`model/BudgetLimits.kt`, `data/repository/BudgetRepository.kt`, `data/local/AppPreferences.kt`). **U (5 test)**

### Anggaran (`ui/screens/budget/BudgetScreen.kt`)
- [x] Kartu navy: sisa anggaran (34sp, mengecil otomatis jika tidak muat), progress bar, "Rp X terpakai dari Rp Y", persen, pill status Aman / Hampir habis / Melebihi batas (`util/BudgetStatus.kt`). **U (8 test), L, E**
- [x] Status sama persis dengan aturan notifikasi (80% hampir habis, 100% melebihi). **U**
- [x] Jatah aman hari ini, sisa hari, dan baris "terpakai hari ini" (`util/BudgetForecast.kt`). **U (18 test), L, E**
- [x] Kartu perkiraan akhir bulan: dalam batas, pas-pasan, perkiraan lebih, data belum cukup (minimal 5 hari dan 3 transaksi); transaksi besar tidak rutin dihitung sekali. **U, L, E**
- [x] Satu kartu daftar kategori: ikon, sisa/lebih, "Rp X dari Rp Y", bar cyan/amber/merah, petunjuk perkiraan per kategori. **L, E**
- [x] Satu sumber batas anggaran untuk Transaksi, Ringkasan, Anggaran, dan notifikasi (Makan & Minum bawaan Rp1.000.000). **U**
- [x] Tampilan bebas teks terpotong/bertabrakan di lebar 320/360/390dp dan font 1.0/1.3 untuk 6 kondisi (`app/src/androidTest/.../budget/BudgetCardsLayoutTest.kt`). **L**

### Tambah Transaksi (`ui/screens/add/AddTransactionScreen.kt`)
- [x] Pilihan Pengeluaran/Pemasukan, nominal, merchant/deskripsi, kategori (5 bawaan), tanggal & jam, catatan. **E** (transaksi manual tersimpan di database emulator)
- [x] Validasi nominal lebih dari 0 dan tanggal tidak boleh di masa depan (`util/TransactionDateTime.kt`, `ui/components/TransactionDateTimeField.kt`). **U (8 test)**

### Pengaturan dan Sumber (`ui/screens/sources/AppSourcesScreen.kt`)
- [x] Daftar 20 sumber (Gmail, 5 e-wallet, 14 bank) dengan tombol aktif/nonaktif, dikelompokkan per jenis. **E** (20 sumber di database emulator)

### Onboarding (`ui/screens/onboarding/OnboardingScreen.kt`)
- [x] Dua langkah: pilih Mode Lokal atau Google, lalu penjelasan izin baca notifikasi dengan tombol ke pengaturan sistem. **E**
- [x] Onboarding dilewati jika sudah pernah selesai (`onboarding_completed`). **E**

### Notifikasi dan parsing otomatis (folder `parser/`, `notification/`)
- [x] Parser GoPay, DANA, OVO, ShopeePay, BCA, Mandiri, BNI, SeaBank, BRImo dan bank lain, serta Gmail transfer masuk; promo/OTP diabaikan (`parser/NotificationParserEngine.kt` dan parser per aplikasi). **U (16 test)**
- [x] Aturan per jenis sumber: Gmail hanya pemasukan, m-banking hanya pengeluaran, e-wallet keduanya. **U**
- [x] Logika peringatan anggaran 80% dan 100%, maksimal sekali per bulan per cakupan (`notification/BudgetAlertEvaluator.kt`). **U (10 test)**

### Database dan penyimpanan (`data/local/WalleySQLiteHelper.kt`, `data/local/AppPreferences.kt`)
- [x] SQLite versi 3 (`walley_native.db`) dengan tabel `transactions`, `merchant_mappings`, `app_sources`; migrasi tidak menghapus transaksi. **E** (`user_version=3`)
- [x] SharedPreferences `walley_app_prefs`: onboarding, mode penyimpanan, waktu sinkron terakhir, batas anggaran, kunci peringatan terkirim. **E** (sebagian nilai terlihat), **U** (batas anggaran)

### Navigasi dan tema
- [x] Bottom nav tiga tab dengan transisi fade-through, satu ViewModel bersama (`ui/navigation/WalleyNavGraph.kt`). **E**
- [x] Ikon SVG/Lucide di `app/src/main/res/drawable/ic_*.xml` dan `ui/components/WalleyIcons.kt`. **E**

### Pengujian dan build
- [x] Build debug dan APK test berhasil (`./gradlew clean assembleDebug assembleDebugAndroidTest`).
- [x] 98 unit test lulus, 0 gagal.
- [x] Lint debug: 0 error, 43 warning.
- [x] `BudgetCardsLayoutTest` lulus di emulator.

---

## 2. Fitur yang sedang dikerjakan / perlu verifikasi

Kode sudah ada tetapi belum lengkap atau belum terbukti berjalan.

### Transaksi
- [~] Tampilan pencarian & filter (`ui/components/TransactionFilterControls.kt`): logika teruji, tampilannya belum diverifikasi ulang di emulator. **K**
- [~] Banner "N transaksi perlu ditinjau" dan tampilan kosong ("belum ada transaksi" / "tidak ada yang cocok"). **K**

### Ringkasan
- [~] Dialog "Atur batas anggaran" (`ui/components/BudgetLimitDialog.kt`): penyimpanan teruji, dialognya belum diverifikasi ulang di audit ini. **K**

### Anggaran
- [~] Batas anggaran hanya bisa diatur dari Ringkasan, belum dari halaman Anggaran.

### Tinjau Transaksi (`ui/screens/review/ReviewTransactionScreen.kt`)
- [~] Edit nominal, merchant, jenis, kategori, tanggal & jam, catatan, lalu simpan (status perlu ditinjau ikut hilang). **K**
- [~] Kategori yang dikoreksi diingat sebagai pemetaan merchant dan dipakai untuk transaksi otomatis berikutnya. **K**, E (1 pemetaan di database)
- [~] Menampilkan "Isi notifikasi asli" untuk transaksi otomatis. **K**
- [~] Hapus transaksi. **K**

### Pengaturan dan Sumber
- [~] Waktu terakhir sumber dibaca: kode ada, belum pernah terisi di emulator. **K**
- [~] Kartu Akun & Sinkronisasi (login, sinkronkan sekarang, keluar). **K**

### Notifikasi dan parsing otomatis
- [!] Parsing notifikasi belum terbukti di perangkat. Listener (`service/WalleyNotificationListenerService.kt`) aktif di emulator, tetapi belum ada satu pun transaksi otomatis tercatat.
- [!] Notifikasi peringatan anggaran (`notification/BudgetAlertManager.kt`, `notification/BudgetNotifier.kt`) belum pernah tampil: izin `POST_NOTIFICATIONS` ditolak di emulator.
- [!] OVO, ShopeePay, LinkAja, dan bank selain BCA memakai parser umum (`parser/IndonesianBankParser.kt`); ketepatan untuk format notifikasi asli belum diverifikasi.
- [~] Notifikasi tidak ter-parse tetapi mirip pengeluaran disimpan sebagai "Perlu ditinjau" dengan nominal 0. **K**

### Autentikasi dan sinkronisasi (`data/auth/AuthRepository.kt`, `ui/auth/AuthViewModel.kt`, `data/sync/CloudSyncRepository.kt`)
- [~] Alur login Google (Credential Manager -> Firebase Auth) lengkap di kode, tetapi belum bisa dipakai karena `app/google-services.json` tidak ada. **K**
- [~] Sinkronisasi transaksi dan pemetaan merchant ke Firestore dengan listener realtime. **K**
- [~] Kembali ke mode lokal jika sesi login habis. **K**
- Panduan konfigurasi: `FIREBASE_SETUP.md`.

---

## 3. Fitur yang belum dibuat

- [ ] Mengatur batas anggaran langsung dari halaman Anggaran.
- [ ] Melihat anggaran bulan sebelumnya (Anggaran hanya menampilkan bulan berjalan).
- [ ] Grafik tren pengeluaran antar bulan.
- [ ] Kategori kustom (sekarang tetap 5 kategori bawaan di `model/Category.kt`).
- [ ] Konfirmasi dan undo saat menghapus transaksi.
- [ ] Ekspor / impor data (CSV / PDF).
- [ ] Backup manual di luar Firestore.
- [ ] Sinkronisasi batas anggaran dan pengaturan sumber antar perangkat.
- [ ] Hapus akun / data cloud.
- [ ] Tema gelap (`ui/theme/Theme.kt` hanya tema terang).
- [ ] Pengingat mencatat transaksi.
- [ ] Unit test untuk ViewModel, repository, SQLite, sinkronisasi, autentikasi, listener service.
- [ ] Test tampilan untuk layar selain kartu Anggaran.
- [ ] Persiapan rilis: `applicationId` final (bukan `com.example.*`), signing config rilis, minify/R8, kebijakan privasi.

---

## 4. Daftar bug dan kekurangan

Terkonfirmasi lewat pengujian:

- [!] `ExampleInstrumentedTest` gagal: mengharapkan `com.example.walley`, padahal ID aplikasi `com.example.walleyapp` (`app/src/androidTest/java/com/example/walley/ExampleInstrumentedTest.kt:22`).

Ditemukan di kode (belum direproduksi):

- [!] Klaim privasi tidak sesuai: onboarding menulis "Teks notifikasi tidak disimpan" (`ui/screens/onboarding/OnboardingScreen.kt:543`), padahal teks disimpan sebagai `rawText` di database lokal dan ditampilkan di Tinjau.
- [!] Sinkronisasi: transaksi yang dihapus saat mode lokal bisa muncul lagi dari cloud; data cloud selalu menimpa editan lokal tanpa membandingkan `updatedAt` (`data/sync/CloudSyncRepository.kt:80-87`).
- [!] Persen anggaran di Ringkasan dihitung dengan Float, bisa berbeda 1% dari Anggaran (contoh 830rb/1jt: Ringkasan 82%, Anggaran 83%).
- [!] Hapus transaksi langsung terjadi tanpa konfirmasi (`ui/screens/review/ReviewTransactionScreen.kt:100-104`).
- [!] Izin `POST_NOTIFICATIONS` hanya diminta saat menyimpan batas di Ringkasan; pengguna yang memakai batas bawaan tidak pernah ditanya sehingga peringatan tidak tampil.
- [!] Peringatan anggaran tidak dicek ulang saat batas anggaran diturunkan (hanya saat transaksi pengeluaran disimpan).
- [!] Deduplikasi notifikasi hanya 10 detik di memori: dua pembayaran identik dalam 10 detik bisa tercatat satu; notifikasi yang di-update setelah 10 detik bisa tercatat ganda. Waktu transaksi memakai jam proses, bukan `postTime`.
- [!] Label "X sumber aktif" di bawah judul Email menghitung semua jenis sumber (`ui/screens/sources/AppSourcesScreen.kt:156`).
- [!] Pelanggaran aturan ikon AGENTS.md: `Icons.Rounded.Email` di `ui/screens/sources/AppSourcesScreen.kt:310`; impor ikon Material di `ui/navigation/WalleyScreen.kt` (field `icon` tidak dipakai).
- [!] Ikon tidak konsisten: Hiburan dan Lainnya memakai ikon Shopping di daftar Transaksi (`TransactionItemRow`); ikon tab Anggaran (`WalleyIcons.Budget`) hanya lingkaran polos.
- [!] Header Transaksi pecah di lebar 320dp dengan font 1.3.
- [!] Pemilih bulan Transaksi/Ringkasan bisa maju ke bulan mendatang tanpa batas.
- [!] Teks berbahasa Inggris: tagline onboarding "Small spends, all accounted for.", `contentDescription = "Settings"` di Ringkasan.
- [!] Kode mati / sisa template: `AppSource.MOCK_SOURCES` (`model/AppSource.kt`), `ExampleUnitTest`, `backup_rules.xml` dan `data_extraction_rules.xml` masih template sementara `allowBackup=true`.
- [!] 43 warning lint (versi dependency, `UseKtx`, 8 resource tidak terpakai).
- [!] 35 file perubahan belum di-commit (risiko kehilangan pekerjaan).

---

## 5. Rencana pengembangan berikutnya

### Prioritas tinggi (stabilitas dan kejujuran data)
- [ ] Commit perubahan yang ada sekarang.
- [ ] Selaraskan klaim privasi `rawText`: ubah teks onboarding atau berhenti menyimpan teks notifikasi.
- [ ] Tambahkan konfirmasi sebelum menghapus transaksi.
- [ ] Minta izin `POST_NOTIFICATIONS` di onboarding atau saat pertama kali masuk.
- [ ] Verifikasi parsing notifikasi di perangkat nyata (minimal GoPay, DANA, BCA, Gmail).
- [ ] Perbaiki `ExampleInstrumentedTest`.

### Prioritas menengah (konsistensi dan kelengkapan)
- [ ] Hitung persen di Ringkasan dengan `BudgetStatus` agar sama dengan Anggaran.
- [ ] Tombol "Atur batas anggaran" di halaman Anggaran.
- [ ] Perbaiki ikon: tab Anggaran, ikon kategori di daftar Transaksi, `Icons.Rounded.Email`.
- [ ] Pasang Firebase (`google-services.json`), uji login, perbaiki penggabungan sinkronisasi (penanda hapus, perbandingan `updatedAt`).
- [ ] Cek ulang peringatan anggaran setiap kali batas diubah.
- [ ] Perbaiki label "sumber aktif" dan header Transaksi di layar sempit.
- [ ] Tambah test untuk repository/SQLite dan listener service.

### Prioritas rendah (merapikan)
- [ ] Hapus `MOCK_SOURCES` dan impor ikon Material yang tidak terpakai.
- [ ] Terjemahkan teks berbahasa Inggris.
- [ ] Atur aturan backup data.
- [ ] Batasi pemilih bulan agar tidak bisa maju ke masa depan.
- [ ] Tindaklanjuti warning lint.

### Jangka panjang
- [ ] Kategori kustom.
- [ ] Riwayat anggaran per bulan dan grafik tren.
- [ ] Ekspor CSV / PDF.
- [ ] Tema gelap.
- [ ] Sinkronisasi batas anggaran dan pengaturan sumber.
- [ ] Persiapan rilis: applicationId, signing, R8, kebijakan privasi, listing Play Store.

---

## 6. Riwayat pengerjaan

Tanggal commit diambil dari `git log`. Untuk pekerjaan yang belum di-commit, tanggal yang tersedia hanya
tanggal file terakhir diubah, bukan tanggal pasti fitur selesai.

### Sudah di-commit
| Tanggal | Commit | Keterangan |
|---|---|---|
| 29 Nov 2026 | `205ae49` | Initial commit (95 file). |
| 1 Des 2026 | `7e9c0e1` | "perbaikan bug" (33 file). |
| 2 Des 2026 | `bac196a` | "halaman utama & login page" (43 file): login Google & sinkronisasi Firestore (`AuthRepository`, `AuthViewModel`, `CloudSyncRepository`), parser Gmail transfer bank, onboarding baru, layar Pengaturan & Sumber, `FIREBASE_SETUP.md`, `AGENTS.md`, ikon drawable baru. |

### Belum di-commit (tanggal file terakhir diubah)
| Tanggal file | Pekerjaan | File utama |
|---|---|---|
| 3 Des 2026 | Penyimpanan batas anggaran, dialog atur batas, evaluator & notifier peringatan anggaran | `data/repository/BudgetRepository.kt`, `ui/components/BudgetLimitDialog.kt`, `notification/BudgetAlertEvaluator.kt`, `notification/BudgetNotifier.kt`, `BudgetAlertEvaluatorTest.kt` |
| 6 Des 2026 | Pencarian & filter transaksi | `util/TransactionFilter.kt`, `ui/components/TransactionFilterControls.kt`, `ic_search.xml`, `ic_filter.xml`, `TransactionFilterTest.kt` |
| 6 Des 2026 | Input tanggal & jam transaksi, label "Hari ini/Kemarin" | `util/TransactionDateTime.kt`, `ui/components/TransactionDateTimeField.kt`, `util/DayGroupLabel.kt` + test |
| 6 Des 2026 | Perhitungan per kategori di Ringkasan | `util/CategoryBreakdown.kt`, `CategoryBreakdownTest.kt` |
| 6 Des 2026 | Satu sumber batas anggaran (`BudgetLimits`, `BudgetDefaults`) | `model/BudgetLimits.kt`, `model/BudgetConfig.kt`, `BudgetLimitsTest.kt` |
| 6 Des 2026 | Status anggaran, proyeksi akhir bulan, jatah harian | `util/BudgetStatus.kt`, `util/BudgetForecast.kt` + test |
| 6 Des 2026 | Desain ulang halaman Anggaran (desain C) dan layout test | `ui/screens/budget/BudgetScreen.kt`, `BudgetCardsLayoutTest.kt` |
| 6 Des 2026 | Penyesuaian lain | `MainActivity.kt`, `WalleyNavGraph.kt`, `TransactionsScreen.kt`, `TransactionsViewModel.kt`, `SummaryScreen.kt`, `AddTransactionScreen.kt`, `ReviewTransactionScreen.kt`, `NotificationParserEngine.kt`, `BudgetAlertManager.kt`, `Color.kt` |

### Log pembaruan catatan
| Tanggal | Perubahan |
|---|---|
| 7 Des 2026 | Catatan dibuat dari audit source code, build, unit test, lint, dan instrumented test. |
