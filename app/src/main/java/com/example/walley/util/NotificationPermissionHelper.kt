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
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.walley.service.WalleyNotificationListenerService

object NotificationPermissionHelper {

    fun isNotificationAccessGranted(context: Context): Boolean {
        // Nama paket dicocokkan utuh; "com.example.walleyapp" bukan izin untuk "com.example.walley".
        return context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)
    }

    /**
     * Meminta sistem Android menyambungkan kembali NotificationListenerService jika izin
     * akses notifikasi sudah diberikan namun layanan sempat terputus di latar belakang.
     */
    fun requestNotificationListenerRebind(context: Context) {
        if (!isNotificationAccessGranted(context)) return
        runCatching {
            val componentName = ComponentName(context, WalleyNotificationListenerService::class.java)
            NotificationListenerService.requestRebind(componentName)
        }.onFailure { error ->
            Log.w("WalleyService", "Gagal meminta rebind NotificationListenerService: ${error.message}")
        }
    }

    /**
     * Memaksa Android menyambungkan ulang layanan dengan mematikan lalu menyalakan komponennya. Dipakai jika
     * [requestNotificationListenerRebind] tidak mempan, misalnya setelah Walley dimatikan oleh HyperOS.
     */
    fun restartNotificationListener(context: Context) {
        if (!isNotificationAccessGranted(context)) return
        runCatching {
            val component = ComponentName(context, WalleyNotificationListenerService::class.java)
            context.packageManager.setComponentEnabledSetting(
                component, PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP
            )
            context.packageManager.setComponentEnabledSetting(
                component, PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP
            )
            Log.d("WalleyService", "NotificationListenerService dinyalakan ulang")
        }.onFailure { error ->
            Log.w("WalleyService", "Gagal menyalakan ulang NotificationListenerService: ${error.message}")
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
     * Membuka halaman Info Aplikasi Walley (Baterai -> Tidak dibatasi) tanpa memerlukan
     * izin sensitif REQUEST_IGNORE_BATTERY_OPTIMIZATIONS.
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
