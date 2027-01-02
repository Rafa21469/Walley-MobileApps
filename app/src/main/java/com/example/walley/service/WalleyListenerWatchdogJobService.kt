package com.example.walley.service

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.util.Log
import com.example.walley.util.NotificationPermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Penjaga ringan berbasis JobScheduler bawaan Android (tanpa polling terus-menerus dan tanpa
 * notifikasi foreground permanen) untuk memastikan WalleyNotificationListenerService selalu
 * tersambung kembali jika sempat dibekukan atau diputus oleh penghemat memori OEM (seperti One UI).
 *
 * Saat layanan sudah terhubung sehat, pemeriksaan selesai dalam hitungan milidetik (0% baterai).
 */
class WalleyListenerWatchdogJobService : JobService() {

    private var activeJob: Job? = null

    override fun onStartJob(params: JobParameters?): Boolean {
        val appContext = applicationContext
        NotificationPermissionHelper.ensureNotificationListenerComponentEnabled(appContext)

        if (!NotificationPermissionHelper.isNotificationAccessGranted(appContext)) {
            cancelAllWatchdogJobs(appContext)
            return false
        }

        // Jalur cepat (< 1 ms, nol akses disk/database/coroutine): jika token binder di
        // NotificationManagerService sudah hidup, langsung selesai tanpa kerja apa pun.
        if (WalleyNotificationListenerService.verifyLiveConnection()) {
            return false
        }

        activeJob = watchdogScope.launch {
            var shouldReschedule = false
            try {
                val healed = NotificationPermissionHelper.healNotificationListenerConnection(
                    context = appContext,
                    forceUserAction = false,
                    reason = "WatchdogJob#${params?.jobId}"
                )
                if (healed) {
                    WalleyNotificationListenerService.scanActiveNotificationsIfConnected(
                        reason = "WatchdogJob.healed",
                        force = true
                    )
                } else {
                    // Jika belum berhasil (misal RAM sedang penuh saat pengguna bermain gim dengan
                    // mode baterai Dioptimalkan), minta JobScheduler menjadwalkan ulang dengan
                    // exponential backoff bawaan OS tanpa menguras baterai.
                    shouldReschedule = true
                }
            } catch (e: Throwable) {
                Log.w(TAG, "Watchdog gagal menyambungkan ulang listener: ${e.message}")
                shouldReschedule = true
            } finally {
                if (params != null) {
                    jobFinished(params, shouldReschedule)
                }
            }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean {
        activeJob?.cancel()
        activeJob = null
        // Minta sistem menjadwalkan ulang jika dihentikan di tengah pemulihan.
        return true
    }

    companion object {
        private const val TAG = "WalleyWatchdogJob"
        private const val PERIODIC_JOB_ID = 7101
        private const val ONESHOT_JOB_ID = 7102
        private const val PERIODIC_INTERVAL_MS = 30 * 60 * 1000L
        private const val PERIODIC_FLEX_MS = 15 * 60 * 1000L

        private val watchdogScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

        /**
         * Memastikan job penjaga berkala (tiap 30 menit dengan jendela fleksibel 15 menit,
         * digabung dengan siklus pemeliharaan OS dan otomatis tidur saat Doze Mode / layar mati)
         * hanya terdaftar jika pengguna mengaktifkan izin Akses Notifikasi.
         */
        fun ensurePeriodicWatchdogScheduled(context: Context) {
            val appContext = context.applicationContext
            if (!NotificationPermissionHelper.isNotificationAccessGranted(appContext)) {
                cancelAllWatchdogJobs(appContext)
                return
            }
            val scheduler = appContext.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
                ?: return

            val alreadyScheduled = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                    scheduler.getPendingJob(PERIODIC_JOB_ID) != null
                } else {
                    scheduler.allPendingJobs.any { it.id == PERIODIC_JOB_ID }
                }
            }.getOrDefault(false)

            if (alreadyScheduled) return

            val component = ComponentName(appContext, WalleyListenerWatchdogJobService::class.java)
            val jobInfo = JobInfo.Builder(PERIODIC_JOB_ID, component)
                .setPeriodic(PERIODIC_INTERVAL_MS, PERIODIC_FLEX_MS)
                .setPersisted(true)
                .build()

            runCatching {
                scheduler.schedule(jobInfo)
            }.onFailure { error ->
                Log.w(TAG, "Gagal menjadwalkan periodic watchdog: ${error.message}")
            }
        }

        fun cancelAllWatchdogJobs(context: Context) {
            val scheduler = context.applicationContext
                .getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            runCatching { scheduler.cancelAll() }
        }

        /**
         * Menjadwalkan pemeriksaan pemulihan satu kali di system_server beberapa detik setelah
         * aplikasi ditutup dari Recent Apps (onTaskRemoved) atau saat koneksi terputus mendadak.
         */
        fun scheduleOneShotHeal(context: Context, delayMs: Long = 2_500L) {
            val appContext = context.applicationContext
            if (!NotificationPermissionHelper.isNotificationAccessGranted(appContext)) return
            val scheduler = appContext.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
                ?: return

            val component = ComponentName(appContext, WalleyListenerWatchdogJobService::class.java)
            val safeDelay = delayMs.coerceAtLeast(1_000L)
            val jobInfo = JobInfo.Builder(ONESHOT_JOB_ID, component)
                .setMinimumLatency(safeDelay)
                .setOverrideDeadline(safeDelay + 4_000L)
                .build()

            runCatching {
                scheduler.schedule(jobInfo)
            }.onFailure { error ->
                Log.w(TAG, "Gagal menjadwalkan one-shot heal: ${error.message}")
            }
        }
    }
}
