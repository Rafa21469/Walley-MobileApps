package com.example.walley.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.walley.util.NotificationPermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Memulihkan ikatan NotificationListenerService secara otomatis setelah HP dinyalakan ulang
 * (BOOT_COMPLETED) atau setelah APK Walley diperbarui/di-install ulang (MY_PACKAGE_REPLACED).
 */
class WalleyBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val appContext = context.applicationContext
        NotificationPermissionHelper.ensureNotificationListenerComponentEnabled(appContext)
        WalleyListenerWatchdogJobService.ensurePeriodicWatchdogScheduled(appContext)

        if (!NotificationPermissionHelper.isNotificationAccessGranted(appContext)) {
            return
        }

        val pendingResult = goAsync()
        receiverScope.launch {
            try {
                // Beri jeda singkat agar NotificationManagerService selesai memetakan paket.
                delay(1_500L)
                val connected = NotificationPermissionHelper.healNotificationListenerConnection(
                    context = appContext,
                    forceUserAction = false,
                    reason = "boot_or_update:$action"
                )
                if (connected) {
                    WalleyNotificationListenerService.scanActiveNotificationsIfConnected(
                        reason = "WalleyBootReceiver:$action",
                        force = true
                    )
                } else {
                    // Jadwalkan pemeriksaan ulang beberapa detik kemudian jika sistem baru menyala.
                    WalleyListenerWatchdogJobService.scheduleOneShotHeal(appContext, delayMs = 5_000L)
                }
            } catch (e: Throwable) {
                Log.w(TAG, "Gagal memulihkan listener saat $action: ${e.message}")
            } finally {
                runCatching { pendingResult.finish() }
            }
        }
    }

    companion object {
        private const val TAG = "WalleyBootReceiver"
        private val receiverScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    }
}
