package com.example.walley.data.local.entity


data class AppSourceEntity(
    val packageName: String,
    val appName: String,
    val category: String, // "E_WALLET" or "M_BANKING"
    val isEnabled: Boolean,
    val lastReadNotificationTime: Long? = null
)
