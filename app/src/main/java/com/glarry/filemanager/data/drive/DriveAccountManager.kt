package com.glarry.filemanager.data.drive

import android.content.Context
import com.glarry.filemanager.data.local.db.AppDatabase
import com.glarry.filemanager.data.local.db.DriveAccountEntity
import com.glarry.filemanager.domain.model.DriveAccount
import androidx.room.withTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

/**
 * Keeps only the *identity* of connected accounts (email, name, photo, quota) in Room.
 * Access tokens are never persisted: they live in a short in-memory cache and are re-issued
 * silently by Google Play services whenever they expire.
 */
class DriveAccountManager(context: Context) {

    private val appContext = context.applicationContext
    private val database = AppDatabase.getInstance(appContext)
    private val accountDao = database.driveAccountDao()

    private fun DriveAccountEntity.toModel() = DriveAccount(
        id = id,
        email = email,
        displayName = displayName,
        photoUrl = photoUrl,
        totalStorageBytes = totalStorageBytes,
        usedStorageBytes = usedStorageBytes,
        isActive = isActive
    )

    fun getAccounts(): Flow<List<DriveAccount>> =
        accountDao.getAllAccounts().map { list -> list.map { it.toModel() } }

    fun getActiveAccount(): Flow<DriveAccount?> =
        accountDao.getActiveAccount().map { it?.toModel() }

    suspend fun saveAccount(
        email: String,
        displayName: String,
        photoUrl: String?,
        totalBytes: Long,
        usedBytes: Long
    ) {
        accountDao.insertOrUpdate(
            DriveAccountEntity(
                id = email,
                email = email,
                displayName = displayName,
                photoUrl = photoUrl,
                totalStorageBytes = totalBytes,
                usedStorageBytes = usedBytes,
                // Insert as inactive, then switch all accounts in one SQL update to avoid
                // briefly exposing two active accounts to collectors.
                isActive = false
            )
        )
        accountDao.setActiveAccount(email)
    }

    suspend fun updateQuota(email: String, totalBytes: Long, usedBytes: Long) {
        accountDao.updateQuota(email, totalBytes, usedBytes)
    }

    suspend fun switchAccount(email: String) = accountDao.setActiveAccount(email)

    suspend fun disconnectAccount(email: String) {
        tokens.remove(email)
        database.withTransaction {
            accountDao.deleteAccount(email)
            database.driveIndexDao().clearAccount(email)
            database.driveSyncStateDao().clear(email)
        }
    }

    // ---- Tokens (memory only) -------------------------------------------------------------

    fun cachedToken(email: String): String? {
        val t = tokens[email] ?: return null
        return if (System.currentTimeMillis() < t.expiresAt) t.value else null
    }

    fun cacheToken(email: String, token: String) {
        tokens[email] = CachedToken(token, System.currentTimeMillis() + TOKEN_TTL_MS)
    }

    /**
     * Returns a valid access token. Silent when the user has already approved Drive once;
     * throws [DriveConsentRequired] only if Google needs to show a screen.
     */
    suspend fun getToken(email: String, forceRefresh: Boolean = false): String {
        if (!forceRefresh) cachedToken(email)?.let { return it }
        return mutex.withLock {
            if (!forceRefresh) cachedToken(email)?.let { return it }
            val result = DriveAuth.authorize(appContext, email)
            if (result.hasResolution()) {
                throw DriveConsentRequired(result.pendingIntent!!)
            }
            val token = result.accessToken
                ?: throw DriveReauthRequired("Google did not return an access token. Please reconnect.")
            cacheToken(email, token)
            token
        }
    }

    private class CachedToken(val value: String, val expiresAt: Long)

    companion object {
        // Google access tokens live ~60 min; refresh a little early.
        private const val TOKEN_TTL_MS = 45 * 60 * 1000L
        private val tokens = ConcurrentHashMap<String, CachedToken>()
        private val mutex = Mutex()
    }
}
