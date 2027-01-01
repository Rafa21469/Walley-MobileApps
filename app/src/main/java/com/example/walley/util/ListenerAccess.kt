package com.example.walley.util

/** Membaca daftar izin akses notifikasi dari sistem Android. Fungsi murni. */
object ListenerAccess {

    /**
     * True jika [packageName] ada di [enabledListeners], yaitu daftar "paket/kelas" yang dipisah titik dua.
     * Nama paket harus sama persis: izin milik "com.example.walleyapp" (versi lama) bukan izin
     * milik "com.example.walley".
     */
    fun isGranted(enabledListeners: String?, packageName: String): Boolean =
        enabledListeners.orEmpty().split(':').any { it.trim().substringBefore('/') == packageName }
}
