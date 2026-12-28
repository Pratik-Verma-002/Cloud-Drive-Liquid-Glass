package com.glarry.filemanager.domain.operations

import com.glarry.filemanager.domain.model.ConflictResolution
import com.glarry.filemanager.domain.model.StorageItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.file.Files
import java.security.MessageDigest
import java.util.UUID

/** Local file operations. Copies are staged beside their final destination and verified before use. */
internal interface FileOperationFaultInjector {
    fun beforeNode(source: File) {}
    fun afterFileBytes(source: File, bytesCopied: Long) {}
    fun beforePublish() {}
    fun beforeSourceDelete() {}
}

class FileOperationManager internal constructor(
    private val faultInjector: FileOperationFaultInjector = object : FileOperationFaultInjector {}
) {

    suspend fun copyItem(
        source: File,
        destinationDir: File,
        conflictResolution: ConflictResolution = ConflictResolution.KEEP_BOTH,
        onProgress: (Long) -> Unit = {},
        targetName: String = source.name
    ): Result<File> = withContext(Dispatchers.IO) {
        var staging: File? = null
        var backup: File? = null
        try {
            require(source.exists()) { "Source no longer exists: ${source.name}" }
            require(!Files.isSymbolicLink(source.toPath())) { "Symbolic links are not supported for safe copies" }
            val sourcePath = source.canonicalFile.toPath().normalize()
            val destinationPath = destinationDir.canonicalFile.toPath().normalize()
            if (source.isDirectory && (destinationPath == sourcePath || destinationPath.startsWith(sourcePath))) {
                throw IllegalArgumentException("Cannot copy a folder into itself or one of its subfolders")
            }
            if (!destinationDir.exists() && !destinationDir.mkdirs()) {
                throw IllegalStateException("Could not create destination folder")
            }
            require(destinationDir.isDirectory && destinationDir.canWrite()) {
                "Destination folder is unavailable or not writable"
            }

            require(targetName.isNotBlank() && targetName != "." && targetName != ".." &&
                !targetName.contains('/') && !targetName.contains('\\')) { "Invalid destination name" }
            var target = File(destinationDir, targetName)
            var replace = false
            if (target.exists()) {
                when (conflictResolution) {
                    ConflictResolution.SKIP -> throw java.nio.file.FileAlreadyExistsException(
                        target.absolutePath, null, "Skipped because the destination already exists"
                    )
                    ConflictResolution.REPLACE -> replace = true
                    ConflictResolution.KEEP_BOTH -> target = generateUniqueFile(destinationDir, targetName)
                }
            }

            staging = File(destinationDir, ".glarry-copy-${UUID.randomUUID()}")
            val progress = CopyProgress(onProgress)
            copyNode(source, staging, progress)
            verifyTree(source, staging)
            currentCoroutineContext().ensureActive()
            if (replace && target.exists()) {
                backup = File(destinationDir, ".glarry-backup-${UUID.randomUUID()}")
                if (!target.renameTo(backup!!)) {
                    throw IllegalStateException("Could not safely stage the existing destination")
                }
            }
            faultInjector.beforePublish()
            if (!staging.renameTo(target)) {
                throw IllegalStateException("Could not move the verified copy into place")
            }
            staging = null

            backup?.let { oldDestination ->
                if (oldDestination.isDirectory) oldDestination.deleteRecursively() else oldDestination.delete()
                // The verified replacement is already in place. A failed cleanup leaves the
                // old data recoverable in the hidden backup rather than risking the new copy.
                backup = null
            }
            Result.success(target)
        } catch (e: CancellationException) {
            staging?.let { if (it.exists()) it.deleteRecursively() }
            throw e
        } catch (e: Exception) {
            // If publishing a replacement fails, restore the old destination when possible.
            val target = File(destinationDir, targetName)
            backup?.let { old ->
                if (!target.exists()) old.renameTo(target)
            }
            staging?.let { if (it.exists()) it.deleteRecursively() }
            Result.failure(e)
        }
    }

    suspend fun moveItem(
        source: File,
        destinationDir: File,
        conflictResolution: ConflictResolution = ConflictResolution.KEEP_BOTH,
        onProgress: (Long) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            require(source.exists()) { "Source no longer exists: ${source.name}" }
            if (source.canonicalFile.parentFile == destinationDir.canonicalFile) {
                return@withContext Result.success(source)
            }
            val copied = copyItem(source, destinationDir, conflictResolution, onProgress)
            if (copied.isFailure) return@withContext copied

            currentCoroutineContext().ensureActive()
            faultInjector.beforeSourceDelete()
            val removed = if (source.isDirectory) source.deleteRecursively() else source.delete()
            if (!removed) {
                return@withContext Result.failure(
                    IllegalStateException("The verified copy was created, but the source could not be fully removed")
                )
            }
            copied
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteItem(item: StorageItem): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val file = item.file ?: return@withContext Result.failure(IllegalArgumentException("Item is not a local file"))
            val success = if (file.isDirectory) file.deleteRecursively() else file.delete()
            if (success) Result.success(true) else Result.failure(Exception("Failed to delete ${file.name}"))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun renameItem(item: StorageItem, newName: String): Result<File> = withContext(Dispatchers.IO) {
        try {
            require(newName.isNotBlank() && newName != "." && newName != ".." &&
                !newName.contains('/') && !newName.contains('\\')) { "Invalid file name" }
            val file = item.file ?: return@withContext Result.failure(IllegalArgumentException("Item is not a local file"))
            val parent = file.parentFile ?: throw IllegalStateException("File has no parent folder")
            val target = File(parent, newName)
            if (target.exists()) {
                return@withContext Result.failure(IllegalStateException("File with name \"$newName\" already exists."))
            }
            val renamed = file.renameTo(target)
            if (renamed) Result.success(target) else Result.failure(Exception("Failed to rename file."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createFolder(parentDir: File, folderName: String): Result<File> = withContext(Dispatchers.IO) {
        try {
            require(folderName.isNotBlank() && folderName != "." && folderName != ".." &&
                !folderName.contains('/') && !folderName.contains('\\')) { "Invalid folder name" }
            val newDir = File(parentDir, folderName)
            if (newDir.exists()) return@withContext Result.failure(IllegalStateException("Folder already exists."))
            val created = newDir.mkdirs()
            if (created) Result.success(newDir) else Result.failure(Exception("Failed to create folder."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private data class CopyProgress(val onProgress: (Long) -> Unit, var bytes: Long = 0L)

    private suspend fun copyNode(source: File, target: File, progress: CopyProgress) {
        currentCoroutineContext().ensureActive()
        faultInjector.beforeNode(source)
        if (Files.isSymbolicLink(source.toPath())) {
            throw IllegalStateException("Symbolic link encountered: ${source.name}")
        }
        if (source.isDirectory) {
            if (!target.mkdir() && !target.isDirectory) {
                throw IllegalStateException("Could not create destination folder ${target.name}")
            }
            val children = source.listFiles()
                ?: throw IllegalStateException("Could not read folder ${source.name}")
            for (child in children) copyNode(child, File(target, child.name), progress)
        } else {
            target.parentFile?.let { parent ->
                if (!parent.exists() && !parent.mkdirs()) throw IllegalStateException("Could not create destination folder")
            }
            if (!target.createNewFile()) throw IllegalStateException("Destination already exists: ${target.name}")
            val expectedLength = source.length()
            val sourceDigest = MessageDigest.getInstance("SHA-256")
            FileInputStream(source).use { input ->
                FileOutputStream(target, false).use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        sourceDigest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                        progress.bytes += count
                        progress.onProgress(progress.bytes)
                        faultInjector.afterFileBytes(source, progress.bytes)
                    }
                    output.fd.sync()
                }
            }
            if (source.length() != expectedLength || target.length() != expectedLength) {
                throw IllegalStateException("File size changed or did not verify: ${source.name}")
            }
            if (!sourceDigest.digest().contentEquals(sha256(target))) {
                throw IllegalStateException("File content verification failed: ${source.name}")
            }
        }
    }

    private suspend fun verifyTree(source: File, target: File) {
        currentCoroutineContext().ensureActive()
        if (source.isDirectory) {
            if (!target.isDirectory) throw IllegalStateException("Folder verification failed: ${source.name}")
            val sourceChildren = source.listFiles()?.associateBy { it.name }
                ?: throw IllegalStateException("Could not verify folder ${source.name}")
            val targetChildren = target.listFiles()?.associateBy { it.name }
                ?: throw IllegalStateException("Could not verify copied folder ${target.name}")
            if (sourceChildren.keys != targetChildren.keys) {
                throw IllegalStateException("Folder contents did not verify: ${source.name}")
            }
            for ((name, child) in sourceChildren) verifyTree(child, targetChildren.getValue(name))
        } else {
            // Content was SHA-256 verified against the source stream immediately after
            // writing. This pass verifies the full tree shape and sizes without rereading
            // every large file a second time.
            if (!target.isFile || source.length() != target.length()) {
                throw IllegalStateException("File verification failed: ${source.name}")
            }
        }
    }

    private fun sha256(file: File): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                if (count > 0) digest.update(buffer, 0, count)
            }
        }
        return digest.digest()
    }

    private fun generateUniqueFile(dir: File, originalName: String): File {
        val nameWithoutExt = originalName.substringBeforeLast('.')
        val ext = if (originalName.contains('.')) ".${originalName.substringAfterLast('.')}" else ""
        var counter = 1
        var candidate: File
        do {
            candidate = File(dir, "$nameWithoutExt ($counter)$ext")
            counter++
        } while (candidate.exists())
        return candidate
    }
}
