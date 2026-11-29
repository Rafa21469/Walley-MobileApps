package com.example.walley.data.repository

import com.example.walley.data.local.dao.AppSourceDao
import com.example.walley.data.local.entity.AppSourceEntity
import kotlinx.coroutines.flow.Flow

class AppSourceRepository(
    private val appSourceDao: AppSourceDao
) {
    val allAppSources: Flow<List<AppSourceEntity>> = appSourceDao.getAllAppSources()

    suspend fun getEnabledSources(): List<AppSourceEntity> {
        return appSourceDao.getEnabledAppSources()
    }

    suspend fun updateSourceStatus(packageName: String, isEnabled: Boolean) {
        appSourceDao.updateSourceStatus(packageName, isEnabled)
    }

    suspend fun updateLastNotificationTime(packageName: String, timestamp: Long) {
        appSourceDao.updateLastNotificationTime(packageName, timestamp)
    }

    suspend fun initDefaultSources(defaultSources: List<AppSourceEntity>) {
        appSourceDao.insertAppSources(defaultSources)
    }
}
