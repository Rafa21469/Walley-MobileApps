package com.example.walley.notification

import com.example.walley.data.local.entity.TransactionEntity
import com.example.walley.model.BudgetConfig
import java.util.Calendar
import java.util.Locale

/** Level peringatan anggaran: mendekati batas (80%) atau melewati batas (100%). */
enum class BudgetAlertLevel(val percent: Int) {
    WARNING(80),
    EXCEEDED(100)
}

/**
 * Satu peringatan yang perlu dikirim.
 * [categoryName] null berarti total anggaran bulanan.
 */
data class BudgetAlert(
    val categoryName: String?,
    val level: BudgetAlertLevel,
    val spent: Double,
    val limit: Double
) {
    val scope: String get() = categoryName ?: BudgetAlertEvaluator.TOTAL_SCOPE
    val usedPercent: Int get() = if (limit > 0) ((spent / limit) * 100).toInt() else 0
}

/**
 * Logika murni (tanpa Android) untuk menentukan peringatan anggaran yang perlu dikirim.
 * Perhitungan pengeluaran mengikuti halaman Anggaran: hanya transaksi EXPENSE bulan berjalan,
 * dikelompokkan per categoryName; total = semua pengeluaran bulan ini.
 */
object BudgetAlertEvaluator {

    const val TOTAL_SCOPE = "__total__"

    /** Kunci bulan, misal "2026-12". Dipakai untuk anti-spam per bulan. */
    fun monthKey(nowMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    /** Kunci anti-spam untuk satu cakupan & level pada bulan tertentu. */
    fun alertKey(monthKey: String, scope: String, level: BudgetAlertLevel): String =
        "$monthKey|$scope|${level.percent}"

    /** Pengeluaran bulan berjalan per kategori (sama dengan filter halaman Anggaran). */
    fun currentMonthExpenseByCategory(
        transactions: List<TransactionEntity>,
        nowMillis: Long
    ): Map<String, Double> {
        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val targetYear = now.get(Calendar.YEAR)
        val targetMonth = now.get(Calendar.MONTH)
        val cal = Calendar.getInstance()
        return transactions
            .filter { tx ->
                tx.type == "EXPENSE" && (
                    tx.timestamp <= 0L || run {
                        cal.timeInMillis = tx.timestamp
                        cal.get(Calendar.YEAR) == targetYear && cal.get(Calendar.MONTH) == targetMonth
                    }
                )
            }
            .groupBy {
                val trimmed = it.categoryName.trim()
                if (trimmed.equals("Makan & Minum", ignoreCase = true)) "Belanja" else trimmed
            }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
    }

    /**
     * Menentukan peringatan baru yang perlu dikirim.
     * - Hanya level tertinggi yang tercapai yang dikirim (tidak dobel 80% + 100% sekaligus).
     * - Level yang sudah pernah dikirim bulan ini ([alreadySentKeys]) tidak dikirim lagi.
     * - Jika 100% sudah terkirim, 80% tidak dikirim lagi.
     */
    fun evaluate(
        expenseByCategory: Map<String, Double>,
        monthlyLimit: Double,
        categoryLimits: List<Pair<String, Double>>,
        monthKey: String,
        alreadySentKeys: Set<String>
    ): List<BudgetAlert> {
        val scopes = buildList {
            add(Triple<String?, Double, Double>(null, expenseByCategory.values.sum(), monthlyLimit))
            categoryLimits.forEach { (name, limit) ->
                add(Triple(name, expenseByCategory[name] ?: 0.0, limit))
            }
        }

        return scopes.mapNotNull { (categoryName, spent, limit) ->
            val level = reachedLevel(spent, limit) ?: return@mapNotNull null
            val scope = categoryName ?: TOTAL_SCOPE
            val exceededSent = alertKey(monthKey, scope, BudgetAlertLevel.EXCEEDED) in alreadySentKeys
            val warningSent = alertKey(monthKey, scope, BudgetAlertLevel.WARNING) in alreadySentKeys
            val shouldSend = when (level) {
                BudgetAlertLevel.EXCEEDED -> !exceededSent
                BudgetAlertLevel.WARNING -> !warningSent && !exceededSent
            }
            if (shouldSend) BudgetAlert(categoryName, level, spent, limit) else null
        }
    }

    /** Kunci yang ditandai terkirim untuk satu peringatan (100% juga menandai 80%). */
    fun keysToMarkSent(monthKey: String, alert: BudgetAlert): Set<String> = buildSet {
        add(alertKey(monthKey, alert.scope, alert.level))
        if (alert.level == BudgetAlertLevel.EXCEEDED) {
            add(alertKey(monthKey, alert.scope, BudgetAlertLevel.WARNING))
        }
    }

    private fun reachedLevel(spent: Double, limit: Double): BudgetAlertLevel? {
        if (limit <= 0.0 || spent <= 0.0) return null
        // Dibandingkan sebagai Float, sama seperti layar Ringkasan/Anggaran ("Hampir habis" di >= 80%).
        val ratio = (spent / limit).toFloat()
        return when {
            ratio >= 1f -> BudgetAlertLevel.EXCEEDED
            ratio >= BudgetConfig.WARNING_THRESHOLD -> BudgetAlertLevel.WARNING
            else -> null
        }
    }
}
