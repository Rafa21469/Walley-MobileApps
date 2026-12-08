package com.example.walley.model

/**
 * Batas anggaran yang sudah diatur pengguna lewat "Atur batas anggaran".
 * Nilai null / kategori yang tidak ada berarti pengguna belum mengubahnya,
 * sehingga dipakai nilai bawaan [BudgetDefaults]. Nilai bawaan tidak pernah
 * ditulis ke penyimpanan; nilai yang disimpan pengguna selalu diutamakan.
 */
data class BudgetLimits(
    val monthlyLimit: Double? = null,
    val categoryLimits: Map<String, Double> = emptyMap()
) {
    fun monthlyOr(default: Double): Double = monthlyLimit ?: default

    fun categoryOr(categoryName: String, default: Double): Double =
        categoryLimits[categoryName] ?: default

    /** Batas bulanan efektif untuk semua layar dan notifikasi. */
    fun effectiveMonthly(): Double = monthlyOr(BudgetDefaults.MONTHLY_LIMIT)

    /** Batas kategori efektif (urutan = urutan tampilan) untuk semua layar dan notifikasi. */
    fun effectiveCategories(): List<Pair<String, Double>> =
        BudgetDefaults.CATEGORY_LIMITS.map { (name, default) -> name to categoryOr(name, default) }
}

/**
 * Satu-satunya sumber nilai bawaan batas anggaran (dipakai jika pengguna belum menyimpan batas).
 * Dipakai bersama oleh Transaksi, Ringkasan, Anggaran, dialog batas, dan notifikasi anggaran.
 */
object BudgetDefaults {
    const val MONTHLY_LIMIT = 3_000_000.0

    val CATEGORY_LIMITS: List<Pair<String, Double>> = listOf(
        "Makan & Minum" to 1_000_000.0,
        "Transport" to 500_000.0,
        "Belanja" to 800_000.0,
        "Hiburan" to 300_000.0
    )
}
