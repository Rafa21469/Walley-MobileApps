package com.example.walley.util

import kotlin.math.floor

/** Satu baris "Per kategori" di Ringkasan (hanya untuk tampilan). */
data class CategoryShare(
    val name: String,
    val amount: Double,
    /** Porsi sebenarnya terhadap total pengeluaran (0..1), dipakai untuk panjang progress bar. */
    val fraction: Float,
    /** Persen bulat hasil Largest Remainder; 0 untuk baris berlabel "<1%". */
    val percent: Int,
    /** Label yang ditampilkan, misalnya "51%" atau "<1%". */
    val percentLabel: String
)

/**
 * Menyusun data daftar "Per kategori" dari total pengeluaran per nama kategori pada bulan terpilih.
 * Fungsi murni: tidak membaca atau mengubah data tersimpan.
 */
object CategoryBreakdown {

    const val OTHER = "Lainnya"

    /** Kategori pengeluaran yang ditampilkan; nama lain digabung ke [OTHER] hanya untuk tampilan. */
    val DISPLAY_CATEGORIES = listOf("Makan & Minum", "Transport", "Belanja", "Hiburan", OTHER)

    /**
     * @param customCategories nama kategori buatan pengguna; tampil sebagai baris sendiri,
     *   tidak digabung ke "Lainnya".
     */
    fun build(
        expenseByCategory: Map<String, Double>,
        customCategories: List<String> = emptyList()
    ): List<CategoryShare> {
        val displayCategories = DISPLAY_CATEGORIES.dropLast(1) + customCategories + OTHER
        // 1. Kategori di luar daftar tampilan digabung ke "Lainnya" agar jumlah baris = total pengeluaran.
        val merged = LinkedHashMap<String, Double>()
        expenseByCategory.forEach { (rawName, amount) ->
            if (amount <= 0.0) return@forEach
            val name = displayCategories.firstOrNull { it.equals(rawName.trim(), ignoreCase = true) } ?: OTHER
            merged[name] = (merged[name] ?: 0.0) + amount
        }
        if (merged.isEmpty()) return emptyList()

        // 2. Urut dari nominal terbesar; nominal sama mengikuti urutan kategori tampilan.
        val sorted = merged.entries.sortedWith(
            compareByDescending<Map.Entry<String, Double>> { it.value }
                .thenBy { displayCategories.indexOf(it.key) }
        )
        return fromSorted(sorted.map { it.key to it.value })
    }

    /**
     * Menghitung porsi dan persen bulat dari nominal yang sudah diurutkan (terbesar dulu).
     * Dipakai juga oleh donat Pemasukan dan Selisih di Ringkasan.
     */
    fun fromSorted(sorted: List<Pair<String, Double>>): List<CategoryShare> {
        if (sorted.isEmpty()) return emptyList()
        val total = sorted.sumOf { it.second }

        // 3. Largest Remainder: bulatkan ke bawah, lalu sisa poin diberikan ke pecahan terbesar
        //    sehingga jumlahnya tepat 100. Porsi < 1% berlabel "<1%" dan tidak ikut menerima sisa.
        val raw = sorted.map { it.second / total * 100.0 }
        val tiny = raw.map { it < 1.0 }
        val percents = raw.mapIndexed { i, r -> if (tiny[i]) 0 else floor(r).toInt() }.toMutableList()
        var leftover = 100 - percents.sum()
        val order = raw.indices
            .filter { !tiny[it] }
            .sortedWith(compareByDescending<Int> { raw[it] - floor(raw[it]) }.thenBy { it })
        var k = 0
        while (leftover > 0 && order.isNotEmpty()) {
            percents[order[k % order.size]] += 1
            leftover--
            k++
        }

        return sorted.mapIndexed { i, entry ->
            CategoryShare(
                name = entry.first,
                amount = entry.second,
                fraction = (entry.second / total).toFloat(),
                percent = percents[i],
                percentLabel = if (tiny[i]) "<1%" else "${percents[i]}%"
            )
        }
    }
}
