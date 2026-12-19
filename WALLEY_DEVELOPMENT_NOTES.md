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
| 11 Des 2026 | Hapus `org.gradle.java.home`, `org.gradle.java.installations.auto-detect=false`, dan `org.gradle.java.installations.paths` (path JDK macOS) dari `gradle.properties` karena menyebabkan error "Java home supplied is invalid" di Windows. JDK sekarang mengikuti pengaturan Gradle JDK di Android Studio masing-masing. |
| 11 Des 2026 | Laporan progres PAB diisi dari template tim: `Laporan Progres Proyek PAB - Walley.docx` dan `.pdf` (24 halaman). Berisi use case diagram (14 UC), peta navigasi, daftar layar L-01 s.d. L-08 + D-01/D-02, tangkapan layar emulator (email akun ditutup), dan progres keseluruhan 83%. Isian yang hanya bisa diisi tim ditandai kuning `[diisi tim]`. Kode aplikasi tidak diubah. |
| 15 Des 2026 | Halaman Ringkasan (`SummaryScreen.kt`) dirapikan: grafik donat Per kategori (ketuk baris untuk menyorot), kartu "Insight bulan ini", "Dibanding bulan lalu" (abu-abu netral jika bulan lalu kosong), "Transaksi terbesar" (3 teratas + tanggal), dan "Status anggaran" (jumlah kategori aman/hampir habis/melebihi, klik membuka tab Anggaran; tombol Atur batas anggaran di judulnya). Daftar batas per kategori dihapus dari Ringkasan karena sudah ada di tab Anggaran. Teks minimal 11sp. Diuji build debug + emulator, mode terang dan gelap. |
| 18 Des 2026 | Perbaikan tampilan kecil: teks "dari anggaran" dan "Sisa" di kartu atas Transaksi dibuat lebih besar (13sp) dan lebih terang; titik di ujung kanan progress bar (stop indicator Material3) dihapus di Transaksi, Anggaran, dan Ringkasan sehingga 0% terlihat kosong; baris kategori di halaman Anggaran kini menampilkan persen terpakai di kanan. File: `TransactionsScreen.kt`, `BudgetScreen.kt`, `SummaryScreen.kt`. Diuji build debug + emulator (data kosong, 0%). |
| 18 Des 2026 | Anggaran kosong untuk pengguna baru: halaman Anggaran, kartu atas Transaksi, dan Ringkasan (Status anggaran + Insight) menampilkan keadaan kosong jika batas belum disimpan; `BudgetDefaults` kini hanya isian awal dialog (dialog bisa langsung Simpan untuk pengaturan pertama). Notifikasi anggaran hanya memakai batas yang disimpan. Batas anggaran punya pemilik (`budget_owner`: uid Google atau "local"); logout tidak menghapus batas, tetapi masuk dengan akun/mode berbeda menghapus batas dan riwayat peringatan anggaran. File: `BudgetLimits.kt`, `AppPreferences.kt`, `BudgetRepository.kt`, `AuthRepository.kt`, `BudgetLimitDialog.kt`, `BudgetScreen.kt`, `TransactionsScreen.kt`, `SummaryScreen.kt`, `BudgetAlertManager.kt`. Diuji build debug + emulator mode lokal (akun lain disimulasikan lewat `budget_owner`; login Google tidak diuji). Catatan: 4 tes `BudgetLimitsTest` sudah gagal sebelum perubahan ini karena masih mengharapkan kategori bawaan "Makan & Minum". |
| 18 Des 2026 | Tes alur pengguna baru dari awal di emulator (mode lokal): Keluar, Lanjutkan tanpa login, Nanti saja; Transaksi dan Anggaran kosong; Atur batas anggaran, total diubah ke Rp 2.500.000, Simpan; Anggaran, Transaksi, dan Ringkasan langsung menampilkan angka. Lolos. |
| 18 Des 2026 | Pemilih bulan di Transaksi dan Ringkasan tidak bisa melewati bulan berjalan (mengikuti tanggal HP). Komponen bersama baru `ui/components/MonthSwitcher.kt` (`MAX_MONTH_OFFSET = 0`, `canGoToNextMonth`): panah kanan tetap di tempat tetapi redup (alpha 0,3), tidak bisa ditekan, dan contentDescription "Bulan berikutnya belum tersedia" saat di bulan berjalan; panah kiri tetap bisa mundur. `TransactionsScreen.kt` dan `SummaryScreen.kt` memakai komponen ini. Diuji build debug + emulator di kedua tab: panah kanan ditekan 4 kali di Desember tetap Desember; mundur 2 bulan lalu maju 4 kali berhenti di Desember 2026; mode terang dan gelap. Tidak ada swipe untuk ganti bulan, jadi tidak ada batas tambahan. |
| 18 Des 2026 | Tema gelap menyeluruh (saran pengguna: tema HP gelap tapi kotak tetap putih). `ui/theme/Color.kt`: `WalleyCardWhite`, `WalleyLightBackground`, `WalleyCardBorder`, `TextDarkPrimary/Secondary/Muted`, `BadgeManualBg` kini mengikuti tema (getter @Composable dari MaterialTheme.colorScheme), nilai tetap dipindah ke `*Fixed`; tambah `InkFixed`, `IconTileCyan`, `isWalleyDark`. Tile pastel dan teks/ikon navy di Onboarding, Pengaturan & Sumber, pemilih tanggal, Anggaran, Transaksi, Tinjau dibuat ikut tema; ikon dialog Atur Batas Anggaran terlihat di gelap; tombol navy diberi garis tepi di mode gelap. Mode gelap: ikut setelan HP sampai sakelar di menu dipakai, pilihan disimpan (`AppPreferences` key `dark_mode`), ikon status bar menyesuaikan. Diuji di emulator: HP gelap -> aplikasi langsung gelap (Transaksi, Anggaran, Ringkasan, dialog, menu, Onboarding); sakelar ke terang lalu restart tetap terang, ke gelap lalu restart tetap gelap; anggaran tetap ada setelah keluar-masuk mode lokal. Unit test: 98, 4 gagal lama (`BudgetLimitsTest`), tidak ada yang baru. Layar Tambah Transaksi, Tinjau, dan Pengaturan & Sumber belum dilihat langsung di mode gelap. |
| 18 Des 2026 | Konfirmasi hapus transaksi: tombol Hapus di Tinjau transaksi kini membuka dialog "Yakin hapus transaksi?" (nama merchant dan nominal, tombol Batal dan Hapus merah, ikon `ic_trash`); transaksi baru dihapus setelah Hapus di dialog ditekan. Satu-satunya jalur hapus ada di `ReviewTransactionScreen.kt`. Diuji di emulator: transaksi tes Rp 15.000 dibuat, Hapus lalu Batal (transaksi tetap ada, tetap di layar Tinjau), Hapus lalu Hapus (transaksi hilang, daftar kosong); mode terang dan gelap. Temuan mode gelap di Tambah/Tinjau: tombol jenis (Pengeluaran/Pemasukan, Keluar/Masuk) dan kategori yang terpilih kurang terlihat bedanya. |
| 18 Des 2026 | Pilihan aktif lebih jelas di mode gelap: warna baru `SelectedFill`/`OnSelectedFill` di `Color.kt` (navy + teks putih di mode terang, cyan + teks gelap di mode gelap). Dipakai di tombol jenis dan chip kategori `AddTransactionScreen.kt` dan `ReviewTransactionScreen.kt`, tombol filter aktif dan chip di `TransactionFilterControls.kt` (badge jumlah filter jadi kuning di mode gelap), serta sakelar mode di menu (`WalleyNavGraph.kt`). Diuji di emulator mode gelap (Tambah, Tinjau, lembar Filter, tombol filter aktif, menu) dan mode terang (Tambah, Tinjau tetap seperti semula); transaksi tes dihapus lewat dialog konfirmasi. |
| 18 Des 2026 | Sinkron batas anggaran ke cloud untuk akun Google: dokumen `users/{uid}/settings/budget` (monthlyLimit, categoryLimits, updatedAt; rules `users/{uid}/{document=**}` sudah mengizinkan). Simpan batas -> HP lalu `pushBudgetLimitsAsync` (latar belakang, antrean offline Firestore). Saat `startSyncForUser` (login/lanjut sesi) langkah 0 `syncBudgetLimits` berjalan sebelum sinkron transaksi: cloud ada -> dipakai (`AppPreferences.replaceBudgetLimits`, riwayat peringatan tidak dihapus); cloud belum ada dan HP punya batas milik uid sama -> dikirim; selain itu kosong; jawaban "tidak ada" dari cache offline diabaikan supaya tidak menimpa cloud. Keputusan ada di fungsi murni `decideBudgetSync` (`model/BudgetCloudSync.kt`) + `BudgetCloudSyncTest` (6 tes lulus). Mode lokal tetap hanya di HP; batas mode lokal tidak dibawa ke akun Google; logout tidak menghapus cloud; koleksi lama `category_budgets` tidak dipakai. Diuji: build debug; unit test 104, gagal hanya 4 lama `BudgetLimitsTest`; emulator mode lokal (restart, keluar-masuk lokal, pengguna baru kosong lalu simpan Rp 2.000.000 dan restart) lolos tanpa log `CloudSyncRepo`. Belum diuji: login Google sungguhan (perlu akun tes). |
| 18 Des 2026 | Izin notifikasi (POST_NOTIFICATIONS, Android 13+) sekarang diminta di onboarding langkah 2: saat menekan "Buka Pengaturan Notifikasi" atau "Nanti saja", dialog izin muncul dulu, lalu aksi tombol tetap berjalan (diizinkan atau ditolak). Jika izin sudah ada, dialog tidak muncul. Ditambah poin "Peringatan saat anggaran hampir habis" dengan ikon baru `ic_bell.xml` (gaya Lucide). Permintaan izin setelah simpan batas di Anggaran/Ringkasan tetap ada sebagai cadangan. Diuji di emulator API 37: Nanti saja + Allow (izin aktif, masuk layar utama), Nanti saja + Don't allow (tetap masuk layar utama), Buka Pengaturan + Allow (izin aktif, Pengaturan akses notifikasi terbuka), izin sudah ada (dialog tidak muncul). Unit test: hanya 4 kegagalan lama BudgetLimitsTest. |
| 18 Des 2026 | Perbaikan `BudgetLimitsTest` yang masih memakai kategori "Makan & Minum" (sudah digabung ke "Belanja"): isian bawaan sekarang Transport 500 rb, Belanja 800 rb, Hiburan 300 rb (total 1,6 jt), urutan kategori 3 item, contoh nilai tersimpan memakai Belanja. Ditambah tes `legacyMakanMinumLimit_isNotShownAsCategory` (batas lama "Makan & Minum" tidak ikut tampil). Hanya file tes yang diubah, kode aplikasi tidak. Unit test: 105 tes, semua lulus (sebelumnya 4 gagal). |
| 18 Des 2026 | Halaman Anggaran: tombol kapsul "Ubah batas" (ikon `ic_settings`) di kanan atas, muncul hanya jika sudah ada batas (`BudgetLimits.hasAnyLimit`), membuka `BudgetLimitDialog` yang sama. Sebelumnya setelah batas diisi, kartu kosong hilang dan tidak ada jalan untuk mengubah batas dari halaman ini. Diuji di emulator: keadaan kosong tanpa tombol; simpan batas lalu tombol muncul; ubah bulanan 3.000.000 ke 3.500.000 tersimpan dan tampil; tema gelap terbaca jelas. |
| 18 Des 2026 | Ikon sesuai AGENTS.md: ikon Material terakhir dihapus. Bottom bar memakai `ic_receipt` (Transaksi), `ic_pie_chart` (Ringkasan), `ic_wallet` (Anggaran) lewat `Screen.iconRes` di `WalleyScreen.kt` (sebelumnya `Screen.icon` berisi ikon Material yang tidak terpakai, dan bottom bar menggambar vektor isi `WalleyIcons.Transactions/Summary/Budget` yang kini dihapus; ikon Anggaran dulu hanya lingkaran). Ikon email di halaman Sumber memakai `ic_mail`. Keempat drawable baru bergaya Lucide (24dp, stroke 2, round). Tidak ada lagi import `material.icons` di kode; dependensi `material-icons-extended` di Gradle dibiarkan (perubahan Gradle perlu persetujuan). Diuji: build debug, unit test, emulator tema terang dan gelap (bottom bar dan halaman Sumber). |
| 18 Des 2026 | Keputusan: email `support@walley.app` di dialog Bantuan & Layanan (`WalleyNavGraph.kt`) sengaja dibiarkan sebagai contoh karena aplikasi tidak dirilis ke Play Store. Email ini belum aktif; jika ditanya, jelaskan bahwa itu alamat contoh. Tidak ada perubahan kode. |
| 18 Des 2026 | Kategori kustom (versi sederhana): tombol "Kategori baru" di pilihan kategori Tambah dan Tinjau transaksi (komponen bersama `ui/components/CategoryPicker.kt`); isi nama (maks 20 karakter, tidak boleh sama dengan kategori lain, maks 12 kategori) dan pilih 1 dari 8 ikon SVG (`ic_home`, `ic_smartphone`, `ic_book`, `ic_heart`, `ic_zap`, `ic_gift`, `ic_wallet`, `ic_grid`; 5 drawable baru gaya Lucide). Kategori kustom bisa dihapus lewat tombol x di chip-nya, dengan dialog konfirmasi; transaksi dan pemetaan merchant yang memakainya dipindah ke "Lainnya" (`TransactionRepository.reassignCategory`). Kategori kustom tampil di daftar Transaksi (ikon pilihannya), filter, dan Ringkasan (baris sendiri, warna tetap dari nama; `CategoryBreakdown.build(..., customCategories)`). Tidak punya batas anggaran. Penyimpanan: JSON di SharedPreferences (`custom_categories`, pemilik `custom_categories_owner`, aturan pemilik sama dengan batas anggaran) lewat `CategoryRepository`; akun Google ikut tersimpan di `users/{uid}/settings/categories` (logika `decideCategorySync`, sama seperti batas anggaran). Aturan murni di `model/CustomCategory.kt` + `CustomCategoryTest` (14 tes). Diuji: build debug, unit test 119 lulus semua, emulator mode lokal: validasi nama kosong dan duplikat, buat "Kos" ikon rumah, simpan transaksi Rp 900.000, tampil di Transaksi/Ringkasan/filter, hapus dengan Batal lalu Hapus (transaksi pindah ke Lainnya), dialog di tema gelap. Belum diuji: sinkron cloud dengan akun Google tes. |
| 18 Des 2026 | Desain ulang dialog "Kategori baru" (`CategoryPicker.kt`) agar senada dengan dialog Atur Batas Anggaran: kartu 24dp dengan header berikon, kotak Pratinjau yang berubah langsung mengikuti nama dan ikon, kolom nama dengan petunjuk dan penghitung huruf (x/20), 8 pilihan ikon berlabel (Rumah, Pulsa, Kuliah, Kesehatan, Listrik, Hadiah, Tagihan, Umum) dengan tanda terpilih cyan, tombol besar Batal dan "Buat kategori" (nonaktif selama nama kosong). Isian dialog memakai `rememberSaveable`, jadi tidak hilang saat tema atau orientasi layar berubah (sebelumnya dialog tertutup). Diuji di emulator: tampilan terang dan gelap, pratinjau berubah, error nama dobel di tema gelap, dialog tetap terbuka saat ganti tema. Unit test tetap lulus semua. |
| 18 Des 2026 | Riwayat Anggaran per bulan dan grafik tren. Halaman baru `ui/screens/budget/BudgetHistoryScreen.kt` (rute `budget/history`, dibuka dari kartu "Riwayat anggaran" di halaman Anggaran): kartu navy berisi rincian bulan terpilih dan grafik batang 6 bulan terakhir (Compose Canvas, tanpa library baru) dengan garis putus-putus batas anggaran per bulan; warna batang cyan aman, kuning hampir habis (80% ke atas), merah melebihi; bulan tanpa pengeluaran tampil sebagai batang tipis "Belum ada data". Batang dan baris daftar bisa diketuk untuk memilih bulan. Kartu statistik: rata-rata per bulan dan bulan paling hemat (hanya bulan yang sudah selesai), jumlah bulan melebihi batas. Daftar per bulan (terbaru di atas): terpakai dari batas, persen, status, dan naik/turun dibanding bulan sebelumnya (bulan berjalan memakai kata "Sejauh ini"). Batas bulanan kini dicatat per bulan: `BudgetLimits.monthlyHistory` ("yyyy-MM" ke batas yang berlaku sejak bulan itu), disimpan di SharedPreferences `budget_monthly_history` dan ikut dokumen cloud `users/{uid}/settings/budget` (field `monthlyHistory`; dokumen lama tanpa field ini tetap terbaca). Perubahan pertama mencatat batas lama di bulan sebelumnya supaya bulan-bulan lalu tetap memakai batas lama; data lama tanpa riwayat memakai batas sekarang. Aturan murni di `model/BudgetHistory.kt` dan `util/BudgetHistory.kt`, tes `BudgetHistoryTest` (12 tes). 4 ikon baru: `ic_chart_column`, `ic_chevron_right`, `ic_trending_up`, `ic_trending_down`. Diuji: build debug, unit test 131 lulus semua; emulator mode lokal: 4 transaksi uji ditambah lewat layar Tambah (Juli 2,1 jt, Agustus 2,8 jt, Oktober 3,1 jt, November 3,9 jt, kategori Belanja), status tiap bulan benar, ubah batas 3,5 jt ke 3 jt tercatat `{2026-11: 3,5 jt, 2026-12: 3 jt}` dan garis batas Desember turun, pilih bulan lewat batang, tampilan gelap, pilihan bulan tetap saat ganti tema, tombol kembali. Batas dikembalikan ke 3,5 jt. Belum diuji: sinkron riwayat batas dengan akun Google tes. |
| 19 Des 2026 | Masukan teman (saqi) soal anggaran untuk pengguna yang belum mengatur batas. (1) Dialog Atur Batas Anggaran sudah terisi angka bawaan (3 jt, 500 rb, 800 rb, 300 rb) padahal di luar tertulis "Batas anggaran belum diatur", jadi membingungkan. Sekarang ada keterangan berikon `ic_info` (baru) di atas isian: "Angka di bawah masih saran. Ubah sesuai kebutuhanmu, lalu tekan Simpan supaya batas mulai berlaku." Keterangan hanya muncul saat belum pernah ada batas tersimpan (parameter baru `isFirstSetup = !budgetLimits.hasAnyLimit` di `BudgetLimitDialog`, dipakai dari Anggaran dan Ringkasan). (2) Halaman Anggaran menampilkan dua tombol "Atur batas anggaran" dengan fungsi sama. Sekarang tombol hanya di kartu "Belum ada batas anggaran"; kartu "Belum ada batas per kategori" berisi keterangan tanpa tombol selama batas bulanan belum ada (`BudgetEmptyCard` menerima `onSetup` null). Diuji: build debug, unit test 131 lulus; emulator: halaman Anggaran kosong hanya punya 1 tombol, keterangan saran tampil di tema terang dan gelap, hilang setelah batas disimpan (dialog Ubah batas). Prefs emulator dikembalikan seperti semula. Belum di-commit (sesuai permintaan). |
| 19 Des 2026 | Masukan teman soal kartu "Sisa anggaran": angka "14 hari" tidak jelas asalnya, dan setelah belanja besar hari ini kartu masih menampilkan "Jatah aman hari ini Rp 357.100" (5 jt / 14 hari, dihitung dari sisa di awal hari) sehingga menyesatkan. Rumus lama tetap (bukan bug). Tambahan: `ForecastResult.tomorrowAllowance` di `BudgetForecast` = sisa anggaran sekarang dibagi sisa hari setelah hari ini (dibulatkan ke bawah per Rp 100), hanya jika jatah hari ini sudah terlewati, bulan belum habis, dan anggaran belum habis. `BudgetHeroCard` (`BudgetScreen.kt`): jika jatah hari ini terlewati, judul jadi "Jatah aman mulai besok" dengan angka jatah baru dan keterangan "per hari, untuk N hari tersisa bulan ini"; baris bawah "Terpakai hari ini Rp X • melebihi jatah Rp Y". Jika belum terlewati: "Jatah aman hari ini", "per hari, untuk N hari tersisa bulan ini" (hari terakhir: "hari terakhir bulan ini"). 3 tes baru di `BudgetForecastTest` (contoh teman: 5 jt, belanja 2,5 jt tanggal 18 -> jatah hari ini 357.100, terlewati 2.142.900, mulai besok 192.300; tidak terlewati; hari terakhir). Diuji: build debug, unit test 134 lulus, androidTest tetap terkompilasi; emulator: batas 3 jt, tambah pengeluaran tes Rp 1.000.000 hari ini (19 Des) -> "Jatah aman mulai besok Rp 166.600, untuk 12 hari tersisa", "melebihi jatah Rp 230.700", tema terang dan gelap; transaksi tes sudah dihapus lagi. Belum di-commit. |
| 19 Des 2026 | Kalimat baris bawah kartu Sisa anggaran saat jatah hari ini terlewati diganti dari "Terpakai hari ini Rp X • melebihi jatah Rp Y" (Rp Y bisa terbaca sebagai besar kelebihan) menjadi "Terpakai hari ini Rp X dari jatah Rp Y", pola sama dengan baris "terpakai dari" di atasnya. Warna tetap (abu-abu dengan angka putih tebal, tanpa merah) supaya kartu selaras. Berlaku juga di hari terakhir bulan. Diuji: build debug, unit test lulus; emulator batas 5 jt, belanja 2,5 jt hari ini: "Terpakai hari ini Rp 2.500.000 dari jatah Rp 384.600", tema terang dan gelap. Belum di-commit. |
| 19 Des 2026 | Halaman Anggaran dirampingkan. (1) Kartu "Perkiraan akhir bulan" tidak ditampilkan selama `ForecastOutlook.INSUFFICIENT_DATA` (kurang dari 5 hari pencatatan atau 3 transaksi di bulan berjalan), karena isinya hanya "Belum cukup data"; kartu muncul otomatis setelah perkiraan bisa dihitung (logika `BudgetForecast` tidak berubah). Tetap disembunyikan juga saat anggaran sudah terlampaui. (2) Keterangan jatah harian dipendekkan dari "per hari, untuk N hari tersisa bulan ini" menjadi "per hari • N hari lagi" (hari terakhir tetap "hari terakhir bulan ini"). Diuji: build debug, unit test 134 lulus, androidTest terkompilasi; emulator (batas 5 jt, belanja 2,5 jt hari ini): kartu Perkiraan tidak muncul, keterangan "per hari • 12 hari lagi", tema terang dan gelap. Kemunculan kartu setelah 5 hari tidak diuji langsung di emulator (butuh data beberapa hari); kondisinya memakai outlook yang sudah dites di `BudgetForecastTest`. Belum di-commit. |
| 19 Des 2026 | Keluar dari mode lokal sekarang ikut menghapus batas anggaran (bulanan, per kategori, riwayat bulanan, penanda peringatan) dan kategori kustom, bukan hanya transaksi. Sebelumnya masuk lokal lagi masih membawa batas lama karena pemiliknya tetap "local". `BudgetRepository.clearIfLocalOwner()` dan `CategoryRepository.clearIfLocalOwner()` dipanggil di `AuthRepository.signOut()` setelah `clearLocalUserData()`; hanya berlaku jika pemilik data "local", data akun Google tidak disentuh (tersimpan di cloud). Diuji: build debug, unit test 134 lulus, androidTest terkompilasi; emulator mode lokal dengan batas 5 jt dan kategori kustom "Kos": Keluar, prefs batas dan kategori kosong, masuk lagi lewat lokal: halaman Anggaran "Belum ada batas anggaran", kategori Kos tidak ada. Jalur akun Google tidak diuji (tanpa login). Belum di-commit. |
| 19 Des 2026 | Mode gelap diganti ke palet monokrom "premium" (branch FARID-fitur-baru-20des). Latar #0A0A0B, kartu #17171A, garis #2A2A2F, teks sekunder #A1A1AA, teks redup #71717A (sebelumnya nuansa navy biru). Kartu utama (hero) di Transaksi, Ringkasan, Anggaran, Riwayat Anggaran, dan dialog Atur batas memakai `WalleyHeroBrush`: gradasi diagonal #3A3A40 ke #1C1C20 ke #0E0E10 dengan garis tepi putih 10% (`WalleyHeroBorder`); jalur progress di dalamnya `WalleyHeroTrack`. `WalleyDarkNavy` kini ikut tema (abu arang #2A2A2F di mode gelap) untuk tombol utama; navy asli disimpan sebagai `WalleyNavyFixed`. Pilihan aktif (chip, tombol jenis) dan indikator tab bawah di mode gelap jadi putih dengan teks/ikon gelap. Angka penting tetap cyan. Mode terang tidak berubah. Diuji: build debug, unit test 136 lulus, androidTest terkompilasi; emulator mode gelap: Transaksi, Ringkasan, Anggaran, dialog Atur batas, Tambah transaksi, menu samping; mode terang dicek tetap navy. Belum di-commit. |
| 19 Des 2026 | Penyempurnaan mode gelap monokrom. (1) Tombol tambah (FAB) di Transaksi memakai `FabFill`: putih #F4F4F5 dengan ikon gelap di mode gelap (lime tetap di mode terang), supaya hanya ada satu warna aksen (cyan). (2) Kotak ikon `IconTileCyan` di mode gelap jadi abu netral #26262B dan ikonnya memakai `IconTileTint` (putih lembut #E4E4E7; cyan di mode terang): daftar transaksi, onboarding, pratinjau kategori baru, kartu Anggaran (kategori, Belum ada batas, Riwayat anggaran), dan Riwayat Anggaran. Penanda pilihan (pemilih ikon, bulan terpilih) dan ikon status perkiraan tetap cyan. Diuji: build debug, unit test 136 lulus, androidTest terkompilasi; emulator mode gelap halaman Transaksi dan Anggaran dibandingkan sebelum/sesudah. Mode terang tidak berubah (nilai terang sama seperti sebelumnya). Belum di-commit. |
| 19 Des 2026 | Penyempurnaan mode gelap monokrom tahap 3. (1) Warna kategori di Ringkasan (diagram donat, daftar kategori, transaksi terbesar) diredam di mode gelap: `categoryColor(name, dark)` mencampur warna dasar 30% ke abu #8A8A92. (2) `ExpenseRed` kini ikut tema: merah salmon #F87171 di mode gelap untuk teks, ikon, dan bar lewat batas; merah asli disimpan sebagai `ExpenseRedFixed` dan dipakai untuk tombol merah berteks putih (hapus kategori, hapus transaksi) supaya kontras tetap. `levelColor` di BudgetScreen jadi composable. (3) Tombol kapsul "Ubah batas" dan "Atur batas anggaran" memakai `SoftButtonBg`/`SoftButtonBorder`/`SoftButtonIcon`: abu netral di mode gelap, cyan lembut di mode terang. Garis atas tab bawah tidak ditambah karena wadahnya sudah punya garis tepi. Diuji: build debug, unit test 136 lulus, androidTest terkompilasi; emulator mode gelap: Ringkasan sebelum/sesudah, Anggaran dengan Hiburan lewat batas (data tes "Tiket Konser" Rp 300.000). Mode terang tidak berubah. Belum di-commit. |
| 19 Des 2026 | Fitur Ekspor Data ke CSV dan PDF. Menu samping punya item baru "Ekspor Data" (ikon `ic_download.xml`) yang membuka layar `ui/screens/export/ExportScreen.kt`: pilih periode (per bulan dengan pemilih bulan, atau semua data), kartu ringkasan (jumlah transaksi, pengeluaran, pemasukan), lalu kartu "Ekspor ke CSV" dan "Ekspor ke PDF" (ikon `ic_file_spreadsheet.xml`, `ic_file_text.xml`). File disimpan lewat jendela "Simpan ke..." Android (Storage Access Framework, `CreateDocument`), jadi tidak butuh izin penyimpanan dan tidak menambah library. Logika murni di `util/TransactionExport.kt` (filter periode, CSV RFC 4180 dengan kolom Tanggal, Jam, Jenis, Kategori, Merchant/Deskripsi, Nominal, Sumber, Catatan; ringkasan per kategori; nama file `walley-transaksi-YYYY-MM`). `data/export/ExportFileWriter.kt` menulis CSV ber-BOM UTF-8 (aman dibuka Excel) dan laporan PDF A4 dengan `PdfDocument` bawaan: header navy, kartu ringkasan, bar anggaran bulanan (batas yang berlaku di bulan itu), pengeluaran per kategori, dan tabel transaksi yang otomatis lanjut ke halaman berikutnya. Diuji: build debug, unit test 145 lulus (9 tes baru `TransactionExportTest`), androidTest terkompilasi; emulator: ekspor CSV dan PDF Desember 2026 tersimpan di Download, isi CSV 13 baris sesuai data, PDF dirender dan dicek tampilannya. Belum di-commit. |
| 19 Des 2026 | Merapikan tab bawah (Transaksi, Ringkasan, Anggaran) di `WalleyNavGraph.kt`. Bingkai penuh di sekeliling bar diganti garis tipis hanya di bagian atas (`drawBehind`), jadi sisi kiri-kanan tidak berbingkai lagi di layar bersudut bulat. Mode gelap: penanda tab aktif tidak lagi kapsul putih terang, tetapi kapsul putih transparan 12% dengan ikon putih, sehingga lebih selaras dengan tema monokrom. Ikon diseragamkan 22dp dan label aktif memakai SemiBold (sebelumnya Bold). Mode terang tetap kapsul navy dengan ikon cyan. Diuji: build debug, unit test 145 lulus; emulator mode gelap dibandingkan sebelum/sesudah. Belum di-commit. |
| 19 Des 2026 | Tab bawah bisa digeser. `NavigationBar` Material diganti komponen baru `ui/components/SlidingTabBar.kt`: kapsul penanda tab aktif bisa ditahan lalu digeser ke kiri/kanan di bar bawah, mengikuti jari dan membesar sedikit (1,18x) selama digeser, ada getar halus tiap melewati tab, lalu meluncur dengan efek pegas ke tab terdekat saat dilepas dan halaman ikut pindah. Mengetuk tab tetap bisa dan kapsul meluncur ke tab yang diketuk. Ikon dan label yang sedang dilewati kapsul ikut menyala. Warna sama seperti sebelumnya (gelap: kapsul putih 12% ikon putih; terang: kapsul navy ikon cyan), garis tipis atas tetap, padding navigasi sistem lewat `navigationBarsPadding()`. Geser halaman di tengah layar sengaja tidak dibuat supaya tidak bentrok dengan geser menu samping. Tanpa library baru. Diuji: build debug, unit test 145 lulus, androidTest terkompilasi; emulator: tahan-geser dari Transaksi ke Ringkasan (kapsul membesar dan mengikuti jari, lalu pindah ke Ringkasan saat dilepas) dan ketuk Anggaran. Belum di-commit. |
| 19 Des 2026 | Tab bawah geser dibuat lebih mulus (`SlidingTabBar.kt` ditulis ulang). (1) Posisi kapsul hanya dibaca di lambda `offset`/`graphicsLayer`, jadi ikon dan label tidak di-recompose setiap jari bergerak; tab yang ditunjuk memakai `derivedStateOf` sehingga recompose hanya saat tab berganti. (2) Geser memakai `Modifier.draggable` dan bergerak relatif dari posisi kapsul sekarang, tidak loncat ke titik sentuh. (3) Satu `Animatable` untuk geser dan luncur, memakai kecepatan lepas jari (kapsul bisa "dilempar" ke tab berikutnya); efek pindah tab dari luar dilewati bila kapsul sudah menuju tab itu, jadi tidak ada dua animasi yang saling memotong. (4) Halaman baru dibuka 140 ms setelah kapsul mulai meluncur. (5) Warna ikon dan label berubah memudar (180 ms). Transisi halaman tab disederhanakan jadi fade saja (tanpa scale) supaya lebih ringan. Diuji: build debug, unit test 145 lulus, androidTest terkompilasi; emulator: tahan-geser Transaksi ke Ringkasan, ketuk Anggaran, lempar cepat Anggaran ke Transaksi, semuanya berpindah benar. Kehalusan frame tidak bisa diukur akurat di emulator (render emulator lambat); perlu dicoba di HP asli. Belum di-commit. |
| 19 Des 2026 | Menu samping diganti tab keempat "Lainnya". Bar bawah sekarang Transaksi, Ringkasan, Anggaran, Lainnya (`Screen.More`, ikon baru `ic_layout_grid.xml` gaya Lucide); kapsul geser `SlidingTabBar` ikut berjalan di 4 tab. Halaman baru `ui/screens/more/MoreScreen.kt`: kartu profil (inisial, nama, email atau "Mode Lokal (Offline)", lencana Lokal/Google) dengan latar hero, bagian Tampilan (sakelar Mode Gelap/Terang, seluruh baris bisa diketuk), bagian Umum (Pengaturan, Ekspor Data, Bantuan & Layanan dengan ikon tile dan panah), kartu Keluar merah, dan versi aplikasi di bawah. `ModalNavigationDrawer` beserta isinya dihapus dari `WalleyNavGraph.kt`; dialog Bantuan dan logika keluar tetap sama, kini dipanggil dari halaman Lainnya. Tombol garis tiga di kartu atas Transaksi dan Ringkasan dihapus (parameter `onOpenDrawer` dibuang), pemilih bulan tetap di kartu atas. Diuji: build debug, unit test 145 lulus, androidTest terkompilasi; emulator: tab Lainnya mode gelap dan terang, sakelar mode, dialog Bantuan, buka Ekspor Data lalu kembali ke Lainnya, header Transaksi tanpa tombol garis tiga. Tombol Keluar tidak dicoba supaya data tes tidak terhapus. Belum di-commit. |
| 19 Des 2026 | Pilihan bersegmen dengan kapsul geser. Komponen baru `ui/components/SlidingSegmentedControl.kt` (cara kerja sama seperti tab bawah): kapsul terpilih meluncur dengan efek pegas saat diketuk, bisa ditahan lalu digeser ke kiri/kanan dan menempel ke pilihan terdekat saat dilepas (kecepatan lemparan ikut dihitung), getar halus saat melewati pilihan, dan `onSelect` hanya dipanggil sekali saat dilepas. Warna tulisan memakai efek mask: kapsul berisi salinan tulisan gelap yang digeser berlawanan arah, jadi batas warna selalu tepat di tepi kapsul selama digeser (salinan disembunyikan dari pembaca layar). Posisi kapsul hanya dibaca di lambda `offset`, tidak memicu recompose. Dipasang di Tambah Transaksi (Pengeluaran/Pemasukan), Tinjau Transaksi (Keluar/Masuk), dan Ekspor Data (Per bulan/Semua data, `PeriodTab` lama dihapus); logika ganti kategori saat ganti jenis tetap sama. Diuji: build debug, unit test 145 lulus, androidTest terkompilasi; emulator: Tambah Transaksi digeser setengah jalan (tulisan terbelah rapi di tepi kapsul), dilepas ke Pemasukan, diketuk balik ke Pengeluaran; Ekspor Data diketuk ke Semua data. Tinjau Transaksi belum dicoba di emulator (komponen sama). Belum di-commit. |
