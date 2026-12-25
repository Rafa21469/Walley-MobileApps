package com.example.walley.notification

import android.content.Context
import android.util.Log
import com.example.walley.data.local.AppPreferences
import com.example.walley.data.local.WalleySQLiteHelper
import com.example.walley.data.repository.BudgetRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Menghubungkan transaksi, batas anggaran yang disimpan pengguna (BudgetRepository),
 * evaluator, anti-spam, dan notifier. Dipanggil setelah transaksi pengeluaran tersimpan.
 */
class BudgetAlertManager private constructor(context: Context) {

    private val appContext = context.applicationContext
    private val sqliteHelper = WalleySQLiteHelper.getInstance(appContext)
    private val budgetRepository = BudgetRepository.getInstance(appContext)
    private val prefs = AppPreferences(appContext)
    private val notifier = BudgetNotifier(appContext)
    private val mutex = Mutex()

    /** Tidak pernah melempar error: kegagalan hanya dicatat agar penyimpanan transaksi tidak terganggu. */
    suspend fun checkAndNotify() = withContext(Dispatchers.IO) {
        // Mutex: dua transaksi beruntun tidak boleh mengirim peringatan yang sama dua kali.
        mutex.withLock {
            try {
                // Tanpa izin, jangan tandai apa pun sebagai terkirim supaya peringatan
                // tetap bisa muncul setelah pengguna memberi izin.
                if (!notifier.canPostNotifications()) return@withLock

                val now = System.currentTimeMillis()
                val monthKey = BudgetAlertEvaluator.monthKey(now)
                val limits = budgetRepository.budgetLimits.value
                val expenseByCategory = BudgetAlertEvaluator.currentMonthExpenseByCategory(
                    sqliteHelper.getAllTransactionsSnapshot().filter { !it.needsReview },
                    now
                )

                val alerts = BudgetAlertEvaluator.evaluate(
                    expenseByCategory = expenseByCategory,
                    // Hanya batas yang sudah disimpan pengguna; batas 0 tidak memicu peringatan.
                    monthlyLimit = limits.monthlyLimit ?: 0.0,
                    categoryLimits = limits.configuredCategories(),
                    monthKey = monthKey,
                    alreadySentKeys = prefs.getSentBudgetAlertKeys()
                )

                alerts.forEach { alert ->
                    notifier.notify(alert)
                    prefs.markBudgetAlertsSent(monthKey, BudgetAlertEvaluator.keysToMarkSent(monthKey, alert))
                    Log.d(TAG, "Peringatan anggaran dikirim: ${alert.scope} ${alert.level} (${alert.usedPercent}%)")
                }
            } catch (e: Throwable) {
                Log.e(TAG, "Gagal memeriksa peringatan anggaran: ${e.message}", e)
            }
        }
    }

    companion object {
        private const val TAG = "BudgetAlertManager"

        @Volatile
        private var INSTANCE: BudgetAlertManager? = null

        fun getInstance(context: Context): BudgetAlertManager {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: BudgetAlertManager(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
