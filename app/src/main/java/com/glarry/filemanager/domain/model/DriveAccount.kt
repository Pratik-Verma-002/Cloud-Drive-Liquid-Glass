package com.glarry.filemanager.domain.model

data class DriveAccount(
    val id: String, // email or google account id
    val email: String,
    val displayName: String,
    val photoUrl: String? = null,
    val totalStorageBytes: Long = 0L,
    val usedStorageBytes: Long = 0L,
    val isActive: Boolean = false,
    val authStatus: AuthStatus = AuthStatus.AUTHENTICATED,
    val lastSyncedAt: Long = System.currentTimeMillis()
) {
    val usagePercentage: Float
        get() = if (totalStorageBytes > 0L) (usedStorageBytes.toFloat() / totalStorageBytes.toFloat()).coerceIn(0f, 1f) else 0f
}
