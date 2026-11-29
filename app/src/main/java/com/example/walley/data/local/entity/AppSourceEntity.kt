package com.example.walley.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_sources")
data class AppSourceEntity(
    @PrimaryKey
    val packageName: String,
    val appName: String,
    val category: String, // "E_WALLET" or "M_BANKING"
    val isEnabled: Boolean,
    val lastReadNotificationTime: Long? = null
)
