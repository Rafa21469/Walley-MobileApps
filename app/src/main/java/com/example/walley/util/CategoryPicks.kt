package com.example.walley.util

import com.example.walley.model.CustomCategory
import com.example.walley.model.CustomCategoryRules

/** Memilih kategori yang ditampilkan lebih dulu di pemilih kategori. Fungsi murni. */
object CategoryPicks {

    /** Kategori pengeluaran yang selalu tampil di baris pertama. */
    private val FIXED_EXPENSE = listOf("Makan & Minum", "Transport", "Belanja", "Hiburan")

    /** Nama yang bisa dipilih untuk jenis ini, memakai ejaan di daftar kategori. */
    private fun available(isIncome: Boolean, custom: List<CustomCategory>): List<String> =
        CustomCategoryRules.builtInFor(isIncome, custom).map { it.name } + custom.map { it.name }

    /** Kategori yang paling sering dicatat, terbanyak dulu; kosong jika belum ada transaksi. */
    fun frequent(isIncome: Boolean, usage: Map<String, Int>, custom: List<CustomCategory>, max: Int): List<String> {
        val count = HashMap<String, Int>()
        usage.forEach { (name, n) -> count.merge(name.trim().lowercase(), n, Int::plus) }
        return available(isIncome, custom)
            .filter { (count[it.lowercase()] ?: 0) > 0 }
            .sortedByDescending { count[it.lowercase()] }
            .take(max)
    }

    /**
     * Isi baris pilihan cepat sebanyak [slots]: kategori tetap, yang sering dipakai, buatan pengguna,
     * lalu kategori bawaan lain. Kategori [selected] selalu ikut tampil.
     */
    fun quick(
        selected: String,
        isIncome: Boolean,
        usage: Map<String, Int>,
        custom: List<CustomCategory>,
        slots: Int
    ): List<String> {
        val all = available(isIncome, custom)
        val fixed = if (isIncome) listOf(CustomCategoryRules.INCOME) else FIXED_EXPENSE
        val customNames = if (isIncome) emptyList() else custom.map { it.name }
        val picks = (fixed + frequent(isIncome, usage, custom, all.size) + customNames + all)
            .distinctBy { it.lowercase() }
            .take(slots)
        val current = CustomCategoryRules.allCategories(custom)
            .firstOrNull { it.name.equals(selected.trim(), ignoreCase = true) }?.name
        return if (current == null || picks.any { it == current }) picks else picks.dropLast(1) + current
    }
}
