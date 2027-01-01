package com.example.walley.util

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.core.content.ContextCompat
import com.example.walley.service.WalleyNotificationListenerService

object NotificationPermissionHelper {

    fun isNotificationAccessGranted(context: Context): Boolean {
        val packageName = context.packageName
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        return ListenerAccess.isGranted(flat, packageName)
    }

    /**
     * Meminta sistem Android menyambungkan kembali NotificationListenerService jika izin
     * akses notifikasi sudah diberikan namun layanan belum terhubung.
     */
    fun requestNotificationListenerRebind(context: Context) {
        if (!isNotificationAccessGranted(context)) return
        if (WalleyNotificationListenerService.isListenerConnected.value) return
        runCatching {
            val componentName = ComponentName(context, WalleyNotificationListenerService::class.java)
            NotificationListenerService.requestRebind(componentName)
        }.onFailure { error ->
            Log.w("WalleyService", "Gagal meminta rebind NotificationListenerService: ${error.message}")
        }
    }

    /**
     * Memastikan komponen WalleyNotificationListenerService tetap aktif di PackageManager.
     */
    fun ensureNotificationListenerComponentEnabled(context: Context) {
        val appContext = context.applicationContext
        val pm = appContext.packageManager
        val componentName = ComponentName(appContext, WalleyNotificationListenerService::class.java)
        runCatching {
            val state = pm.getComponentEnabledSetting(componentName)
            if (state == PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                pm.setComponentEnabledSetting(
                    componentName,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }

    /**
     * True jika Walley sudah dibebaskan dari optimasi/penghemat baterai Android.
     */
    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    /**
     * Intent pop-up resmi 1-klik Android untuk membebaskan Walley dari penghemat baterai.
     */
    fun buildRequestIgnoreBatteryOptimizationsIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.fromParts("package", context.packageName, null)
        )

    /**
     * Mengubah status pembatasan baterai secara bebas oleh pengguna:
     * - Jika sedang dibatasi/dioptimalkan (OFF): memunculkan pop-up sistem 1-klik langsung di layar.
     * - Jika sudah tidak dibatasi (ON): membuka Info Aplikasi agar pengguna bebas mengembalikannya
     *   ke mode Dioptimalkan kapan saja.
     */
    fun toggleBatteryOptimization(
        context: Context,
        launcher: ActivityResultLauncher<Intent>? = null
    ) {
        if (isIgnoringBatteryOptimizations(context)) {
            openBatteryOptimizationSettings(context)
            return
        }
        val requestIntent = buildRequestIgnoreBatteryOptimizationsIntent(context)
        val launched = runCatching {
            if (launcher != null) {
                launcher.launch(requestIntent)
            } else {
                requestIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(requestIntent)
            }
        }.isSuccess
        if (!launched) {
            openBatteryOptimizationSettings(context)
        }
    }

    /**
     * Membuka halaman Info Aplikasi Walley (Baterai -> Dioptimalkan / Tidak dibatasi).
     */
    fun openBatteryOptimizationSettings(context: Context) {
        val appDetailsIntent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null)
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(appDetailsIntent)
        }.onFailure {
            val fallbackIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(fallbackIntent) }
        }
    }

    /**
     * True jika Walley perlu meminta izin menampilkan notifikasi (Android 13+ dan belum diberikan).
     * Berbeda dengan akses *membaca* notifikasi di atas.
     */
    fun needsPostNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
    }

    fun openNotificationAccessSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
