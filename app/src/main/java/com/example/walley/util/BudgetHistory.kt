package com.example.walley.util

import com.example.walley.model.BudgetHistoryRules
import java.util.Calendar
import kotlin.math.floor

/** Status satu bulan di Riwayat Anggaran. */
enum class MonthStatus {
    /** Tidak ada pengeluaran di bulan itu. */
    NO_DATA,

    /** Ada pengeluaran, tetapi belum ada batas bulanan. */
    NO_LIMIT,
    SAFE,
    NEAR_LIMIT,
    OVER_LIMIT
}

/** Ringkasan satu bulan untuk grafik dan daftar Riwayat Anggaran. */
data class MonthBudgetSummary(
    val monthKey: String,
    val year: Int,
    /** Bulan dimulai dari 0 (Januari), sama seperti Calendar. */
    val month: Int,
    val spent: Double,
    /** Batas yang berlaku di bulan itu, null jika belum ada batas. */
    val limit: Double?,
    val status: MonthStatus,
    /** Persen terpakai (dibulatkan ke bawah), null jika tidak ada batas. */
    val usedPercent: Int?,
    /** Perubahan pengeluaran dibanding bulan sebelumnya (0.12 = naik 12%), null jika tidak bisa dibandingkan. */
    val changeFromPrevious: Double?,
    val isCurrentMonth: Boolean
)

/** Ringkasan beberapa bulan sekaligus (kartu statistik di atas daftar). */
data class HistoryStats(
    /** Rata-rata pengeluaran per bulan dari bulan yang sudah selesai dan punya data (0 jika belum ada). */
    val averageSpent: Double,
    val monthsWithData: Int,
    val monthsOverLimit: Int,
    /** Bulan selesai dengan pengeluaran terkecil, null jika belum ada. Bulan berjalan tidak ikut (belum lengkap). */
    val lowestMonth: MonthBudgetSummary?
)

object BudgetHistory {

    const val DEFAULT_MONTHS = 6

    /**
     * Ringkasan [months] bulan terakhir sampai bulan berjalan, urut dari yang paling lama.
     * Transaksi tanpa tanggal (timestamp <= 0) dihitung di bulan berjalan, sama seperti halaman Anggaran.
     *
     * @param history riwayat batas bulanan ("yyyy-MM" ke batas).
     * @param fallbackLimit batas bulanan sekarang, dipakai jika riwayat masih kosong.
     */
    fun build(
        expenses: List<ExpenseEntry>,
        history: Map<String, Double>,
        fallbackLimit: Double?,
        nowMillis: Long,
        months: Int = DEFAULT_MONTHS
    ): List<MonthBudgetSummary> {
        val currentKey = BudgetHistoryRules.monthKey(nowMillis)
        val spentByMonth = expenses.groupBy { entry ->
            if (entry.timestamp <= 0L) currentKey else BudgetHistoryRules.monthKey(entry.timestamp)
        }.mapValues { (_, list) -> list.sumOf { it.amount } }

        // Satu bulan tambahan di depan supaya bulan pertama juga punya pembanding.
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, -months)
        }
        var previousSpent = spentByMonth[BudgetHistoryRules.monthKey(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))] ?: 0.0

        return (0 until months).map {
            cal.add(Calendar.MONTH, 1)
            val year = cal.get(Calendar.YEAR)
            val month = cal.get(Calendar.MONTH)
            val key = BudgetHistoryRules.monthKey(year, month)
            val spent = spentByMonth[key] ?: 0.0
            val limit = BudgetHistoryRules.limitForMonth(key, history, fallbackLimit)?.takeIf { it > 0.0 }
            val change = if (previousSpent > 0.0 && spent > 0.0) (spent - previousSpent) / previousSpent else null
            previousSpent = spent

            MonthBudgetSummary(
                monthKey = key,
                year = year,
                month = month,
                spent = spent,
                limit = limit,
                status = statusOf(spent, limit),
                usedPercent = limit?.let { floor(spent / it * 100.0).toInt() },
                changeFromPrevious = change,
                isCurrentMonth = key == currentKey
            )
        }
    }

    fun stats(summaries: List<MonthBudgetSummary>): HistoryStats {
        val withData = summaries.filter { it.status != MonthStatus.NO_DATA }
        val completed = withData.filter { !it.isCurrentMonth }
        return HistoryStats(
            averageSpent = if (completed.isEmpty()) 0.0 else completed.sumOf { it.spent } / completed.size,
            monthsWithData = withData.size,
            monthsOverLimit = withData.count { it.status == MonthStatus.OVER_LIMIT },
            lowestMonth = completed.minByOrNull { it.spent }
        )
    }

    private fun statusOf(spent: Double, limit: Double?): MonthStatus = when {
        spent <= 0.0 -> MonthStatus.NO_DATA
        limit == null -> MonthStatus.NO_LIMIT
        else -> when (BudgetStatus.of(spent, limit).level) {
            BudgetLevel.SAFE -> MonthStatus.SAFE
            BudgetLevel.NEAR_LIMIT -> MonthStatus.NEAR_LIMIT
            BudgetLevel.OVER_LIMIT -> MonthStatus.OVER_LIMIT
        }
    }
}
