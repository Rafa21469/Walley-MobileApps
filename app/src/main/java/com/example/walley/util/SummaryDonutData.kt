package com.example.walley.util

import kotlin.math.roundToInt

/**
 * Data donat Pemasukan dan Selisih di halaman Ringkasan.
 * Fungsi murni: tidak membaca atau mengubah data tersimpan.
 */
object SummaryDonutData {

    const val OTHER = "Lainnya"
    const val INCOME = "Pemasukan"
    const val EXPENSE = "Pengeluaran"

    /**
     * Pemasukan dikelompokkan per sumber (nama merchant/pengirim). Nama sama tanpa memedulikan huruf besar
     * dan spasi digabung, memakai ejaan pertama. Lebih dari [maxSources] sumber: sisanya digabung ke "Lainnya".
     */
    fun incomeBySource(entries: List<Pair<String, Double>>, maxSources: Int = 4): List<CategoryShare> {
        val merged = LinkedHashMap<String, Pair<String, Double>>()
        entries.forEach { (rawName, amount) ->
            if (amount <= 0.0) return@forEach
            val name = rawName.trim().ifEmpty { OTHER }
            val key = name.lowercase()
            val current = merged[key]
            merged[key] = (current?.first ?: name) to ((current?.second ?: 0.0) + amount)
        }
        if (merged.isEmpty()) return emptyList()

        val sorted = merged.values.sortedByDescending { it.second }
        val named = sorted.filter { !it.first.equals(OTHER, ignoreCase = true) }
        val top = named.take(maxSources)
        val restAmount = sorted.sumOf { it.second } - top.sumOf { it.second }
        val result = if (restAmount > 0.0) top + (OTHER to restAmount) else top
        return CategoryBreakdown.fromSorted(result)
    }

    /** Pemasukan dibanding pengeluaran bulan ini; sisi yang nol tidak ditampilkan. */
    fun cashflow(income: Double, expense: Double): List<CategoryShare> =
        CategoryBreakdown.fromSorted(
            listOfNotNull(
                (INCOME to income).takeIf { income > 0.0 },
                (EXPENSE to expense).takeIf { expense > 0.0 }
            )
        )

    /** Persen pemasukan yang masih tersisa (0..100); null jika belum ada pemasukan. */
    fun remainingPercent(income: Double, expense: Double): Int? {
        if (income <= 0.0) return null
        return ((income - expense) / income * 100.0).roundToInt().coerceIn(0, 100)
    }
}
