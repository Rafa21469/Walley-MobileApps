package com.example.walley.model

/**
 * Isi dialog "Atur Batas Anggaran" dan aturan penyimpanannya.
 *
 * Batas yang belum pernah disimpan (null) tampil kosong: total bulanan wajib diisi sebelum menyimpan,
 * sedangkan batas kategori boleh dilewati. Batas yang sudah tersimpan tidak boleh dikosongkan.
 */
data class BudgetLimitForm(
    val savedMonthly: Double?,
    val savedCategories: List<Pair<String, Double?>>,
    val monthlyText: String,
    val categoryTexts: Map<String, String>
) {
    val monthly: Long? = monthlyText.toPositiveAmountOrNull()

    private val categories: Map<String, Long?> =
        savedCategories.associate { (name, _) -> name to categoryTexts[name].orEmpty().toPositiveAmountOrNull() }

    val allocated: Long = categories.values.sumOf { it ?: 0L }

    val isMonthlyInvalid: Boolean = savedMonthly != null && monthly == null

    fun category(name: String): Long? = categories[name]

    fun isCategoryInvalid(name: String): Boolean =
        categories[name] == null && savedCategories.any { it.first == name && it.second != null }

    /** Hanya nilai yang diubah pengguna; null berarti tidak diubah. */
    val changedMonthly: Double? = monthly?.takeIf { it != savedMonthly?.toLong() }?.toDouble()

    val changedCategories: Map<String, Double> = savedCategories.mapNotNull { (name, saved) ->
        categories[name]?.takeIf { it != saved?.toLong() }?.let { name to it.toDouble() }
    }.toMap()

    val canSave: Boolean = monthly != null &&
        savedCategories.none { isCategoryInvalid(it.first) } &&
        (changedMonthly != null || changedCategories.isNotEmpty())

    private fun String.toPositiveAmountOrNull(): Long? = toLongOrNull()?.takeIf { it > 0L }

    companion object {
        /** Teks awal kolom: angka tersimpan, atau kosong jika belum pernah diatur. */
        fun initialText(saved: Double?): String = saved?.toLong()?.toString().orEmpty()
    }
}
