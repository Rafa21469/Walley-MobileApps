package com.example.walley.model

enum class StorageMode {
    LOCAL,
    GOOGLE_CLOUD
}

data class UserAccount(
    val uid: String,
    val displayName: String?,
    val email: String?,
    val photoUrl: String?
)

sealed class SyncState {
    data object LocalOnly : SyncState()
    data object Idle : SyncState()
    data object Syncing : SyncState()
    data class Synced(val lastSyncTimestamp: Long) : SyncState()
    data class Error(val message: String) : SyncState()
}
