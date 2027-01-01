package com.example.walley.model

data class Category(
    val id: String,
    val name: String,
    val iconName: String,
    val colorHex: String,
    val isIncome: Boolean = false
) {
    companion object {
        val DEFAULT_CATEGORIES = listOf(
            Category("cat_1", "Makan & Minum", "Restaurant", "#FF9800"),
            Category("cat_2", "Transport", "DirectionsBus", "#2196F3"),
            Category("cat_3", "Belanja", "ShoppingBag", "#E91E63"),
            Category("cat_4", "Hiburan", "SportsEsports", "#9C27B0"),
            Category("cat_5", "Pemasukan", "Payments", "#4CAF50", isIncome = true),
            Category("cat_6", "Lainnya", "Category", "#607D8B")
        )

        /**
         * Kategori bawaan tambahan. Tidak punya batas anggaran sendiri, tetapi tetap dihitung
         * ke total bulanan. Id tidak boleh diubah karena tersimpan bersama transaksi.
         */
        val EXTRA_CATEGORIES = listOf(
            Category("cat_7", "Kos", "Kos", "#F97316"),
            Category("cat_8", "Listrik", "Listrik", "#EAB308"),
            Category("cat_9", "Internet", "Internet", "#0EA5E9"),
            Category("cat_10", "Pulsa", "Pulsa", "#14B8A6"),
            Category("cat_11", "Kuliah", "Kuliah", "#6366F1"),
            Category("cat_12", "Kesehatan", "Kesehatan", "#EF4444"),
            Category("cat_13", "Pakaian", "Pakaian", "#EC4899"),
            Category("cat_14", "Perawatan", "Perawatan", "#D946EF"),
            Category("cat_15", "Nongkrong", "Nongkrong", "#A16207"),
            Category("cat_16", "Liburan", "Liburan", "#22C55E"),
            Category("cat_17", "Donasi", "Donasi", "#84CC16"),
            Category("cat_18", "Gaji", "Gaji", "#0F766E", isIncome = true),
            Category("cat_19", "Uang saku", "UangSaku", "#0891B2", isIncome = true),
            Category("cat_20", "Hadiah", "Hadiah", "#F59E0B", isIncome = true)
        )
    }
}
