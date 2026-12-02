# Panduan Konfigurasi Firebase (Login Google & Sinkronisasi Cloud)

Agar fitur **Masuk dengan Google** dan **Sinkronisasi Riwayat Transaksi** antar perangkat aktif, ikuti langkah berikut di [Firebase Console](https://console.firebase.google.com/):

1. **Buat Project & Tambahkan Aplikasi Android**
   - Package name: `com.example.walleyapp`
   - Tambahkan **SHA-1** debug/release keystore milikmu (bisa dilihat lewat `./gradlew signingReport`).

2. **Aktifkan Authentication (Google Sign-In)**
   - Buka menu **Authentication -> Sign-in method -> Google** lalu aktifkan.

3. **Aktifkan Cloud Firestore**
   - Buka menu **Firestore Database -> Create database**.
   - Pasang Security Rules berikut agar setiap user hanya bisa mengakses riwayat miliknya sendiri:

```javascript
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    match /users/{userId}/{document=**} {
      allow read, write: if request.auth != null && request.auth.uid == userId;
    }
  }
}
```

4. **Pasang File `google-services.json`**
   - Unduh `google-services.json` terbaru dari **Project Settings -> Your apps** (setelah SHA-1 & Google Sign-In aktif).
   - Letakkan file tersebut di: `app/google-services.json`.
   - Gradle akan otomatis mendeteksi file tersebut dan mengaktifkan plugin `com.google.gms.google-services`.
