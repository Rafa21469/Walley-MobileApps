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
    }
}
