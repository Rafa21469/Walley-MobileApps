package com.example.walley

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.walley.notification.BudgetNotifier
import com.example.walley.service.WalleyListenerWatchdogJobService
import com.example.walley.ui.navigation.WalleyMainApp
import com.example.walley.ui.screens.splash.SplashScreen
import com.example.walley.ui.screens.transactions.TransactionsViewModel
import com.example.walley.ui.theme.WalleyTheme
import com.example.walley.util.NotificationPermissionHelper

class MainActivity : ComponentActivity() {

    // Instance yang sama dengan viewModel() di WalleyMainApp (scope Activity, key bawaan).
    private val transactionsViewModel: TransactionsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationPermissionHelper.ensureNotificationListenerComponentEnabled(this)
        WalleyListenerWatchdogJobService.ensurePeriodicWatchdogScheduled(this)
        createNotificationChannel()
        setContent {
            WalleyTheme {
                // Saveable agar splash tidak muncul lagi saat layar diputar.
                var showSplash by rememberSaveable { mutableStateOf(true) }
                Crossfade(targetState = showSplash, label = "splash") { splash ->
                    if (splash) SplashScreen(onFinished = { showSplash = false }) else WalleyMainApp()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Jika aplikasi kembali aktif setelah melewati tengah malam, label
        // "Hari ini"/"Kemarin" dihitung ulang. Hari yang sama tidak memicu apa pun.
        transactionsViewModel.refreshDayLabels()
        // Validasi kesehatan binder NotificationListenerService ke sistem, pulihkan otomatis
        // bila sempat dibekukan/diputus OEM, lalu pindai notifikasi aktif di panel status.
        NotificationPermissionHelper.launchBackgroundHealIfNeeded(
            context = this,
            reason = "MainActivity.onResume"
        )
    }

    private fun createNotificationChannel() {
        // Definisi channel (id, nama, deskripsi) sama seperti sebelumnya, kini disatukan di BudgetNotifier.
        BudgetNotifier.ensureChannel(this)
    }
}
