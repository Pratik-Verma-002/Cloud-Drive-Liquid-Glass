package com.glarry.filemanager.domain.usecase

import android.webkit.MimeTypeMap
import com.glarry.filemanager.domain.model.StorageItem
import com.glarry.filemanager.domain.model.StorageProviderType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

data class DuplicateGroup(
    val size: Long,
    val hash: String,
    val items: List<StorageItem>
)

enum class DuplicateScanPhase { COLLECTING, HASHING }

data class DuplicateScanProgress(
    val phase: DuplicateScanPhase,
    val done: Int,
    val total: Int,
    val currentName: String? = null
) {
    /** null while we are still discovering files and do not know the total. */
    val fraction: Float?
        get() = if (total > 0) (done.toFloat() / total.toFloat()).coerceIn(0f, 1f) else null
}

/**
 * Finds duplicate files below one or more roots.
 *
 * Pass one collects every file (skipping hidden folders and the Android app-data trees),
 * pass two groups by size, and only files that share a size are hashed. Everything runs on
 * [Dispatchers.IO], reports progress, and is cancellable through the calling coroutine.
 */
class ScanDuplicatesUseCase {

    suspend fun execute(
        roots: List<File>,
        onProgress: (DuplicateScanProgress) -> Unit = {}
    ): List<DuplicateGroup> = withContext(Dispatchers.IO) {
        val files = mutableListOf<File>()

        for (root in roots) {
            if (!root.isDirectory) continue
            val sequence = root.walkTopDown()
                .onEnter { dir ->
                    dir == root || (dir.name != "Android" && !dir.name.startsWith("."))
                }
                .filter { it.isFile && it.length() > 0L }
            for (file in sequence) {
                currentCoroutineContext().ensureActive()
                files += file
                if (files.size % 250 == 0) {
                    onProgress(
                        DuplicateScanProgress(
                            phase = DuplicateScanPhase.COLLECTING,
                            done = files.size,
                            total = 0,
                            currentName = file.name
                        )
                    )
                }
            }
        }

        onProgress(
            DuplicateScanProgress(
                phase = DuplicateScanPhase.COLLECTING,
                done = files.size,
                total = 0
            )
        )

        val sizeGroups = files.groupBy { it.length() }.filter { it.value.size > 1 }
        val totalToHash = sizeGroups.values.sumOf { it.size }
        var hashed = 0

        val duplicateGroups = mutableListOf<DuplicateGroup>()

        for ((size, candidates) in sizeGroups) {
            currentCoroutineContext().ensureActive()
            val hashGroups = mutableMapOf<String, MutableList<File>>()

            for (file in candidates) {
                currentCoroutineContext().ensureActive()
                val hash = computeSha256(file)
                if (hash.isNotEmpty()) {
                    hashGroups.getOrPut(hash) { mutableListOf() }.add(file)
                }
                hashed++
                if (hashed % 10 == 0 || hashed == totalToHash) {
                    onProgress(
                        DuplicateScanProgress(
                            phase = DuplicateScanPhase.HASHING,
                            done = hashed,
                            total = totalToHash,
                            currentName = file.name
                        )
                    )
                }
            }

            for ((hash, duplicates) in hashGroups) {
                if (duplicates.size < 2) continue
                duplicateGroups += DuplicateGroup(
                    size = size,
                    hash = hash,
                    items = duplicates.map(::toStorageItem)
                )
            }
        }

        currentCoroutineContext().ensureActive()
        duplicateGroups.sortedByDescending { it.size * it.items.size }
    }

    private fun toStorageItem(file: File): StorageItem {
        val extension = file.extension.lowercase()
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
            ?: "application/octet-stream"
        return StorageItem(
            id = file.absolutePath,
            provider = StorageProviderType.LOCAL,
            name = file.name,
            path = file.absolutePath,
            uriString = file.toURI().toString(),
            mimeType = mime,
            extension = extension,
            size = file.length(),
            modifiedAt = file.lastModified(),
            isDirectory = false
        )
    }

    private fun computeSha256(file: File): String {
        return try {
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(64 * 1024)
            FileInputStream(file).use { input ->
                var bytesRead: Int
                while (input.read(buffer).also { bytesRead = it } != -1) {
                    digest.update(buffer, 0, bytesRead)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            ""
        }
    }
}
