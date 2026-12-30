package com.example.walley.util

/**
 * Keadaan pembaca notifikasi. Izin yang aktif belum tentu berarti layanannya tersambung: beberapa HP
 * (misalnya Xiaomi/POCO) mematikan layanan di latar belakang tanpa mencabut izinnya.
 */
enum class ListenerHealth {
    NO_ACCESS,
    CONNECTING,
    CONNECTED,
    DISCONNECTED;

    companion object {
        /** Jika belum tersambung selama ini sejak aplikasi dibuka, sambungan dipaksa ulang. */
        const val REPAIR_AFTER_MS = 4_000L

        /** Jika tetap belum tersambung selama ini, pengguna diberi peringatan. */
        const val WARN_AFTER_MS = 15_000L

        fun of(hasAccess: Boolean, isConnected: Boolean, waitedMs: Long): ListenerHealth = when {
            !hasAccess -> NO_ACCESS
            isConnected -> CONNECTED
            waitedMs < WARN_AFTER_MS -> CONNECTING
            else -> DISCONNECTED
        }
    }
}
