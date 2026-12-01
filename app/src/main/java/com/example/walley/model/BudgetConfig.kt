package com.example.walley.model

/**
 * Batas anggaran default. Satu sumber untuk semua layar (Transaksi, Ringkasan, Anggaran).
 * TODO: jadikan bisa diatur user (simpan di SharedPreferences/DataStore).
 */
object BudgetConfig {
    const val MONTHLY_LIMIT = 3_000_000.0

    val CATEGORY_LIMITS: List<Pair<String, Double>> = listOf(
        "Makan & Minum" to 1_000_000.0,
        "Transport" to 500_000.0,
        "Belanja" to 800_000.0,
        "Hiburan" to 300_000.0
    )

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
