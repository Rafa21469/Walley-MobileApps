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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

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
     * Memastikan komponen WalleyNotificationListenerService tidak pernah tertinggal dalam
     * status nonaktif jika aplikasi sempat berhenti mendadak saat refresh komponen.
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
     * Menyambungkan ulang NotificationListenerService yang sempat terputus di perangkat seperti
     * Samsung One UI tanpa perlu restart HP.
     *
     * Mencoba requestRebind terlebih dahulu, lalu bila belum terhubung melakukan toggle komponen
     * DISABLED -> jeda singkat -> ENABLED di dalam NonCancellable (dijamin kembali aktif),
     * lalu menunggu konfirmasi onListenerConnected hingga ~2 detik.
     *
     * @return true jika layanan sudah terhubung setelah upaya ini, false jika sistem masih belum menyambungkan.
     */
    suspend fun reconnectNotificationListener(
        context: Context,
        forceToggle: Boolean = false
    ): Boolean = withContext(Dispatchers.IO) {
        if (!isNotificationAccessGranted(context)) return@withContext false
        if (!forceToggle && WalleyNotificationListenerService.isListenerConnected.value) return@withContext true

        val now = System.currentTimeMillis()
        if (!forceToggle && now - lastAutoReconnectAtMs < AUTO_RECONNECT_COOLDOWN_MS) {
            return@withContext WalleyNotificationListenerService.isListenerConnected.value
        }
        lastAutoReconnectAtMs = now

        val appContext = context.applicationContext
        val pm = appContext.packageManager
        val componentName = ComponentName(appContext, WalleyNotificationListenerService::class.java)

        // Langkah 1: coba requestRebind ringan dulu.
        runCatching { NotificationListenerService.requestRebind(componentName) }
        if (waitUntilConnected(timeoutMs = 600L)) return@withContext true

        // Langkah 2: refresh komponen dengan jeda agar PackageManager & NotificationManagerService
        // sempat memproses perubahan status, selalu dikembalikan ke ENABLED lewat NonCancellable.
        runCatching {
            withContext(NonCancellable) {
                try {
                    pm.setComponentEnabledSetting(
                        componentName,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                    delay(300L)
                } finally {
                    pm.setComponentEnabledSetting(
                        componentName,
                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }
            delay(250L)
            NotificationListenerService.requestRebind(componentName)
            Log.d("WalleyService", "Refresh komponen NotificationListenerService dijalankan (force=$forceToggle)")
        }.onFailure { error ->
            Log.w("WalleyService", "Gagal menyambungkan ulang NotificationListenerService: ${error.message}")
        }

        waitUntilConnected(timeoutMs = 2_000L)
    }

    private suspend fun waitUntilConnected(timeoutMs: Long): Boolean {
        val stepMs = 150L
        var waited = 0L
        while (waited < timeoutMs) {
            if (WalleyNotificationListenerService.isListenerConnected.value) return true
            delay(stepMs)
            waited += stepMs
        }
        return WalleyNotificationListenerService.isListenerConnected.value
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
