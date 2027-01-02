package com.example.walley.util

import android.Manifest
import android.app.ActivityManager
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
import com.example.walley.service.ListenerRebindPokeReceiver
import com.example.walley.service.WalleyListenerWatchdogJobService
import com.example.walley.service.WalleyNotificationListenerService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

object NotificationPermissionHelper {

    private const val TAG = "WalleyService"
    private const val AUTO_POKE_COOLDOWN_MS = 25_000L

    private val healMutex = Mutex()
    private val helperScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _isHealing = MutableStateFlow(false)
    val isHealing: StateFlow<Boolean> = _isHealing.asStateFlow()

    @Volatile
    private var lastPackagePokeAtMs: Long = 0L

    fun isNotificationAccessGranted(context: Context): Boolean {
        val packageName = context.packageName
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        return ListenerAccess.isGranted(flat, packageName)
    }

    /**
     * Meminta sistem Android menyambungkan kembali NotificationListenerService secara ringan jika
     * izin akses notifikasi sudah diberikan namun koneksi binder belum aktif.
     */
    fun requestNotificationListenerRebind(context: Context) {
        ensureNotificationListenerComponentEnabled(context)
        if (!isNotificationAccessGranted(context)) return
        if (WalleyNotificationListenerService.verifyLiveConnection()) return
        runCatching {
            val componentName = ComponentName(context, WalleyNotificationListenerService::class.java)
            NotificationListenerService.requestRebind(componentName)
        }.onFailure { error ->
            Log.w(TAG, "Gagal meminta rebind NotificationListenerService: ${error.message}")
        }
    }

    /**
     * Memastikan komponen WalleyNotificationListenerService maupun komponen bantu tetap aktif
     * di PackageManager. WalleyNotificationListenerService sendiri TIDAK PERNAH dinonaktifkan
     * agar Android 14/15 tidak pernah menghapus atau mendesinkronisasi izin akses notifikasi.
     */
    fun ensureNotificationListenerComponentEnabled(context: Context) {
        val appContext = context.applicationContext
        val pm = appContext.packageManager
        val listenerComponent = ComponentName(appContext, WalleyNotificationListenerService::class.java)
        val pokeComponent = ComponentName(appContext, ListenerRebindPokeReceiver::class.java)
        runCatching {
            if (pm.getComponentEnabledSetting(listenerComponent) ==
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            ) {
                pm.setComponentEnabledSetting(
                    listenerComponent,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
            if (pm.getComponentEnabledSetting(pokeComponent) ==
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            ) {
                pm.setComponentEnabledSetting(
                    pokeComponent,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }
    }

    /**
     * Menjalankan pemeriksaan kesehatan koneksi secara non-blocking di latar belakang dan
     * menyambungkan ulang layanan bila terputus, lalu memindai notifikasi aktif di panel status.
     */
    fun launchBackgroundHealIfNeeded(context: Context, reason: String = "resume") {
        val appContext = context.applicationContext
        WalleyListenerWatchdogJobService.ensurePeriodicWatchdogScheduled(appContext)
        helperScope.launch {
            val connected = healNotificationListenerConnection(
                context = appContext,
                forceUserAction = false,
                reason = reason
            )
            if (connected) {
                WalleyNotificationListenerService.scanActiveNotificationsIfConnected(reason = reason)
            }
        }
    }

    /**
     * Menyambungkan ulang NotificationListenerService yang sempat terputus atau membeku (misalnya
     * pada Samsung One UI) secara bertahap dan aman bagi Android 14/15:
     *
     * 1. Validasi token binder nyata ke NotificationManagerService (membersihkan zombie bila ada).
     * 2. Jika ada instance lama/zombie (atau dipicu pengguna), panggil requestUnbind() resmi agar
     *    masuk ke mSnoozing AOSP lalu panggil requestRebind() sehingga benar-benar dieksekusi OS.
     * 3. Jika proses baru menyala dari mati total (requestRebind biasa menjadi no-op di AOSP),
     *    picu sinyal ACTION_PACKAGE_CHANGED lewat komponen pasif ListenerRebindPokeReceiver
     *    (DONT_KILL_APP) agar ManagedServices menjalankan rebindServices() tanpa pernah mematikan
     *    komponen WalleyNotificationListenerService itu sendiri.
     */
    suspend fun healNotificationListenerConnection(
        context: Context,
        forceUserAction: Boolean = false,
        reason: String = "auto"
    ): Boolean = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        ensureNotificationListenerComponentEnabled(appContext)
        if (!isNotificationAccessGranted(appContext)) {
            return@withContext false
        }
        if (!forceUserAction && WalleyNotificationListenerService.verifyLiveConnection()) {
            return@withContext true
        }

        healMutex.withLock {
            if (!isNotificationAccessGranted(appContext)) {
                return@withLock false
            }
            if (!forceUserAction && WalleyNotificationListenerService.verifyLiveConnection()) {
                return@withLock true
            }

            _isHealing.value = true
            try {
                val listenerComponent = ComponentName(appContext, WalleyNotificationListenerService::class.java)

                // Tahap 1: Lepas instance lama/zombie secara resmi (masuk mSnoozing) lalu requestRebind.
                val hadStaleInstances = WalleyNotificationListenerService.unbindAllInstancesForReset()
                if (hadStaleInstances) {
                    delay(250L)
                }
                runCatching { NotificationListenerService.requestRebind(listenerComponent) }
                if (waitUntilLiveConnected(timeoutMs = 850L)) {
                    Log.d(TAG, "Listener pulih lewat requestRebind tahap 1 ($reason)")
                    return@withLock true
                }

                // Tahap 2: Picu ManagedServices.onPackagesChanged -> rebindServices() lewat
                // komponen pasif ListenerRebindPokeReceiver tanpa menyentuh status komponen listener.
                val now = System.currentTimeMillis()
                if (!forceUserAction && now - lastPackagePokeAtMs < AUTO_POKE_COOLDOWN_MS) {
                    return@withLock WalleyNotificationListenerService.verifyLiveConnection()
                }
                lastPackagePokeAtMs = now

                val pm = appContext.packageManager
                val pokeComponent = ComponentName(appContext, ListenerRebindPokeReceiver::class.java)
                runCatching {
                    withContext(NonCancellable) {
                        try {
                            pm.setComponentEnabledSetting(
                                pokeComponent,
                                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                                PackageManager.DONT_KILL_APP
                            )
                            delay(350L)
                        } finally {
                            pm.setComponentEnabledSetting(
                                pokeComponent,
                                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                                PackageManager.DONT_KILL_APP
                            )
                        }
                    }
                    delay(250L)
                    ensureNotificationListenerComponentEnabled(appContext)
                    NotificationListenerService.requestRebind(listenerComponent)
                }.onFailure { error ->
                    Log.w(TAG, "Gagal memicu package rebind poke ($reason): ${error.message}")
                }

                val connected = waitUntilLiveConnected(timeoutMs = 2_200L)
                Log.d(TAG, "Hasil pemulihan listener tahap 2 ($reason, force=$forceUserAction): connected=$connected")
                connected
            } finally {
                _isHealing.value = false
            }
        }
    }

    private suspend fun waitUntilLiveConnected(timeoutMs: Long): Boolean {
        val stepMs = 150L
        var waited = 0L
        while (waited < timeoutMs) {
            if (WalleyNotificationListenerService.verifyLiveConnection()) {
                return true
            }
            delay(stepMs)
            waited += stepMs
        }
        return WalleyNotificationListenerService.verifyLiveConnection()
    }

    /**
     * True jika Walley sudah dibebaskan dari optimasi/penghemat baterai Android.
     */
    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        val powerManager = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return powerManager.isIgnoringBatteryOptimizations(context.packageName)
    }

    /**
     * True hanya jika pengguna/sistem secara eksplisit memasukkan Walley ke mode "Dibatasi"
     * (Restricted / Deep Sleep pada Android 9+) yang memblokir pekerjaan latar belakang.
     * Mode standar "Dioptimalkan" (default Android) akan mengembalikan false.
     */
    fun isBackgroundStrictlyRestricted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return false
        return runCatching { activityManager.isBackgroundRestricted }.getOrDefault(false)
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
     * Berbeda dengan akses membaca notifikasi di atas.
     */
    fun needsPostNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
    }

    /**
     * Membuka halaman Akses Notifikasi khusus Walley pada Android 11+ (agar pengguna langsung
     * melihat sakelar dan filter kategori notifikasi Walley tanpa mencari di daftar panjang),
     * dengan fallback otomatis ke daftar Akses Notifikasi umum bila perangkat tidak mendukungnya.
     */
    fun openNotificationAccessSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val component = ComponentName(context, WalleyNotificationListenerService::class.java)
            val detailIntent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).apply {
                putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component.flattenToString())
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (runCatching { context.startActivity(detailIntent) }.isSuccess) {
                return
            }
        }
        val listIntent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(listIntent) }
    }
}
