package com.example.walley.data.local

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import com.example.walley.model.BudgetLimits
import com.example.walley.model.CustomCategory
import com.example.walley.model.CustomCategoryRules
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

    /** Pilihan mode gelap dari sakelar di menu samping; null berarti ikut setelan tema HP. */
    fun getDarkModePreference(): Boolean? =
        if (prefs.contains(KEY_DARK_MODE)) prefs.getBoolean(KEY_DARK_MODE, false) else null

    fun setDarkModePreference(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_MODE, enabled).apply()
    }

    /** Pilihan tombol mata: nominal di layar disamarkan. */
    fun areAmountsHidden(): Boolean = prefs.getBoolean(KEY_AMOUNTS_HIDDEN, false)

    fun setAmountsHidden(hidden: Boolean) {
        prefs.edit().putBoolean(KEY_AMOUNTS_HIDDEN, hidden).apply()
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
        return BudgetLimits(monthlyLimit = monthly, categoryLimits = categories, monthlyHistory = getBudgetMonthlyHistory())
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

    /**
     * Mengganti seluruh batas anggaran dengan [limits] (dipakai saat batas diambil dari cloud).
     * Batas yang tidak ada di [limits] dihapus; riwayat peringatan anggaran tidak disentuh.
     */
    fun replaceBudgetLimits(limits: BudgetLimits) {
        val editor = prefs.edit()
        editor.remove(KEY_BUDGET_MONTHLY)
        prefs.all.keys
            .filter { it.startsWith(KEY_BUDGET_CATEGORY_PREFIX) }
            .forEach { editor.remove(it) }
        limits.monthlyLimit?.let { editor.putLong(KEY_BUDGET_MONTHLY, it.toLong()) }
        limits.categoryLimits.forEach { (name, amount) ->
            editor.putLong(KEY_BUDGET_CATEGORY_PREFIX + name, amount.toLong())
        }
        if (limits.monthlyHistory.isEmpty()) {
            editor.remove(KEY_BUDGET_MONTHLY_HISTORY)
        } else {
            editor.putString(KEY_BUDGET_MONTHLY_HISTORY, monthlyHistoryToJson(limits.monthlyHistory))
        }
        editor.apply()
    }

    /** Riwayat batas bulanan ("yyyy-MM" ke rupiah). Data rusak dianggap kosong. */
    fun getBudgetMonthlyHistory(): Map<String, Double> {
        val raw = prefs.getString(KEY_BUDGET_MONTHLY_HISTORY, null) ?: return emptyMap()
        return runCatching { monthlyHistoryFromJson(raw) }.getOrDefault(emptyMap())
    }

    fun setBudgetMonthlyHistory(history: Map<String, Double>) {
        prefs.edit().putString(KEY_BUDGET_MONTHLY_HISTORY, monthlyHistoryToJson(history)).apply()
    }

    /**
     * Pemilik batas anggaran yang tersimpan: uid Google, atau [LOCAL_BUDGET_OWNER] untuk mode lokal.
     * Disimpan terpisah dari lastAccountUid karena logout tidak menghapus batas anggaran.
     */
    fun getBudgetOwner(): String? =
        prefs.getString(KEY_BUDGET_OWNER, null)?.takeIf { it.isNotBlank() }

    fun setBudgetOwner(owner: String) {
        prefs.edit().putString(KEY_BUDGET_OWNER, owner).apply()
    }

    /** Menghapus batas anggaran dan riwayat peringatan anggaran saja; pengaturan lain tetap. */
    fun clearBudgetData() {
        val editor = prefs.edit()
        editor.remove(KEY_BUDGET_MONTHLY)
        prefs.all.keys
            .filter { it.startsWith(KEY_BUDGET_CATEGORY_PREFIX) }
            .forEach { editor.remove(it) }
        editor.remove(KEY_BUDGET_ALERTS_SENT)
        editor.remove(KEY_BUDGET_MONTHLY_HISTORY)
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

    /** Kategori kustom milik pengguna, disimpan sebagai JSON. Data rusak dianggap kosong. */
    fun getCustomCategories(): List<CustomCategory> {
        val raw = prefs.getString(KEY_CUSTOM_CATEGORIES, null) ?: return emptyList()
        return runCatching { customCategoriesFromJson(raw) }.getOrDefault(emptyList())
    }

    fun setCustomCategories(categories: List<CustomCategory>) {
        prefs.edit().putString(KEY_CUSTOM_CATEGORIES, customCategoriesToJson(categories)).apply()
    }

    /** Pemilik kategori kustom: uid Google atau [LOCAL_BUDGET_OWNER] (aturan sama dengan batas anggaran). */
    fun getCustomCategoriesOwner(): String? =
        prefs.getString(KEY_CUSTOM_CATEGORIES_OWNER, null)?.takeIf { it.isNotBlank() }

    fun setCustomCategoriesOwner(owner: String) {
        prefs.edit().putString(KEY_CUSTOM_CATEGORIES_OWNER, owner).apply()
    }

    companion object {
        /** Penanda pemilik batas anggaran untuk mode lokal (tanpa akun Google). */
        const val LOCAL_BUDGET_OWNER = "local"

        private const val KEY_BUDGET_OWNER = "budget_owner"
        private const val KEY_BUDGET_ALERTS_SENT = "budget_alerts_sent"
        private const val KEY_BUDGET_MONTHLY = "budget_limit_monthly"
        private const val KEY_BUDGET_CATEGORY_PREFIX = "budget_limit_category_"
        private const val KEY_BUDGET_MONTHLY_HISTORY = "budget_monthly_history"
        private const val PREFS_NAME = "walley_app_prefs"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        private const val KEY_STORAGE_MODE = "storage_mode"
        private const val KEY_LAST_SYNC_TIMESTAMP = "last_sync_timestamp"
        private const val KEY_LAST_ACCOUNT_UID = "last_account_uid"
        private const val KEY_DARK_MODE = "dark_mode"
        private const val KEY_AMOUNTS_HIDDEN = "amounts_hidden"
        private const val KEY_CUSTOM_CATEGORIES = "custom_categories"
        private const val KEY_CUSTOM_CATEGORIES_OWNER = "custom_categories_owner"

        fun customCategoriesToJson(categories: List<CustomCategory>): String {
            val array = JSONArray()
            categories.forEach { c ->
                array.put(JSONObject().put("id", c.id).put("name", c.name).put("icon", c.iconKey))
            }
            return array.toString()
        }

        fun customCategoriesFromJson(raw: String): List<CustomCategory> {
            val array = JSONArray(raw)
            return (0 until array.length()).mapNotNull { i ->
                val o = array.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val name = o.optString("name").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                CustomCategory(id = id, name = name, iconKey = o.optString("icon", CustomCategoryRules.DEFAULT_ICON))
            }
        }

        fun monthlyHistoryToJson(history: Map<String, Double>): String {
            val o = JSONObject()
            history.forEach { (month, amount) -> o.put(month, amount.toLong()) }
            return o.toString()
        }

        fun monthlyHistoryFromJson(raw: String): Map<String, Double> {
            val o = JSONObject(raw)
            return o.keys().asSequence()
                .mapNotNull { key -> o.optLong(key, -1L).takeIf { it >= 0L }?.let { key to it.toDouble() } }
                .toMap()
        }
    }
}
