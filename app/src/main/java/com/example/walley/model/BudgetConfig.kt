package com.example.walley.model

/**
 * Konfigurasi anggaran. Nilai bawaan batas merujuk ke [BudgetDefaults] (satu sumber);
 * batas efektif yang dipakai layar dibaca lewat [BudgetLimits.effectiveMonthly] / [BudgetLimits.effectiveCategories].
 */
object BudgetConfig {
    const val MONTHLY_LIMIT = BudgetDefaults.MONTHLY_LIMIT

    val CATEGORY_LIMITS: List<Pair<String, Double>> get() = BudgetDefaults.CATEGORY_LIMITS

    /** Ambang batas peringatan "Hampir habis". */
    const val WARNING_THRESHOLD = 0.8f
}

/** Ringkasan transaksi untuk satu bulan kalender. */
data class MonthlySummary(
    val monthLabel: String,
    val totalExpense: Double,
    val totalIncome: Double,
    val expenseByCategory: Map<String, Double>,
    val transactionCount: Int
) {
    val remainingBudget: Double get() = BudgetConfig.MONTHLY_LIMIT - totalExpense
    val budgetProgress: Float get() = (totalExpense / BudgetConfig.MONTHLY_LIMIT).toFloat()
}
