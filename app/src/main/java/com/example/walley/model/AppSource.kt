package com.example.walley.model

enum class SourceCategory {
    E_WALLET,
    M_BANKING,
    EMAIL
}

data class AppSource(
    val packageName: String,
    val appName: String,
    val category: SourceCategory,
    val isEnabled: Boolean,
    val lastReadNotificationTime: String? = null
) {
    companion object {
        val MOCK_SOURCES = listOf(
            AppSource("com.dana", "DANA", SourceCategory.E_WALLET, isEnabled = true, "10 menit yang lalu"),
            AppSource("com.gopay", "GoPay", SourceCategory.E_WALLET, isEnabled = true, "1 jam yang lalu"),
            AppSource("com.ovo", "OVO", SourceCategory.E_WALLET, isEnabled = false, null),
            AppSource("com.shopeepay", "ShopeePay", SourceCategory.E_WALLET, isEnabled = true, "Kemarin"),
            AppSource("com.bca", "BCA Mobile", SourceCategory.M_BANKING, isEnabled = true, "3 jam yang lalu"),
            AppSource("com.mandiri.livin", "Livin' by Mandiri", SourceCategory.M_BANKING, isEnabled = false, null),
            AppSource("com.seabank", "SeaBank", SourceCategory.M_BANKING, isEnabled = true, "2 hari yang lalu")
        )
    }
}
