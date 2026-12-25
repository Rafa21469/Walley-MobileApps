package com.example.walley.notification

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.walley.R
import com.example.walley.ui.screens.transactions.formatRupiah
import kotlin.math.abs

/**
 * Mengirim notifikasi peringatan anggaran lewat channel "walley_channel".
 * Aman dipanggil dari background: jika izin notifikasi tidak ada, tidak melakukan apa-apa.
 */
class BudgetNotifier(context: Context) {

    private val appContext = context.applicationContext

    /** True jika aplikasi boleh menampilkan notifikasi (izin Android 13+ dan setelan pengguna). */
    fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(appContext).areNotificationsEnabled()
    }

    fun notify(alert: BudgetAlert) {
        if (!canPostNotifications()) return
        ensureChannel(appContext)

        val label = alert.categoryName?.let { "Anggaran $it" } ?: "Anggaran bulanan"
        val title = when (alert.level) {
            BudgetAlertLevel.WARNING -> "$label hampir habis"
            BudgetAlertLevel.EXCEEDED -> "$label terlampaui"
        }
        val text = "Terpakai ${alert.usedPercent}% (${formatRupiah(alert.spent)} dari ${formatRupiah(alert.limit)}) bulan ini."

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_walley)
            .setColor(ACCENT_COLOR)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .build()

        try {
            // ID tetap per cakupan: peringatan 100% menggantikan peringatan 80% kategori yang sama.
            NotificationManagerCompat.from(appContext).notify(notificationIdFor(alert.scope), notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "Izin notifikasi dicabut saat mengirim: ${e.message}")
        }
    }

    /**
     * Mengirim notifikasi pengingat ketika ada transaksi otomatis berstatus "Perlu ditinjau"
     * (dugaan top up pindah kantong atau email/notifikasi bank yang nominalnya terpotong).
     */
    fun notifyNeedsReview(
        merchant: String,
        sourceName: String,
        amount: Double,
        reasonNote: String? = null
    ) {
        if (!canPostNotifications()) return
        ensureChannel(appContext)

        val title = "Transaksi perlu ditinjau"
        val text = when {
            !reasonNote.isNullOrBlank() -> "$merchant ($sourceName): $reasonNote"
            amount > 0.0 -> "$merchant sebesar ${formatRupiah(amount)} dari $sourceName menunggu konfirmasi sebelum masuk total."
            else -> "$merchant dari $sourceName belum terbaca nominalnya. Ketuk untuk meninjau."
        }

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_walley)
            .setColor(ACCENT_COLOR)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .build()

        try {
            // ID tetap agar notifikasi tidak menumpuk (anti-spam).
            NotificationManagerCompat.from(appContext).notify(REVIEW_NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "Izin notifikasi dicabut saat mengirim pengingat tinjau: ${e.message}")
        }
    }

    private fun openAppIntent(): PendingIntent? {
        val launchIntent = appContext.packageManager.getLaunchIntentForPackage(appContext.packageName)
            ?: return null
        return PendingIntent.getActivity(
            appContext,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun notificationIdFor(scope: String): Int = NOTIFICATION_ID_BASE + abs(scope.hashCode() % 1000)

    companion object {
        private const val TAG = "BudgetNotifier"
        const val CHANNEL_ID = "walley_channel"
        private const val CHANNEL_NAME = "Peringatan Anggaran Walley"
        private const val CHANNEL_DESCRIPTION = "Notifikasi peringatan batas anggaran dan konfirmasi transaksi"
        private const val NOTIFICATION_ID_BASE = 4000
        private const val REVIEW_NOTIFICATION_ID = 5001
        private const val ACCENT_COLOR = 0xFF0B192C.toInt() // WalleyDarkNavy

        /** Membuat channel notifikasi Walley (aman dipanggil berkali-kali). */
        fun ensureChannel(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = CHANNEL_DESCRIPTION
            }
            manager.createNotificationChannel(channel)
        }
    }
}
