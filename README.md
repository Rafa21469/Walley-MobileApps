# Walley

Walley adalah aplikasi pencatat keuangan pribadi berbasis Android yang dibangun menggunakan Kotlin dan Jetpack Compose. Aplikasi ini dirancang untuk ekosistem e-wallet, mobile banking, dan bank digital di Indonesia, menggabungkan pencatatan otomatis dari notifikasi transaksi dengan pencatatan manual, pengelolaan anggaran, ringkasan analitik, serta ekspor data.

## Ringkasan

Mencatat pengeluaran harian secara manual sering membuat transaksi kecil terlewat. Walley membaca notifikasi transaksi yang masuk dari aplikasi keuangan yang didukung secara langsung di perangkat (*on-device*), mengekstrak nominal, merchant, dan jenis transaksi, lalu mengelompokkannya secara otomatis sambil mempelajari koreksi kategori dari pengguna. Aplikasi ini dapat digunakan sepenuhnya secara offline melalui Mode Lokal, atau dihubungkan dengan akun Google untuk sinkronisasi lintas perangkat menggunakan Firebase.

## Fitur Utama

- **Pencatatan Transaksi Otomatis**
  - Membaca dan mengurai notifikasi masuk melalui `NotificationListenerService` untuk e-wallet, mobile banking, bank digital, dan email notifikasi transfer bank di Gmail.
  - Mencegah pencatatan ganda (`NotificationDedupStore`) serta mendeteksi transaksi top up atau pindah kantong sendiri (`TopUpTransferDetector`).
  - Mempelajari pemetaan merchant ke kategori secara otomatis dari koreksi pengguna (`MerchantMappingEntity`) dan menempatkan transaksi yang kurang pasti ke antrean tinjau.
- **Daftar Transaksi dan Filter Kalender**
  - Daftar transaksi dikelompokkan per hari dengan *sticky header* dan total bersih harian.
  - Pencarian teks dan filter multi-kriteria berdasarkan jenis transaksi, kategori, serta sumber (otomatis atau manual).
  - Lembar kalender bulanan interaktif dengan penanda titik pemasukan dan pengeluaran di tiap tanggal, perpindahan cepat bulan/tahun, serta filter daftar per satu tanggal.
  - Kartu header bulan mendukung gesture geser kanan/kiri untuk berpindah bulan dengan cepat.
- **Anggaran dan Proyeksi**
  - Pengaturan batas anggaran bulanan menyeluruh dan batas per kategori, termasuk dukungan kategori kustom.
  - Proyeksi pengeluaran akhir bulan (`BudgetForecast`) dan notifikasi peringatan ambang batas anggaran (`BudgetAlertManager`).
  - Riwayat anggaran 6 bulan terakhir lengkap dengan grafik batang interaktif dan status bulanan (`BudgetHistoryScreen`).
- **Ringkasan dan Analitik**
  - Rekap pengeluaran, pemasukan, dan selisih bersih bulanan beserta ringkasan insight singkat.
  - Grafik donat interaktif untuk pengeluaran, pemasukan, dan perbandingan keduanya.
  - Rincian transaksi per kanal bank/e-wallet, perbandingan dengan bulan sebelumnya, serta daftar pengeluaran terbesar.
- **Ekspor Data**
  - Ekspor riwayat transaksi per bulan atau seluruh data ke format CSV dan PDF melalui Android Storage Access Framework (`ExportFileWriter`).
- **Penyimpanan, Sinkronisasi, dan Tema**
  - Penyimpanan lokal berbasis SQLite (`WalleySQLiteHelper`) dengan opsi masuk menggunakan Google (Android Credential Manager) dan sinkronisasi Cloud Firestore.
  - Dukungan tema Terang dan Gelap yang mengikuti setelan sistem maupun pengaturan manual.

## Sumber Notifikasi yang Didukung

Walley menyediakan parser dan konfigurasi bawaan untuk 20 kanal notifikasi keuangan:

| Kategori | Sumber yang Didukung |
| --- | --- |
| E-Wallet | GoPay, DANA, ShopeePay, OVO, LinkAja |
| Mobile Banking & Bank Digital | BCA / myBCA, Livin' by Mandiri, BNI / wondr, BRImo, SeaBank, Bank Jago, BSI / BYOND, OCTO Mobile, PermataME, Jenius, neobank, Allo Bank, Superbank, Krom Bank |
| Email | Gmail (notifikasi transfer bank) |

## Teknologi yang Digunakan

| Lapisan | Teknologi |
| --- | --- |
| Bahasa Pemrograman | Kotlin 2.2.10 (JVM Target 11) |
| Antarmuka (UI) | Jetpack Compose (BOM 2026.02.01), Material 3 |
| Navigasi | Jetpack Navigation Compose 2.8.8 |
| Manajemen State | MVVM, ViewModel, Kotlin Coroutines & StateFlow |
| Database Lokal | Android SQLite (`SQLiteOpenHelper`), `SharedPreferences` |
| Database Cloud | Firebase Cloud Firestore (Firebase BOM 33.10.0) |
| Autentikasi | Firebase Auth, Google Sign-In via Android Credential Manager 1.5.0 |
| Build System | Gradle (AGP 9.4.1), Version Catalog (`gradle/libs.versions.toml`) |
| Target SDK Android | `minSdk 24` (Android 7.0), `compileSdk 35`, `targetSdk 35` |

## Arsitektur Database

Walley menggunakan arsitektur penyimpanan dua lapis (*local-first* dengan sinkronisasi cloud):

- **Database Lokal (Android SQLite - `WalleySQLiteHelper`):** Menyimpan data utama secara offline di perangkat melalui tabel `transactions`, `merchant_mappings`, `app_sources`, `category_budgets`, dan `deleted_transactions` (penanda hapus untuk sinkronisasi), serta `SharedPreferences` (`AppPreferences`) untuk preferensi aplikasi dan konfigurasi anggaran.
- **Database Cloud (Firebase Cloud Firestore - `CloudSyncRepository`):** Aktif saat pengguna masuk dengan akun Google untuk sinkronisasi data lintas perangkat di bawah path `users/{uid}`:
  - `users/{uid}/transactions` - riwayat transaksi pengguna
  - `users/{uid}/merchant_mappings` - pemetaan kategori otomatis per merchant
  - `users/{uid}/category_budgets` - batas anggaran per kategori
  - `users/{uid}/settings/budget` - batas anggaran bulanan dan riwayat batas anggaran
  - `users/{uid}/settings/categories` - daftar kategori kustom

## Struktur Proyek

```text
app/src/main/java/com/example/walley/
├── data/
│   ├── auth/            # Repository Google Sign-In & Firebase Auth
│   ├── export/          # Penulis file ekspor CSV dan PDF
│   ├── local/           # SQLite helper, entity, preferensi, dan penyimpanan dedup
│   ├── repository/      # Repository transaksi, anggaran, kategori, dan sumber aplikasi
│   └── sync/            # Sinkronisasi Cloud Firestore
├── model/               # Model domain dan aturan bisnis (transaksi, anggaran, kategori)
├── notification/        # Evaluasi batas anggaran dan pengiriman notifikasi lokal
├── parser/              # Mesin parser notifikasi serta parser bank/e-wallet
├── service/             # WalleyNotificationListenerService
├── ui/
│   ├── auth/            # AuthViewModel dan state autentikasi
│   ├── components/      # Komponen Compose reusable (kalender, tab bar, filter, ikon)
│   ├── navigation/      # Navigation graph dan definisi rute layar
│   ├── screens/         # Halaman fitur (transaksi, ringkasan, anggaran, ekspor, lainnya, dll.)
│   └── theme/           # Sistem warna mode terang/gelap dan tipografi Material 3
└── util/                # Utilitas perhitungan murni (forecast, riwayat, breakdown, ekspor, merge sinkron)
```

## Memulai Pengembangan

### Prasyarat

- Android Studio (dengan JBR bawaan atau JDK 11+)
- Android SDK Platform 35
- Perangkat fisik atau emulator Android 7.0 (API 24) ke atas

### Clone dan Build

```bash
git clone https://github.com/Rafa21469/Walley-MobileApps.git
cd Walley-MobileApps
./gradlew :app:assembleDebug
```

Build debug dapat langsung dijalankan dalam **Mode Lokal** tanpa konfigurasi Firebase. Gradle akan otomatis melewati plugin Google Services jika file `app/google-services.json` belum tersedia.

### Opsional: Mengaktifkan Login Google dan Sinkronisasi Cloud

Untuk mengaktifkan Firebase Authentication dan sinkronisasi Cloud Firestore, ikuti panduan lengkap di [FIREBASE_SETUP.md](FIREBASE_SETUP.md):

1. Buat project di Firebase Console dan daftarkan aplikasi Android (sesuaikan `applicationId` di `app/build.gradle.kts` serta tambahkan SHA-1 debug/release keystore).
2. Aktifkan penyedia masuk **Google** pada menu Firebase Authentication.
3. Buat database **Cloud Firestore** dengan aturan keamanan per pengguna.
4. Letakkan file `google-services.json` di `app/google-services.json`, lalu build ulang aplikasi.

### Mengaktifkan Pencatatan Otomatis di Perangkat

Setelah aplikasi terpasang di perangkat Android fisik:

1. Berikan izin **Akses Notifikasi** untuk Walley saat diminta (atau melalui **Setelan > Akses Notifikasi**).
2. Ubah optimasi baterai untuk Walley menjadi **Tidak dibatasi (Unrestricted)** agar sistem tidak mematikan layanan pembaca notifikasi di latar belakang.
3. Berikan izin **Notifikasi** pada Android 13+ agar pengingat anggaran dan transaksi perlu ditinjau dapat tampil.

## Pengujian

Unit test berada di direktori `app/src/test/java/com/example/walley/` dan mencakup pengujian parser notifikasi, deduplikasi, deteksi pindah kantong, proyeksi dan riwayat anggaran, rincian kategori/sumber, filter, format ekspor, serta penggabungan sinkronisasi cloud.

Menjalankan seluruh unit test:

```bash
./gradlew :app:testDebugUnitTest
```

Memeriksa kompilasi Kotlin:

```bash
./gradlew :app:compileDebugKotlin
```

## Izin Aplikasi dan Privasi

| Izin | Tujuan Penggunaan |
| --- | --- |
| `BIND_NOTIFICATION_LISTENER_SERVICE` | Membaca notifikasi hanya dari aplikasi keuangan yang diaktifkan pengguna untuk mengekstrak data transaksi secara lokal di perangkat. |
| `POST_NOTIFICATIONS` | Menampilkan peringatan batas anggaran dan pengingat transaksi perlu ditinjau (Android 13+). |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Digunakan hanya untuk masuk dengan akun Google dan sinkronisasi opsional ke Cloud Firestore. |
| `FOREGROUND_SERVICE` | Mendukung keandalan layanan latar belakang sesuai kebutuhan sistem operasi. |

Backup otomatis Android untuk data lokal dinonaktifkan secara eksplisit (`android:allowBackup="false"` pada `AndroidManifest.xml`) demi menjaga keamanan data keuangan lokal.

## Pedoman Antarmuka dan Ikonografi

Seluruh kontribusi wajib mengikuti kebijakan antarmuka pada [AGENTS.md](AGENTS.md):

- Tidak menggunakan emoji Unicode, piktograf, emotikon teks, atau simbol karakter mentah di dalam kode sumber, teks UI, resource, maupun dokumentasi.
- Seluruh ikon antarmuka harus menggunakan Android Vector Drawable berbasis SVG (`app/src/main/res/drawable/ic_*.xml`) atau definisi Compose `ImageVector` di `WalleyIcons.kt` mengikuti konvensi stroke bergaya Lucide `24dp`.

## Dokumentasi Terkait

- [AGENTS.md](AGENTS.md) - Kebijakan UI dan ikonografi proyek
- [FIREBASE_SETUP.md](FIREBASE_SETUP.md) - Panduan konfigurasi Firebase Authentication dan Cloud Firestore
- [WALLEY_DEVELOPMENT_NOTES.md](WALLEY_DEVELOPMENT_NOTES.md) - Catatan pengembangan dan audit fitur
