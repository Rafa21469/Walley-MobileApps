package com.example.walley.model

/**
 * Batas anggaran yang sudah diatur pengguna lewat "Atur batas anggaran".
 * Nilai null / kategori yang tidak ada berarti pengguna belum mengaturnya: layar
 * dan dialog menampilkan keadaan kosong, dan notifikasi tidak dikirim. Nilai bawaan
 * [BudgetDefaults] hanya dipakai sebagai contoh angka di dialog dan tidak pernah
 * ditulis ke penyimpanan.
 */
data class BudgetLimits(
    val monthlyLimit: Double? = null,
    val categoryLimits: Map<String, Double> = emptyMap(),
    /** Riwayat batas bulanan: "yyyy-MM" ke batas yang berlaku sejak bulan itu (lihat [BudgetHistoryRules]). */
    val monthlyHistory: Map<String, Double> = emptyMap()
) {
    /** Semua kategori untuk dialog batas (urutan = urutan tampilan); null = belum pernah diatur. */
    fun dialogCategories(): List<Pair<String, Double?>> =
        BudgetDefaults.CATEGORY_LIMITS.map { (name, _) -> name to categoryLimits[name] }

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
}

/**
 * Contoh angka anggaran untuk dialog batas, sekaligus daftar dan urutan kategori yang bisa diberi batas.
 */
object BudgetDefaults {
    const val MONTHLY_LIMIT = 3_000_000.0

    val CATEGORY_LIMITS: List<Pair<String, Double>> = listOf(
        "Transport" to 500_000.0,
        "Belanja" to 800_000.0,
        "Hiburan" to 300_000.0
    )
}
