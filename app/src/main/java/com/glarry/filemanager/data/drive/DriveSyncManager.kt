package com.glarry.filemanager.data.drive

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.glarry.filemanager.data.local.db.AppDatabase
import com.glarry.filemanager.data.local.db.DriveIndexEntity
import com.glarry.filemanager.data.local.db.DriveSyncStateEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit

data class DriveSyncStatus(
    val accountId: String? = null,
    val isSyncing: Boolean = false,
    val isPending: Boolean = false,
    val loaded: Int = 0,
    val indexedCount: Int = 0,
    val lastSyncedAt: Long = 0L,
    val error: String? = null
)

/**
 * Owns the offline Drive index. Full syncs build the index; later syncs use Google's
 * Changes API so only new/updated/deleted files are touched.
 */
class DriveSyncManager(
    private val context: Context,
    private val provider: GoogleDriveProvider,
    private val db: AppDatabase
) {
    companion object {
        const val WORK_PREFIX = "glarry-drive-sync-"
        const val KEY_ACCOUNT = "account"
        const val KEY_FULL = "full"
        private const val STALE_AFTER_MS = 6L * 60L * 60L * 1000L

        fun workName(accountId: String) = "$WORK_PREFIX$accountId"
    }

    private val indexDao = db.driveIndexDao()
    private val stateDao = db.driveSyncStateDao()
    private val accountDao = db.driveAccountDao()
    private val mutex = Mutex()

    private val _status = MutableStateFlow(DriveSyncStatus())
    val status: StateFlow<DriveSyncStatus> = _status.asStateFlow()

    fun observeState(accountId: String): Flow<DriveSyncStateEntity?> = stateDao.observe(accountId)

    fun observeCount(accountId: String): Flow<Int> = indexDao.observeCount(accountId)

    /** Queues a sync even while offline; WorkManager waits for a validated connection. */
    fun enqueue(accountId: String, full: Boolean = false) {
        val request = OneTimeWorkRequestBuilder<DriveSyncWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setInputData(
                workDataOf(
                    KEY_ACCOUNT to accountId,
                    KEY_FULL to full
                )
            )
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(workName(accountId), ExistingWorkPolicy.KEEP, request)
        _status.update {
            if (it.isSyncing) it
            else it.copy(accountId = accountId, isPending = true, error = null)
        }
    }

    /** Called on app start / sign-in. Avoids a sync when the index is still fresh. */
    suspend fun syncIfStale(accountId: String, fullIfEmpty: Boolean = true) {
        val saved = stateDao.get(accountId)
        val age = System.currentTimeMillis() - (saved?.lastSyncedAt ?: 0L)
        if (saved == null || saved.changesToken == null) {
            if (fullIfEmpty) enqueue(accountId, full = true)
            return
        }
        if (age > STALE_AFTER_MS) enqueue(accountId, full = false)
    }

    /**
     * Performs the actual network work. Only one sync may run at a time.
     * [onProgress] receives the number of files indexed so far.
     */
    suspend fun runSync(
        accountId: String,
        full: Boolean,
        onProgress: (loaded: Int) -> Unit = {}
    ): Result<Int> = mutex.withLock {
        _status.update {
            it.copy(
                accountId = accountId,
                isSyncing = true,
                isPending = false,
                loaded = 0,
                error = null
            )
        }
        try {
            val saved = stateDao.get(accountId)
            val mustFull = full || saved?.changesToken == null
            val count = if (mustFull) fullSync(accountId, onProgress) else changesSync(accountId, saved!!, onProgress)
            val now = System.currentTimeMillis()
            accountDao.updateLastSynced(accountId, now)
            OfflinePreviews.schedule(context, accountId)
            _status.update {
                it.copy(
                    isSyncing = false,
                    isPending = false,
                    loaded = count,
                    indexedCount = count,
                    lastSyncedAt = now,
                    error = null
                )
            }
            Result.success(count)
        } catch (e: CancellationException) {
            _status.update { it.copy(isSyncing = false, isPending = false) }
            throw e
        } catch (e: Exception) {
            val message = friendlyError(e)
            stateDao.markError(accountId, message)
            _status.update {
                it.copy(
                    isSyncing = false,
                    isPending = false,
                    error = message
                )
            }
            Result.failure(e)
        }
    }

    private suspend fun fullSync(accountId: String, onProgress: (Int) -> Unit): Int {
        // Read the changes bookmark before the long full scan so changes during the scan
        // are replayed on the next sync instead of being missed.
        val startToken = provider.startChangeToken(accountId).getOrThrow()
        val own = provider.listAllFiles(accountId, sharedWithMe = false) { loaded ->
            onProgress(loaded)
        }.getOrThrow()
        val shared = provider.listAllFiles(accountId, sharedWithMe = true) { loaded ->
            onProgress(own.size + loaded)
        }.getOrThrow()

        val merged = LinkedHashMap<String, DriveIndexEntry>()
        (own + shared).forEach { merged[it.fileId] = it }
        val now = System.currentTimeMillis()
        indexDao.replaceAccount(accountId, merged.values.map { it.toEntity(accountId, now) })
        val count = indexDao.observeCount(accountId).first()
        stateDao.upsert(
            DriveSyncStateEntity(
                accountId = accountId,
                lastSyncedAt = now,
                changesToken = startToken,
                indexedCount = count,
                lastError = null
            )
        )
        onProgress(count)
        return count
    }

    private suspend fun changesSync(
        accountId: String,
        saved: DriveSyncStateEntity,
        onProgress: (Int) -> Unit
    ): Int {
        var pageToken = saved.changesToken ?: return fullSync(accountId, onProgress)
        var finalToken: String? = null
        var changedTotal = 0
        do {
            val page = provider.listChanges(accountId, pageToken).getOrThrow()
            if (page.changed.isNotEmpty()) {
                val now = System.currentTimeMillis()
                page.changed.chunked(500).forEach { chunk ->
                    indexDao.upsertAll(chunk.map { it.toEntity(accountId, now) })
                }
                changedTotal += page.changed.size
            }
            if (page.removedIds.isNotEmpty()) {
                page.removedIds.chunked(500).forEach { chunk ->
                    indexDao.deleteMany(accountId, chunk)
                }
            }
            finalToken = page.newStartPageToken ?: finalToken
            pageToken = page.nextPageToken ?: page.newStartPageToken ?: pageToken
            onProgress(changedTotal)
        } while (page.nextPageToken != null)

        val count = indexDao.observeCount(accountId).first()
        stateDao.markSynced(accountId, System.currentTimeMillis(), finalToken, count)
        return count
    }

    private fun friendlyError(e: Throwable): String = when (e) {
        is DriveConsentRequired -> "Google needs you to reconnect Drive."
        is DriveReauthRequired -> e.message ?: "Please reconnect Google Drive."
        else -> DriveAuth.friendlyMessage(e)
    }
}
