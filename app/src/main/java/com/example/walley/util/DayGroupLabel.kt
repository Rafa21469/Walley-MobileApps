package com.example.walley.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

/**
 * Menentukan label grup tanggal transaksi: "Hari ini", "Kemarin", atau tanggal lengkap.
 * Fungsi murni (waktu "sekarang" diberikan sebagai parameter) supaya mudah diuji.
 * "Kemarin" dihitung dengan mundur satu hari dari hari ini memakai Calendar, sehingga
 * pergantian bulan, tahun, dan tahun kabisat otomatis benar.
 */
object DayGroupLabel {

    const val TODAY = "Hari ini"
    const val YESTERDAY = "Kemarin"

    fun format(
        timestamp: Long,
        nowMillis: Long,
        fallbackFormat: SimpleDateFormat,
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        if (timestamp <= 0L) return TODAY
        val now = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        val target = Calendar.getInstance(timeZone).apply { timeInMillis = timestamp }
        val yesterday = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        return when {
            isSameDay(target, now) -> TODAY
            isSameDay(target, yesterday) -> YESTERDAY
            else -> fallbackFormat.format(Date(timestamp))
        }
    }

    /**
     * Kunci hari kalender (tahun * 1000 + hari ke-n dalam tahun). Nilainya hanya berubah
     * saat tanggal berganti, jadi dipakai untuk tahu kapan label perlu dihitung ulang.
     */
    fun dayKey(nowMillis: Long, timeZone: TimeZone = TimeZone.getDefault()): Int {
        val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
}
