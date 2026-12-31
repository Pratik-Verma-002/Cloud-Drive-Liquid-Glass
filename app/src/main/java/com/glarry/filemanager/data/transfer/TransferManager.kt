package com.glarry.filemanager.data.transfer

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.glarry.filemanager.core.common.FileActions
import com.glarry.filemanager.data.local.db.AppDatabase
import com.glarry.filemanager.data.local.db.TransferEntity
import com.glarry.filemanager.domain.model.StorageItem
import com.glarry.filemanager.domain.model.TransferDirection
import com.glarry.filemanager.domain.model.TransferJob
import com.glarry.filemanager.domain.model.TransferStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import java.io.File
import java.util.UUID

/**
 * Owns the persistent transfer queue. UI code only enqueues work; the actual copying,
 * uploading and downloading happens in [TransferWorker] so leaving a screen never stops it.
 */
class TransferManager(private val context: Context) {

    private val dao = AppDatabase.getInstance(context).transferDao()
    private val workManager = WorkManager.getInstance(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val transfers: Flow<List<TransferJob>> =
        dao.observeAll().map { list -> list.map { it.toJob() } }

    init {
        createNotificationChannel()
    }

    fun enqueueLocalCopy(source: File, destinationDir: File): String =
        enqueueLocal(source, destinationDir, TransferDirection.LOCAL_COPY)

    fun enqueueLocalMove(source: File, destinationDir: File): String =
        enqueueLocal(source, destinationDir, TransferDirection.LOCAL_MOVE)

    private fun enqueueLocal(source: File, destinationDir: File, direction: TransferDirection): String {
        val id = UUID.randomUUID().toString()
        val entity = TransferEntity(
            id = id,
            name = source.name,
            direction = direction.name,
            source = source.absolutePath,
            destination = destinationDir.absolutePath,
            totalBytes = if (source.isFile) source.length() else 0L,
            status = TransferStatus.QUEUED.name
        )
        persistAndStart(entity)
        return id
    }

    fun enqueueDownload(email: String, item: StorageItem): String =
        enqueueDownload(
            email = email,
            fileId = item.id.removePrefix("drive_"),
            name = item.name,
            size = item.size,
            mimeType = item.mimeType
        )

    fun enqueueDownload(
        email: String,
        fileId: String,
        name: String,
        size: Long,
        mimeType: String
    ): String {
        val id = UUID.randomUUID().toString()
        val destination = File(FileActions.downloadsDir(), "Cloud Drive")
        val entity = TransferEntity(
            id = id,
            name = if (mimeType.startsWith("application/vnd.google-apps.")) "$name.pdf" else name,
            direction = TransferDirection.DOWNLOAD.name,
            source = fileId,
            destination = destination.absolutePath,
            accountId = email,
            mimeType = mimeType,
            totalBytes = size,
            status = TransferStatus.QUEUED.name
        )
        persistAndStart(entity)
        return id
    }

    fun enqueueUpload(
        email: String,
        uri: Uri,
        name: String,
        size: Long,
        mimeType: String,
        parentId: String
    ): String {
        val id = UUID.randomUUID().toString()
        val entity = TransferEntity(
            id = id,
            name = name,
            direction = TransferDirection.UPLOAD.name,
            source = uri.toString(),
            destination = parentId,
            accountId = email,
            mimeType = mimeType,
            totalBytes = size,
            status = TransferStatus.QUEUED.name
        )
        persistAndStart(entity)
        return id
    }

    fun retry(id: String) {
        scope.launch {
            val current = dao.get(id) ?: return@launch
            if (current.status == TransferStatus.COMPLETED.name) return@launch
            val reset = current.copy(
                transferredBytes = 0L,
                status = TransferStatus.QUEUED.name,
                errorMessage = null,
                updatedAt = System.currentTimeMillis()
            )
            dao.upsert(reset)
            startWorker(reset)
        }
    }

    fun cancel(id: String) {
        workManager.cancelUniqueWork(workName(id))
        scope.launch {
            dao.updateStatus(
                id,
                TransferStatus.CANCELLED.name,
                "Cancelled by user",
                System.currentTimeMillis()
            )
        }
    }

    fun clearFinished() {
        scope.launch {
            dao.finished().forEach(::removeDownloadPartials)
            dao.clearFinished()
        }
    }

    fun remove(id: String) {
        workManager.cancelUniqueWork(workName(id))
        scope.launch {
            dao.get(id)?.let(::removeDownloadPartials)
            dao.delete(id)
        }
    }

    private fun removeDownloadPartials(entity: TransferEntity) {
        if (entity.direction != TransferDirection.DOWNLOAD.name ||
            !entity.id.matches(Regex("[A-Za-z0-9_-]{1,128}"))) return
        val pattern = Regex("\\.glarry-download-${Regex.escape(entity.id)}-[a-f0-9]{32}\\.partial")
        File(entity.destination).listFiles()?.filter { pattern.matches(it.name) }?.forEach { it.delete() }
    }

    private fun persistAndStart(entity: TransferEntity) {
        scope.launch {
            dao.upsert(entity)
            startWorker(entity)
        }
    }

    private fun startWorker(entity: TransferEntity) {
        val needsNetwork = entity.direction == TransferDirection.UPLOAD.name ||
            entity.direction == TransferDirection.DOWNLOAD.name
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (needsNetwork) NetworkType.CONNECTED else NetworkType.NOT_REQUIRED)
            .build()
        val request = OneTimeWorkRequestBuilder<TransferWorker>()
            .setInputData(workDataOf(TransferWorker.KEY_TRANSFER_ID to entity.id))
            .setConstraints(constraints)
            .addTag(TransferWorker.TAG)
            .build()
        workManager.enqueueUniqueWork(workName(entity.id), ExistingWorkPolicy.KEEP, request)
    }

    private fun workName(id: String) = "glarry-transfer-$id"

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            TransferWorker.CHANNEL_ID,
            "File transfers",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Uploads, downloads and large file copies"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun TransferEntity.toJob() = TransferJob(
        id = id,
        name = name,
        sourcePathOrUri = source,
        destinationPathOrUri = destination,
        direction = runCatching { TransferDirection.valueOf(direction) }
            .getOrDefault(TransferDirection.LOCAL_COPY),
        totalBytes = totalBytes,
        transferredBytes = transferredBytes,
        status = runCatching { TransferStatus.valueOf(status) }
            .getOrDefault(TransferStatus.QUEUED),
        errorMessage = errorMessage,
        createdAt = createdAt
    )
}
