package com.example.walley.data.repository

import android.content.Context
import com.example.walley.data.local.WalleySQLiteHelper
import com.example.walley.data.local.entity.AppSourceEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

class AppSourceRepository(context: Context) {
    private val helper = WalleySQLiteHelper.getInstance(context)

    val allAppSources: StateFlow<List<AppSourceEntity>> = helper.appSourcesFlow

    suspend fun ensureLoaded() = withContext(Dispatchers.IO) {
        helper.ensureLoaded()
    }

    suspend fun updateSourceStatus(packageName: String, isEnabled: Boolean) = withContext(Dispatchers.IO) {
        helper.updateSourceStatus(packageName, isEnabled)
    }

    suspend fun isSourceEnabled(ruleId: String): Boolean = withContext(Dispatchers.IO) {
        helper.isSourceEnabled(ruleId)
    }

    suspend fun updateLastReadTime(ruleId: String, timestamp: Long) = withContext(Dispatchers.IO) {
        helper.updateLastReadTime(ruleId, timestamp)
    }
}
