package com.example.walley.data.local

import android.content.Context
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

    companion object {
        private const val PREFS_NAME = "walley_app_prefs"
        private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"
        private const val KEY_STORAGE_MODE = "storage_mode"
        private const val KEY_LAST_SYNC_TIMESTAMP = "last_sync_timestamp"
        private const val KEY_LAST_ACCOUNT_UID = "last_account_uid"
    }
}
