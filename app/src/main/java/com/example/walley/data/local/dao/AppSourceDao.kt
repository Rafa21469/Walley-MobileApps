package com.example.walley.data.local.dao

import androidx.room.*
import com.example.walley.data.local.entity.AppSourceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AppSourceDao {
    @Query("SELECT * FROM app_sources")
    fun getAllAppSources(): Flow<List<AppSourceEntity>>

    @Query("SELECT * FROM app_sources WHERE isEnabled = 1")
    suspend fun getEnabledAppSources(): List<AppSourceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAppSources(sources: List<AppSourceEntity>)

    @Query("UPDATE app_sources SET isEnabled = :isEnabled WHERE packageName = :packageName")
    suspend fun updateSourceStatus(packageName: String, isEnabled: Boolean)

    @Query("UPDATE app_sources SET lastReadNotificationTime = :timestamp WHERE packageName = :packageName")
    suspend fun updateLastNotificationTime(packageName: String, timestamp: Long)
}
