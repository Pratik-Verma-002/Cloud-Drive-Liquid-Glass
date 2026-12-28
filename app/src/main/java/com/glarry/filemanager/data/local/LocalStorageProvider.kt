package com.glarry.filemanager.data.local

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.webkit.MimeTypeMap
import com.glarry.filemanager.domain.model.CategorySpecs
import com.glarry.filemanager.domain.model.FileCategory
import com.glarry.filemanager.domain.model.FileSortField
import com.glarry.filemanager.domain.model.SortDirection
import com.glarry.filemanager.domain.model.StorageItem
import com.glarry.filemanager.domain.model.StorageProviderType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

enum class StorageQueryFailure { PERMISSION_DENIED, STORAGE_UNAVAILABLE, QUERY_FAILED }

class StorageQueryException(
    val reason: StorageQueryFailure,
    message: String,
    cause: Throwable? = null
) : IllegalStateException(message, cause)

class LocalStorageProvider(private val context: Context) {

    fun getRootDirectory(): File {
        return Environment.getExternalStorageDirectory()
    }

    suspend fun listFiles(
        directory: File,
        sortField: FileSortField = FileSortField.NAME,
        direction: SortDirection = SortDirection.ASCENDING,
        showHidden: Boolean = false
    ): List<StorageItem> = withContext(Dispatchers.IO) {
        if (!directory.exists()) throw StorageQueryException(StorageQueryFailure.STORAGE_UNAVAILABLE, "This folder is no longer available")
        if (!directory.canRead()) throw StorageQueryException(StorageQueryFailure.PERMISSION_DENIED, "Permission to read this folder was denied")

        val rawFiles = directory.listFiles()
            ?: throw StorageQueryException(StorageQueryFailure.QUERY_FAILED, "Could not read this folder")
        val items = ArrayList<StorageItem>(rawFiles.size)
        for (f in rawFiles) {
            currentCoroutineContext().ensureActive()
            if (!showHidden && f.name.startsWith(".")) continue
            items.add(fileToStorageItem(f))
        }

        sortItems(items, sortField, direction)
    }

    private val projection: Array<String> = buildList {
        add(MediaStore.MediaColumns._ID)
        add(MediaStore.MediaColumns.DISPLAY_NAME)
        add(MediaStore.MediaColumns.SIZE)
        add(MediaStore.MediaColumns.DATE_MODIFIED)
        add(MediaStore.MediaColumns.MIME_TYPE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            add(MediaStore.MediaColumns.RELATIVE_PATH)
        }
    }.toTypedArray()

    private val hiddenNameFilter = "${MediaStore.MediaColumns.DISPLAY_NAME} NOT LIKE '.%'"

    /** Photos / videos / audio straight from MediaStore (newest first, optional limit). */
    suspend fun queryMediaCategory(category: FileCategory, limit: Int? = null): List<StorageItem> {
        return when (category) {
            FileCategory.IMAGES -> runQuery(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, hiddenNameFilter, emptyList(), limit, category)
            FileCategory.VIDEOS -> runQuery(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, hiddenNameFilter, emptyList(), limit, category)
            FileCategory.AUDIO -> runQuery(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, hiddenNameFilter, emptyList(), limit, category)
            FileCategory.DOCUMENTS -> queryFiles(CategorySpecs.allExtensions(FileCategory.DOCUMENTS), limit = limit)
            FileCategory.ARCHIVES -> queryFiles(CategorySpecs.allExtensions(FileCategory.ARCHIVES), limit = limit)
            FileCategory.APK -> queryFiles(listOf("apk"), limit = limit)
            else -> runQuery(MediaStore.Files.getContentUri("external"), hiddenNameFilter, emptyList(), limit, category)
        }
    }

    /**
     * Finds files by extension anywhere on shared storage. This is what makes Docs, Archives,
     * Audio and APKs each show only their own kind of file.
     */
    suspend fun queryFiles(
        extensions: List<String>,
        limit: Int? = null
    ): List<StorageItem> {
        if (extensions.isEmpty()) return emptyList()
        val nameCol = MediaStore.Files.FileColumns.DISPLAY_NAME
        val extClause = extensions.joinToString(" OR ", prefix = "(", postfix = ")") { "$nameCol LIKE ?" }
        val selection = "$extClause AND $hiddenNameFilter"
        val args = extensions.map { "%.${it.lowercase()}" }
        return runQuery(MediaStore.Files.getContentUri("external"), selection, args, limit, null)
    }

    private suspend fun runQuery(
        contentUri: Uri,
        selection: String,
        selectionArgs: List<String>,
        limit: Int?,
        forcedCategory: FileCategory?
    ): List<StorageItem> = withContext(Dispatchers.IO) {
        val items = ArrayList<StorageItem>()
        val bundle = Bundle().apply {
            putString(ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
            if (selectionArgs.isNotEmpty()) {
                putStringArray(ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS, selectionArgs.toTypedArray())
            }
            putStringArray(ContentResolver.QUERY_ARG_SORT_COLUMNS, arrayOf(MediaStore.MediaColumns.DATE_MODIFIED))
            putInt(ContentResolver.QUERY_ARG_SORT_DIRECTION, ContentResolver.QUERY_SORT_DIRECTION_DESCENDING)
            if (limit != null) putInt(ContentResolver.QUERY_ARG_LIMIT, limit)
        }
        try {
            val cursor = context.contentResolver.query(contentUri, projection, bundle, null)
                ?: throw IllegalStateException("Media provider returned no query result")
            cursor.use {
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                } else -1

                while (cursor.moveToNext()) {
                    currentCoroutineContext().ensureActive()
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: continue
                    val mimeType = cursor.getString(mimeCol) ?: "application/octet-stream"
                    val ext = name.substringAfterLast('.', "")
                    val itemUri = ContentUris.withAppendedId(contentUri, id)
                    val cat = forcedCategory ?: StorageItem.resolveCategory(mimeType, ext, false)
                    val relPath = if (relCol >= 0 && !cursor.isNull(relCol)) cursor.getString(relCol) else null

                    items.add(
                        StorageItem(
                            id = "local_media_$id",
                            provider = StorageProviderType.LOCAL,
                            name = name,
                            path = itemUri.toString(),
                            uriString = itemUri.toString(),
                            mimeType = mimeType,
                            extension = ext,
                            size = if (cursor.isNull(sizeCol)) 0L else cursor.getLong(sizeCol),
                            modifiedAt = if (cursor.isNull(dateCol)) 0L else cursor.getLong(dateCol) * 1000L,
                            isDirectory = false,
                            thumbnailUri = if (cat == FileCategory.IMAGES || cat == FileCategory.VIDEOS) itemUri.toString() else null,
                            category = cat,
                            relativePath = relPath
                        )
                    )
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("LocalStorageProvider", "MediaStore query failed for ${contentUri.authority ?: "unknown provider"}", e)
            val state = Environment.getExternalStorageState()
            val reason = when {
                e is SecurityException -> StorageQueryFailure.PERMISSION_DENIED
                state == Environment.MEDIA_UNMOUNTED || state == Environment.MEDIA_REMOVED -> StorageQueryFailure.STORAGE_UNAVAILABLE
                else -> StorageQueryFailure.QUERY_FAILED
            }
            throw StorageQueryException(reason, when (reason) {
                StorageQueryFailure.PERMISSION_DENIED -> "Media access permission was denied"
                StorageQueryFailure.STORAGE_UNAVAILABLE -> "Shared storage is unavailable"
                StorageQueryFailure.QUERY_FAILED -> "Could not read media from this device"
            }, e)
        }
        items
    }

    suspend fun searchLocalFiles(query: String, root: File = getRootDirectory()): List<StorageItem> = withContext(Dispatchers.IO) {
        val results = mutableListOf<StorageItem>()
        if (query.isBlank()) return@withContext emptyList()

        suspend fun searchRecursive(dir: File, depth: Int = 0) {
            currentCoroutineContext().ensureActive()
            if (depth > 5 || results.size >= 100) return
            val files = dir.listFiles() ?: return
            for (f in files) {
                currentCoroutineContext().ensureActive()
                if (f.name.startsWith(".")) continue
                if (f.name.contains(query, ignoreCase = true)) {
                    results.add(fileToStorageItem(f))
                }
                if (f.isDirectory && f.name != "Android") {
                    searchRecursive(f, depth + 1)
                }
            }
        }

        searchRecursive(root)
        results
    }

    private fun fileToStorageItem(file: File): StorageItem {
        val ext = file.extension
        val isDir = file.isDirectory
        val mime = if (isDir) "inode/directory" else getMimeType(ext)
        val cat = StorageItem.resolveCategory(mime, ext, isDir)
        val isMedia = !isDir && (cat == FileCategory.IMAGES || cat == FileCategory.VIDEOS)

        return StorageItem(
            id = "local_${file.absolutePath.hashCode()}",
            provider = StorageProviderType.LOCAL,
            name = file.name,
            path = file.absolutePath,
            uriString = Uri.fromFile(file).toString(),
            mimeType = mime,
            extension = ext,
            size = if (isDir) 0L else runCatching { file.length() }.getOrDefault(0L),
            modifiedAt = runCatching { file.lastModified() }.getOrDefault(0L),
            isDirectory = isDir,
            // Only populate thumbnailUri for images/videos so Coil never tries to decode arbitrary files.
            thumbnailUri = if (isMedia) Uri.fromFile(file).toString() else null,
            category = cat,
            // Skip expensive file.list()?.size per subfolder so large directories open instantly.
            childCount = 0
        )
    }

    private fun getMimeType(ext: String): String {
        if (ext.isBlank()) return "application/octet-stream"
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext.lowercase()) ?: "application/octet-stream"
    }

    private fun sortItems(
        items: List<StorageItem>,
        sortField: FileSortField,
        direction: SortDirection
    ): List<StorageItem> {
        val comparator: Comparator<StorageItem> = when (sortField) {
            FileSortField.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            FileSortField.DATE_MODIFIED -> compareBy { it.modifiedAt }
            FileSortField.SIZE -> compareBy { it.size }
            FileSortField.TYPE -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.extension }
        }

        val sorted = if (direction == SortDirection.ASCENDING) {
            items.sortedWith(comparator)
        } else {
            items.sortedWith(comparator.reversed())
        }

        // Directories first
        return sorted.sortedByDescending { it.isDirectory }
    }
}
