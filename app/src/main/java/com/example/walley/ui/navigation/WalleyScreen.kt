package com.example.walley.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(val route: String, val title: String? = null, val icon: ImageVector? = null) {
    object Transactions : Screen("transactions", "Transaksi", Icons.Default.ReceiptLong)
    object Summary : Screen("summary", "Ringkasan", Icons.Default.PieChart)
    object Budget : Screen("budget", "Anggaran", Icons.Default.AccountBalanceWallet)
    
    object ReviewTransaction : Screen("review/{transactionId}", "Tinjau Transaksi") {
        fun createRoute(transactionId: String) = "review/$transactionId"
    }
    object AddTransaction : Screen("add", "Tambah Transaksi")
    object AppSources : Screen("sources", "Sumber Transaksi")
    object Onboarding : Screen("onboarding", "Selamat Datang")
}

val bottomNavScreens = listOf(
    Screen.Transactions,
    Screen.Summary,
    Screen.Budget
)
