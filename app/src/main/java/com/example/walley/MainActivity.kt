package com.example.walley

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.walley.notification.BudgetNotifier
import com.example.walley.ui.navigation.WalleyMainApp
import com.example.walley.ui.screens.transactions.TransactionsViewModel
import com.example.walley.ui.theme.WalleyTheme
import com.example.walley.util.NotificationPermissionHelper

class MainActivity : ComponentActivity() {

    // Instance yang sama dengan viewModel() di WalleyMainApp (scope Activity, key bawaan).
    private val transactionsViewModel: TransactionsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        createNotificationChannel()
        setContent {
            WalleyTheme {
                WalleyMainApp()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Jika aplikasi kembali aktif setelah melewati tengah malam, label
        // "Hari ini"/"Kemarin" dihitung ulang. Hari yang sama tidak memicu apa pun.
        transactionsViewModel.refreshDayLabels()
        // Pastikan NotificationListenerService terikat kembali jika sempat terputus oleh sistem.
        NotificationPermissionHelper.requestNotificationListenerRebind(this)
    }

    private fun createNotificationChannel() {
        // Definisi channel (id, nama, deskripsi) sama seperti sebelumnya, kini disatukan di BudgetNotifier.
        BudgetNotifier.ensureChannel(this)
    }
}
