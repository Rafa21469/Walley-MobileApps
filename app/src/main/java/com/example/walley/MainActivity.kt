package com.example.walley

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.example.walley.notification.BudgetNotifier
import com.example.walley.service.WalleyNotificationListenerService
import com.example.walley.ui.navigation.WalleyMainApp
import com.example.walley.ui.screens.splash.SplashScreen
import com.example.walley.ui.screens.transactions.TransactionsViewModel
import com.example.walley.ui.theme.WalleyTheme
import com.example.walley.util.NotificationPermissionHelper
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    // Instance yang sama dengan viewModel() di WalleyMainApp (scope Activity, key bawaan).
    private val transactionsViewModel: TransactionsViewModel by viewModels()
    private var reconnectCheckJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationPermissionHelper.ensureNotificationListenerComponentEnabled(this)
        createNotificationChannel()
        setContent {
            WalleyTheme {
                // Saveable agar splash tidak muncul lagi saat layar diputar.
                var showSplash by rememberSaveable { mutableStateOf(true) }
                LaunchedEffect(Unit) {
                    delay(1200)
                    showSplash = false
                }
                Crossfade(targetState = showSplash, label = "splash") { splash ->
                    if (splash) SplashScreen() else WalleyMainApp()
                }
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
        // Tunggu sebentar agar binding normal selesai; jika masih terputus padahal izin aktif,
        // refresh komponen service sekali supaya pulih tanpa perlu restart HP.
        reconnectCheckJob?.cancel()
        reconnectCheckJob = lifecycleScope.launch {
            delay(1500)
            if (NotificationPermissionHelper.isNotificationAccessGranted(this@MainActivity) &&
                !WalleyNotificationListenerService.isListenerConnected.value
            ) {
                NotificationPermissionHelper.reconnectNotificationListener(this@MainActivity)
            }
        }
    }

    override fun onPause() {
        reconnectCheckJob?.cancel()
        super.onPause()
    }

    private fun createNotificationChannel() {
        // Definisi channel (id, nama, deskripsi) sama seperti sebelumnya, kini disatukan di BudgetNotifier.
        BudgetNotifier.ensureChannel(this)
    }
}
