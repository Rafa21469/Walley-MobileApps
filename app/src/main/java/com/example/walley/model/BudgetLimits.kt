package com.example.walley.model

/**
 * Batas anggaran yang sudah diatur pengguna lewat "Atur batas anggaran".
 * Nilai null / kategori yang tidak ada berarti pengguna belum mengaturnya: layar
 * menampilkan keadaan kosong dan notifikasi tidak dikirim. Nilai bawaan
 * [BudgetDefaults] hanya dipakai sebagai isian awal dialog dan tidak pernah
 * ditulis ke penyimpanan tanpa disimpan pengguna.
 */
data class BudgetLimits(
    val monthlyLimit: Double? = null,
    val categoryLimits: Map<String, Double> = emptyMap(),
    /** Riwayat batas bulanan: "yyyy-MM" ke batas yang berlaku sejak bulan itu (lihat [BudgetHistoryRules]). */
    val monthlyHistory: Map<String, Double> = emptyMap()
) {
    fun monthlyOr(default: Double): Double = monthlyLimit ?: default

    fun categoryOr(categoryName: String, default: Double): Double =
        categoryLimits[categoryName] ?: default

    /** Batas bulanan untuk isian awal dialog (nilai tersimpan, atau bawaan jika belum diatur). */
    fun effectiveMonthly(): Double = monthlyOr(BudgetDefaults.MONTHLY_LIMIT)

    /** Batas kategori untuk isian awal dialog (urutan = urutan tampilan). */
    fun effectiveCategories(): List<Pair<String, Double>> =
        BudgetDefaults.CATEGORY_LIMITS.map { (name, default) -> name to categoryOr(name, default) }

    /** True jika pengguna sudah menyimpan batas bulanan sendiri. */
    val isMonthlySet: Boolean get() = monthlyLimit != null

    /** True jika ada batas apa pun yang disimpan pengguna (bulanan atau kategori). */
    val hasAnyLimit: Boolean get() = monthlyLimit != null || categoryLimits.isNotEmpty()

    /**
     * Batas kategori yang benar-benar disimpan pengguna (urutan = urutan tampilan).
     * Dipakai layar dan notifikasi; kategori yang belum diatur tidak ikut dihitung.
     */
    fun configuredCategories(): List<Pair<String, Double>> =
        BudgetDefaults.CATEGORY_LIMITS.mapNotNull { (name, _) -> categoryLimits[name]?.let { name to it } }

    /** True jika batas bulanan dan semua kategori sudah disimpan pengguna. */
    val isFullyConfigured: Boolean
        get() = isMonthlySet && BudgetDefaults.CATEGORY_LIMITS.all { (name, _) -> categoryLimits.containsKey(name) }
}

/**
 * Satu-satunya sumber nilai bawaan batas anggaran (dipakai jika pengguna belum menyimpan batas).
 * Dipakai bersama oleh Transaksi, Ringkasan, Anggaran, dialog batas, dan notifikasi anggaran.
 */
object BudgetDefaults {
    const val MONTHLY_LIMIT = 3_000_000.0

    val CATEGORY_LIMITS: List<Pair<String, Double>> = listOf(
        "Transport" to 500_000.0,
        "Belanja" to 800_000.0,
        "Hiburan" to 300_000.0
    )
}
