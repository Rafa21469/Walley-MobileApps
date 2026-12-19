package com.example.walley.ui.navigation

import androidx.annotation.DrawableRes
import com.example.walley.R

/** [iconRes] hanya untuk tab bottom bar: ikon SVG `ic_*.xml` (AGENTS.md). */
sealed class Screen(val route: String, val title: String? = null, @DrawableRes val iconRes: Int? = null) {
    object Transactions : Screen("transactions", "Transaksi", R.drawable.ic_receipt)
    object Summary : Screen("summary", "Ringkasan", R.drawable.ic_pie_chart)
    object Budget : Screen("budget", "Anggaran", R.drawable.ic_wallet)
    
    object ReviewTransaction : Screen("review/{transactionId}", "Tinjau Transaksi") {
        fun createRoute(transactionId: String) = "review/$transactionId"
    }
    object AddTransaction : Screen("add", "Tambah Transaksi")
    object BudgetHistory : Screen("budget/history", "Riwayat Anggaran")
    object AppSources : Screen("sources", "Sumber Transaksi")
    object Export : Screen("export", "Ekspor Data")
    object More : Screen("more", "Lainnya", R.drawable.ic_layout_grid)
    object Onboarding : Screen("onboarding", "Selamat Datang")
}

val bottomNavScreens = listOf(
    Screen.Transactions,
    Screen.Summary,
    Screen.Budget,
    Screen.More
)
