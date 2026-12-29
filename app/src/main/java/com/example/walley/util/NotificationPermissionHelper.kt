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
import androidx.core.content.ContextCompat
import com.example.walley.service.WalleyNotificationListenerService

object NotificationPermissionHelper {

    private const val AUTO_RECONNECT_COOLDOWN_MS = 15_000L

    @Volatile
    private var lastAutoReconnectAtMs: Long = 0L

    fun isNotificationAccessGranted(context: Context): Boolean {
        val packageName = context.packageName
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        return flat != null && flat.contains(packageName)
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
     * Memaksa sistem Android (khususnya perangkat seperti Samsung One UI) menyambungkan ulang
     * NotificationListenerService yang sempat terputus tanpa perlu restart HP, dengan me-refresh
     * status komponen service secara singkat lalu memanggil requestRebind.
     *
     * Tidak menjalankan proses latar belakang dan tidak mencabut izin akses notifikasi.
     */
    fun reconnectNotificationListener(context: Context, forceToggle: Boolean = false) {
        if (!isNotificationAccessGranted(context)) return
        if (!forceToggle && WalleyNotificationListenerService.isListenerConnected.value) return

        val now = System.currentTimeMillis()
        if (!forceToggle && now - lastAutoReconnectAtMs < AUTO_RECONNECT_COOLDOWN_MS) return
        lastAutoReconnectAtMs = now

        val appContext = context.applicationContext
        val pm = appContext.packageManager
        val componentName = ComponentName(appContext, WalleyNotificationListenerService::class.java)
        runCatching {
            try {
                pm.setComponentEnabledSetting(
                    componentName,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            } finally {
                pm.setComponentEnabledSetting(
                    componentName,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
            NotificationListenerService.requestRebind(componentName)
            Log.d("WalleyService", "Refresh komponen NotificationListenerService dijalankan (force=$forceToggle)")
        }.onFailure { error ->
            Log.w("WalleyService", "Gagal menyambungkan ulang NotificationListenerService: ${error.message}")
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
