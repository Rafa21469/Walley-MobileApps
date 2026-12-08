package com.example.walley.util

import java.util.Calendar
import java.util.TimeZone

/**
 * Logika murni untuk tanggal & jam transaksi pilihan pengguna.
 *
 * DatePicker Material3 bekerja dengan "tengah malam UTC" dari tanggal yang dipilih,
 * sedangkan transaksi disimpan sebagai timestamp lokal. Fungsi di sini menjembatani
 * keduanya supaya tanggal tidak bergeser satu hari di zona waktu seperti WIB.
 */
object TransactionDateTime {

    private val UTC: TimeZone = TimeZone.getTimeZone("UTC")

    /** Tanggal lokal dari [timestamp], dalam bentuk tengah malam UTC (untuk DatePicker). */
    fun toUtcDateMillis(timestamp: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val local = Calendar.getInstance(timeZone).apply { timeInMillis = timestamp }
        return Calendar.getInstance(UTC).apply {
            clear()
            set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }

    /** Mengganti tanggal [timestamp] dengan tanggal pilihan DatePicker; jam, menit, dan detik tetap. */
    fun withDate(timestamp: Long, utcDateMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Long {
        val picked = Calendar.getInstance(UTC).apply { timeInMillis = utcDateMillis }
        return Calendar.getInstance(timeZone).apply {
            timeInMillis = timestamp
            set(picked.get(Calendar.YEAR), picked.get(Calendar.MONTH), picked.get(Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }

    /**
     * Mengganti jam & menit [timestamp]; tanggal tetap. Jika jam & menit sama dengan sebelumnya,
     * timestamp dikembalikan apa adanya (detik asli tidak hilang).
     */
    fun withTime(timestamp: Long, hour: Int, minute: Int, timeZone: TimeZone = TimeZone.getDefault()): Long {
        if (hourOf(timestamp, timeZone) == hour && minuteOf(timestamp, timeZone) == minute) return timestamp
        return Calendar.getInstance(timeZone).apply {
            timeInMillis = timestamp
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun hourOf(timestamp: Long, timeZone: TimeZone = TimeZone.getDefault()): Int =
        Calendar.getInstance(timeZone).apply { timeInMillis = timestamp }.get(Calendar.HOUR_OF_DAY)

    fun minuteOf(timestamp: Long, timeZone: TimeZone = TimeZone.getDefault()): Int =
        Calendar.getInstance(timeZone).apply { timeInMillis = timestamp }.get(Calendar.MINUTE)

    /** Waktu transaksi tidak boleh melewati waktu sekarang. */
    fun isInFuture(timestamp: Long, nowMillis: Long): Boolean = timestamp > nowMillis

    /** Tanggal DatePicker (tengah malam UTC) boleh dipilih jika tidak setelah hari ini. */
    fun isSelectableDate(utcDateMillis: Long, nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Boolean =
        utcDateMillis <= toUtcDateMillis(nowMillis, timeZone)

    const val FUTURE_ERROR = "Waktu transaksi tidak boleh di masa depan"
}
