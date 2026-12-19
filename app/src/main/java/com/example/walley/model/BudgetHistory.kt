package com.example.walley.model

import java.util.Calendar
import java.util.Locale

/**
 * Aturan riwayat batas bulanan. Riwayat disimpan sebagai peta kunci bulan "yyyy-MM" ke batas
 * yang berlaku sejak bulan itu. Fungsi murni (tanpa Android) supaya bisa diuji.
 */
object BudgetHistoryRules {

    /** Batas jumlah entri yang disimpan (3 tahun perubahan sudah lebih dari cukup). */
    const val MAX_ENTRIES = 36

    /** Kunci bulan, contoh 2026-12. [month0] dimulai dari 0 (Januari) seperti Calendar. */
    fun monthKey(year: Int, month0: Int): String =
        String.format(Locale.US, "%04d-%02d", year, month0 + 1)

    fun monthKey(millis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return monthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
    }

    /** Kunci bulan sebelum [millis]. */
    fun previousMonthKey(millis: Long): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = millis
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, -1)
        }
        return monthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
    }

    /**
     * Batas yang berlaku di bulan [monthKey]:
     * - entri terakhir yang dimulai pada atau sebelum bulan itu;
     * - bulan sebelum entri pertama memakai entri pertama (batas paling awal yang diketahui);
     * - riwayat kosong (data lama sebelum fitur ini) memakai [fallback], yaitu batas sekarang.
     */
    fun limitForMonth(monthKey: String, history: Map<String, Double>, fallback: Double?): Double? {
        if (history.isEmpty()) return fallback
        val key = history.keys.filter { it <= monthKey }.maxOrNull() ?: history.keys.min()
        return history[key]
    }

    /**
     * Riwayat baru setelah pengguna menyimpan batas bulanan [newMonthly] di bulan [currentKey].
     * Jika riwayat masih kosong tetapi sudah ada batas lama yang berbeda, batas lama dicatat
     * di bulan sebelumnya ([previousKey]) supaya bulan-bulan lalu tetap memakai batas lama.
     */
    fun recordMonthly(
        history: Map<String, Double>,
        currentKey: String,
        previousKey: String,
        newMonthly: Double,
        previousMonthly: Double?
    ): Map<String, Double> {
        val result = history.toSortedMap()
        if (result.isEmpty() && previousMonthly != null && previousMonthly != newMonthly) {
            result[previousKey] = previousMonthly
        }
        result[currentKey] = newMonthly
        while (result.size > MAX_ENTRIES) result.remove(result.firstKey())
        return result.toMap()
    }
}
