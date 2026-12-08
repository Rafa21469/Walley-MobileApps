package com.example.walley.data.local

import android.content.Context
import com.example.walley.model.BudgetLimits
import com.example.walley.model.StorageMode

class AppPreferences(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun hasCompletedOnboarding(): Boolean =
        prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)

    fun setOnboardingCompleted(completed: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDING_COMPLETED, completed).apply()
    }

    fun getStorageMode(): StorageMode {
        val raw = prefs.getString(KEY_STORAGE_MODE, StorageMode.LOCAL.name)
        return runCatching { StorageMode.valueOf(raw ?: StorageMode.LOCAL.name) }
            .getOrDefault(StorageMode.LOCAL)
    }

    fun setStorageMode(mode: StorageMode) {
        prefs.edit().putString(KEY_STORAGE_MODE, mode.name).apply()
    }

    fun getLastSyncTimestamp(): Long =
        prefs.getLong(KEY_LAST_SYNC_TIMESTAMP, 0L)

    fun setLastSyncTimestamp(timestamp: Long) {
        prefs.edit().putLong(KEY_LAST_SYNC_TIMESTAMP, timestamp).apply()
    }

    /** Batas anggaran yang diatur pengguna (disimpan sebagai rupiah bulat). */
    fun getBudgetLimits(): BudgetLimits {
        val monthly = if (prefs.contains(KEY_BUDGET_MONTHLY)) {
            prefs.getLong(KEY_BUDGET_MONTHLY, 0L).toDouble()
        } else {
            null
        }
        val categories = prefs.all
            .filterKeys { it.startsWith(KEY_BUDGET_CATEGORY_PREFIX) }
            .mapNotNull { (key, value) ->
                val amount = (value as? Long) ?: return@mapNotNull null
                val name = key.removePrefix(KEY_BUDGET_CATEGORY_PREFIX)
                if (name.trim().equals("Makan & Minum", ignoreCase = true)) return@mapNotNull null
                name to amount.toDouble()
            }
            .toMap()
        return BudgetLimits(monthlyLimit = monthly, categoryLimits = categories)
    }

    /** Menyimpan hanya nilai yang diberikan; nilai lain yang sudah tersimpan tetap dipertahankan. */
    fun saveBudgetLimits(monthlyLimit: Double?, categoryLimits: Map<String, Double>) {
        val editor = prefs.edit()
        monthlyLimit?.let { editor.putLong(KEY_BUDGET_MONTHLY, it.toLong()) }
        categoryLimits.forEach { (name, amount) ->
            editor.putLong(KEY_BUDGET_CATEGORY_PREFIX + name, amount.toLong())
        }
        editor.apply()
    }

    fun getLastAccountUid(): String? =
        prefs.getString(KEY_LAST_ACCOUNT_UID, null)?.takeIf { it.isNotBlank() }

    fun setLastAccountUid(uid: String?) {
        val editor = prefs.edit()
        if (uid.isNullOrBlank()) {
            editor.remove(KEY_LAST_ACCOUNT_UID)
        } else {
            editor.putString(KEY_LAST_ACCOUNT_UID, uid)
        }
        editor.apply()
    }

    /** Kunci peringatan anggaran yang sudah terkirim (format "yyyy-MM|cakupan|level"). */
    fun getSentBudgetAlertKeys(): Set<String> =
        prefs.getStringSet(KEY_BUDGET_ALERTS_SENT, emptySet())?.toSet() ?: emptySet()

    /** Menambah kunci terkirim; kunci dari bulan lain dibuang supaya data tidak terus bertambah. */
    fun markBudgetAlertsSent(monthKey: String, keys: Set<String>) {
        val kept = getSentBudgetAlertKeys().filter { it.startsWith("$monthKey|") }.toSet()
        prefs.edit().putStringSet(KEY_BUDGET_ALERTS_SENT, kept + keys).apply()
    }
    companion object {
        private const val KEY_BUDGET_ALERTS_SENT = "budget_alerts_sent"
        private const val KEY_BUDGET_MONTHLY = "budget_limit_monthly"
        private const val KEY_BUDGET_CATEGORY_PREFIX = "budget_limit_category_"
        private const val PREFS_NAME = "walley_app_prefs"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        private const val KEY_STORAGE_MODE = "storage_mode"
        private const val KEY_LAST_SYNC_TIMESTAMP = "last_sync_timestamp"
        private const val KEY_LAST_ACCOUNT_UID = "last_account_uid"
    }
}
