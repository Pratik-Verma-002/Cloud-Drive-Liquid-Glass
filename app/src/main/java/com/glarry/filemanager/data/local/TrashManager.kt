package com.glarry.filemanager.data.local

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import com.glarry.filemanager.core.common.FileActions
import com.glarry.filemanager.data.local.db.AppDatabase
import com.glarry.filemanager.data.local.db.TrashEntity
import com.glarry.filemanager.domain.model.ConflictResolution
import com.glarry.filemanager.domain.model.StorageItem
import com.glarry.filemanager.domain.operations.FileOperationManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** Represents an item sitting in Android's built-in MediaStore Trash (Android 11+). */
data class MediaStoreTrashItem(
    val uri: Uri,
    val name: String,
    val mimeType: String,
    val size: Long,
    val expiresAtMs: Long
)

/**
 * App-managed recycle bin. Files are moved (not copied) when possible, so deleting a large
 * folder is instant and restoring it is lossless. Also resolves MediaStore items via
 * non-deprecated RELATIVE_PATH + DISPLAY_NAME so Gallery/Category deletes land in Trash!
 */
class TrashManager(private val context: Context) {

    private val dao = AppDatabase.getInstance(context).trashDao()
    private val journal = TrashOperationJournal(File(context.filesDir, "trash-operation-journal"))

    val items: Flow<List<TrashEntity>> = flow {
        runCatching { recoverPendingOperations() }
        emitAll(dao.observeAll())
    }

    /**
     * Resolves a MediaStore content URI to its backing file path using non-deprecated
     * RELATIVE_PATH + DISPLAY_NAME (API 29+) when the file actually exists on disk.
     */
    fun resolveBackingFile(uri: Uri, hintRelativePath: String? = null, hintName: String? = null): File? {
        if (uri.authority != MediaStore.AUTHORITY) return null
        val root = Environment.getExternalStorageDirectory()
        if (!hintRelativePath.isNullOrBlank() && !hintName.isNullOrBlank()) {
            val candidate = File(File(root, hintRelativePath), hintName)
            if (candidate.exists() && candidate.isFile) return candidate
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return try {
            context.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.RELATIVE_PATH, MediaStore.MediaColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                val rel = cursor.getString(0) ?: return@use null
                val name = cursor.getString(1) ?: return@use null
                val candidate = File(File(root, rel), name)
                if (candidate.exists() && candidate.isFile) candidate else null
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Moves a local file or MediaStore item to GLARRY Trash (or Android OS Trash as fallback). */
    suspend fun trash(item: StorageItem): Result<TrashEntity> {
        val file = item.file ?: if (item.hasContentUri) {
            resolveBackingFile(Uri.parse(item.uriString), item.relativePath, item.name)
        } else null
        if (file != null) {
            return trash(file)
        }
        return Result.failure(IllegalArgumentException("Only local files can be moved to app Trash"))
    }

    /**
     * Moves a MediaStore content URI to GLARRY Trash if accessible on disk,
     * otherwise falls back to Android 11+ system Trash via [MediaTrashRequests].
     * Returns `true` if trashed into either Trash (visible in TrashScreen).
     */
    suspend fun trashMediaUri(uri: Uri, relativePath: String? = null, name: String? = null): Result<Boolean> {
        val backing = withContext(Dispatchers.IO) { resolveBackingFile(uri, relativePath, name) }
        if (backing != null) {
            val res = trash(backing)
            if (res.isSuccess) return Result.success(true)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && uri.authority == MediaStore.AUTHORITY) {
            val ok = MediaTrashRequests.request(context, uri, trashed = true)
            if (ok) return Result.success(true)
        }
        return Result.failure(IllegalStateException("Could not move item to Trash"))
    }

    /** Lists items currently sitting in Android's system MediaStore Trash (API 30+). */
    suspend fun loadMediaStoreTrash(): List<MediaStoreTrashItem> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return@withContext emptyList()
        val out = ArrayList<MediaStoreTrashItem>()
        val contentUri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_EXPIRES
        )
        val bundle = Bundle().apply {
            putInt(MediaStore.QUERY_ARG_MATCH_TRASHED, MediaStore.MATCH_ONLY)
            putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf(MediaStore.MediaColumns.DATE_EXPIRES))
            putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
        }
        try {
            context.contentResolver.query(contentUri, projection, bundle, null)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val expCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_EXPIRES)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: continue
                    val mime = cursor.getString(mimeCol) ?: "application/octet-stream"
                    val size = if (cursor.isNull(sizeCol)) 0L else cursor.getLong(sizeCol)
                    val expires = if (expCol >= 0 && !cursor.isNull(expCol)) cursor.getLong(expCol) * 1000L else 0L
                    out.add(
                        MediaStoreTrashItem(
                            uri = ContentUris.withAppendedId(contentUri, id),
                            name = name,
                            mimeType = mime,
                            size = size,
                            expiresAtMs = expires
                        )
                    )
                }
            }
        } catch (_: Exception) {
            // Device may refuse MATCH_TRASHED query without permission; return what we can.
        }
        out
    }

    suspend fun trash(file: File): Result<TrashEntity> = withContext(Dispatchers.IO) {
        try {
            runCatching { recoverPendingOperations() }
            if (!file.exists()) {
                return@withContext Result.failure(IllegalStateException("File no longer exists"))
            }
            val root = volumeRoot(file)
            val candidates = listOfNotNull(
                File(root, ".glarry/trash"),
                context.getExternalFilesDir(null)?.let { File(it, "trash") },
                File(context.filesDir, "trash")
            )
            var lastTrashDir: File? = null
            var movedTarget: File? = null
            val id = UUID.randomUUID().toString()
            val isDirectory = file.isDirectory
            val originalPath = file.absolutePath
            val size = if (isDirectory) directorySize(file) else file.length()
            val deletedAt = System.currentTimeMillis()

            for (dir in candidates) {
                if (!dir.exists() && !dir.mkdirs()) continue
                if (!dir.isDirectory || !dir.canWrite()) continue
                val target = File(dir, "${id}_${file.name}")
                journal.write(
                    TrashOperationJournal.Record(
                        TrashOperationJournal.Operation.TRASH, id, file.name, originalPath,
                        target.absolutePath, isDirectory, size, deletedAt
                    )
                )
                if (move(file, target)) {
                    lastTrashDir = dir
                    movedTarget = target
                    break
                } else {
                    if (file.exists() && !target.exists()) journal.remove(id)
                }
            }

            val target = movedTarget
            if (target == null || lastTrashDir == null) {
                return@withContext Result.failure(IllegalStateException("Could not move file to Trash"))
            }

            val entity = TrashEntity(
                id = id,
                name = file.name,
                originalPath = originalPath,
                trashPath = target.absolutePath,
                isDirectory = isDirectory,
                size = size,
                deletedAt = deletedAt
            )
            try {
                dao.insert(entity)
            } catch (e: Exception) {
                if (!move(target, file)) {
                    throw IllegalStateException(
                        "Trash metadata could not be saved and the item remains at ${target.absolutePath}", e
                    )
                }
                journal.remove(id)
                throw e
            }
            journal.remove(id)
            FileActions.scan(context, listOf(originalPath))
            Result.success(entity)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restore(entity: TrashEntity): Result<File> = withContext(Dispatchers.IO) {
        try {
            runCatching { recoverPendingOperations() }
            val source = File(entity.trashPath)
            if (!source.exists()) {
                return@withContext Result.failure(IllegalStateException("Trashed file is missing"))
            }
            val original = File(entity.originalPath)
            val parent = original.parentFile
                ?: return@withContext Result.failure(IllegalStateException("Original location is unavailable"))
            if (!parent.exists() && !parent.mkdirs()) {
                return@withContext Result.failure(IllegalStateException("Original folder is unavailable"))
            }
            val target = if (original.exists()) uniqueTarget(parent, entity.name) else original
            journal.write(
                TrashOperationJournal.Record(
                    TrashOperationJournal.Operation.RESTORE, entity.id, entity.name,
                    target.absolutePath, source.absolutePath, entity.isDirectory, entity.size, entity.deletedAt
                )
            )
            if (!move(source, target)) {
                if (source.exists() && !target.exists()) journal.remove(entity.id)
                return@withContext Result.failure(IllegalStateException("Could not restore file"))
            }
            try {
                dao.delete(entity.id)
            } catch (e: Exception) {
                if (!move(target, source)) {
                    throw IllegalStateException(
                        "File was restored, but its Trash record could not be updated; it is at ${target.absolutePath}", e
                    )
                }
                journal.remove(entity.id)
                throw e
            }
            journal.remove(entity.id)
            FileActions.scan(context, listOf(target.absolutePath))
            Result.success(target)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun restoreByIds(ids: List<String>): Int = withContext(Dispatchers.IO) {
        var restored = 0
        for (entity in dao.getByIds(ids)) {
            if (restore(entity).isSuccess) restored++
        }
        restored
    }

    suspend fun deleteForever(entity: TrashEntity): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            runCatching { recoverPendingOperations() }
            if (journal.records().any { it.id == entity.id }) {
                return@withContext Result.failure(
                    IllegalStateException("Trash recovery is unresolved; refusing permanent deletion")
                )
            }
            val file = File(entity.trashPath)
            if (file.exists()) {
                val deleted = if (file.isDirectory) file.deleteRecursively() else file.delete()
                if (!deleted) return@withContext Result.failure(
                    IllegalStateException("Could not delete ${entity.name}")
                )
            }
            dao.delete(entity.id)
            Result.success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun empty(): Int = withContext(Dispatchers.IO) {
        var deleted = 0
        for (entity in dao.olderThan(Long.MAX_VALUE)) {
            if (deleteForever(entity).isSuccess) deleted++
        }
        deleted
    }

    suspend fun purgeExpired(days: Int = 30): Int = withContext(Dispatchers.IO) {
        runCatching { recoverPendingOperations() }
        val cutoff = System.currentTimeMillis() - days * 24L * 60L * 60L * 1000L
        var deleted = 0
        for (entity in dao.olderThan(cutoff)) {
            if (deleteForever(entity).isSuccess) deleted++
        }
        deleted
    }

    /** Reconcile durable intent records after process death; ambiguous states are left untouched. */
    suspend fun recoverPendingOperations() = withContext(Dispatchers.IO) {
        for (record in journal.records()) {
            val source = File(record.trashPath)
            val destination = File(record.originalPath)
            when (record.operation) {
                TrashOperationJournal.Operation.TRASH -> when {
                    source.exists() && !destination.exists() -> {
                        dao.insert(
                            TrashEntity(
                                record.id, record.name, record.originalPath, record.trashPath,
                                record.isDirectory, record.size, record.deletedAt
                            )
                        )
                        check(journal.remove(record.id)) { "Could not clear recovered Trash journal" }
                    }
                    destination.exists() && !source.exists() -> check(journal.remove(record.id)) {
                        "Could not clear unused Trash journal"
                    }
                    else -> android.util.Log.e("TrashManager", "Unresolved Trash journal retained for ${record.id}")
                }
                TrashOperationJournal.Operation.RESTORE -> when {
                    destination.exists() && !source.exists() -> {
                        dao.delete(record.id)
                        check(journal.remove(record.id)) { "Could not clear recovered restore journal" }
                    }
                    source.exists() && !destination.exists() -> check(journal.remove(record.id)) {
                        "Could not clear unused restore journal"
                    }
                    else -> android.util.Log.e("TrashManager", "Unresolved restore journal retained for ${record.id}")
                }
            }
        }
    }

    // ---- Filesystem helpers -----------------------------------------------------------------

    private fun volumeRoot(file: File): File {
        val external = Environment.getExternalStorageDirectory()
        val path = file.absolutePath
        if (path.startsWith(external.absolutePath)) return external

        val storage = File("/storage")
        val relative = path.removePrefix("/storage/")
        val volume = relative.substringBefore('/')
        val root = File(storage, volume)
        return if (root.isDirectory) root else external
    }

    private suspend fun move(source: File, target: File): Boolean {
        if (target.exists()) return false
        if (source.renameTo(target)) return target.exists()
        val parent = target.parentFile ?: return false
        if (!parent.exists() && !parent.mkdirs()) return false
        val copied = FileOperationManager().copyItem(
            source = source,
            destinationDir = parent,
            conflictResolution = ConflictResolution.SKIP,
            targetName = target.name
        ).getOrNull() ?: return false
        val removed = if (source.isDirectory) source.deleteRecursively() else source.delete()
        if (!removed) return false
        return copied.exists()
    }

    private fun uniqueTarget(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val base = name.substringBeforeLast('.', name)
        val ext = if (name.contains('.')) ".${name.substringAfterLast('.')}" else ""
        var index = 1
        while (candidate.exists()) {
            candidate = File(dir, "$base ($index)$ext")
            index++
        }
        return candidate
    }

    private fun directorySize(dir: File): Long = try {
        var total = 0L
        var count = 0
        for (f in dir.walkTopDown().maxDepth(8)) {
            if (f.isFile) total += f.length()
            if (++count >= 2000) break
        }
        total
    } catch (_: Exception) {
        0L
    }
}
