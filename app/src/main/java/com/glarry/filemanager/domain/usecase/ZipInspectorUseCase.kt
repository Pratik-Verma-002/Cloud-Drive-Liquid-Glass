package com.glarry.filemanager.domain.usecase

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream

data class ZipEntryInfo(
    val name: String,
    val size: Long,
    val compressedSize: Long,
    val isDirectory: Boolean
)

/** Bounded ZIP inspection and extraction. Limits apply to actual expanded bytes, not ZIP headers. */
class ZipInspectorUseCase(
    private val limits: Limits = Limits()
) {
    data class Limits(
        val maxEntries: Int = 2_000,
        val maxExpandedBytes: Long = 512L * 1024 * 1024,
        val maxFileBytes: Long = 128L * 1024 * 1024,
        val maxNestingDepth: Int = 16
    ) {
        init {
            require(maxEntries > 0 && maxExpandedBytes > 0 && maxFileBytes > 0 && maxNestingDepth > 0)
            require(maxFileBytes <= maxExpandedBytes)
        }
    }

    suspend fun inspectZip(zipFile: File): List<ZipEntryInfo> = withContext(Dispatchers.IO) {
        val entries = mutableListOf<ZipEntryInfo>()
        ZipFile(zipFile).use { zip ->
            val iterator = zip.entries()
            while (iterator.hasMoreElements()) {
                currentCoroutineContext().ensureActive()
                val entry = iterator.nextElement()
                validateEntryName(entry.name)
                if (entries.size >= limits.maxEntries) throw IllegalArgumentException("Archive has too many entries")
                if (!entry.isDirectory && entry.size > limits.maxFileBytes) {
                    throw IllegalArgumentException("Archive contains a file larger than the allowed limit")
                }
                entries += ZipEntryInfo(entry.name, entry.size.coerceAtLeast(0), entry.compressedSize.coerceAtLeast(0), entry.isDirectory)
            }
        }
        entries
    }

    /** Bounded ZIP inspection directly from an InputStream (for content:// URIs). */
    suspend fun inspectZipStream(inputStream: java.io.InputStream): List<ZipEntryInfo> = withContext(Dispatchers.IO) {
        val entries = mutableListOf<ZipEntryInfo>()
        ZipInputStream(inputStream.buffered()).use { zip ->
            while (true) {
                currentCoroutineContext().ensureActive()
                val entry = zip.nextEntry ?: break
                validateEntryName(entry.name)
                if (entries.size >= limits.maxEntries) throw IllegalArgumentException("Archive has too many entries")
                if (!entry.isDirectory && entry.size > limits.maxFileBytes) {
                    throw IllegalArgumentException("Archive contains a file larger than the allowed limit")
                }
                entries += ZipEntryInfo(entry.name, entry.size.coerceAtLeast(0), entry.compressedSize.coerceAtLeast(0), entry.isDirectory)
                zip.closeEntry()
            }
        }
        entries
    }

    /** Extracts into a new directory and publishes it only after every entry is fully written. */
    suspend fun extractZip(zipFile: File, destinationDir: File): Result<Int> = withContext(Dispatchers.IO) {
        var staging: File? = null
        try {
            require(zipFile.isFile && zipFile.canRead()) { "Archive is unavailable" }
            val parent = destinationDir.absoluteFile.parentFile ?: error("Destination has no parent")
            require(parent.isDirectory || parent.mkdirs()) { "Could not create extraction parent folder" }
            require(!destinationDir.exists()) { "Extraction destination already exists" }
            staging = File(parent, ".glarry-extract-${UUID.randomUUID()}")
            require(staging.mkdir()) { "Could not create temporary extraction folder" }

            var count = 0
            var extractedFiles = 0
            var expanded = 0L
            val seen = HashSet<String>()
            ZipInputStream(FileInputStream(zipFile).buffered()).use { input ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val entry = input.nextEntry ?: break
                    count++
                    if (count > limits.maxEntries) throw IllegalArgumentException("Archive has too many entries")
                    val normalized = validateEntryName(entry.name)
                    if (!seen.add(normalized)) throw IllegalArgumentException("Archive contains duplicate paths")
                    val outputFile = File(staging, normalized)
                    val base = staging.canonicalFile.toPath()
                    val target = outputFile.canonicalFile.toPath()
                    require(target.startsWith(base) && target != base) { "Archive entry escapes extraction folder" }
                    if (entry.isDirectory) {
                        require(outputFile.mkdirs() || outputFile.isDirectory) { "Could not create archive folder" }
                    } else {
                        require(outputFile.parentFile?.let { it.mkdirs() || it.isDirectory } == true) { "Could not create archive folder" }
                        require(outputFile.createNewFile()) { "Archive entry conflicts with another path" }
                        extractedFiles++
                        var fileBytes = 0L
                        FileOutputStream(outputFile).buffered().use { output ->
                            val buffer = ByteArray(32 * 1024)
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = input.read(buffer)
                                if (read < 0) break
                                if (read == 0) continue
                                fileBytes += read
                                expanded += read
                                require(fileBytes <= limits.maxFileBytes) { "Archive entry exceeds the file size limit" }
                                require(expanded <= limits.maxExpandedBytes) { "Archive exceeds the expanded size limit" }
                                output.write(buffer, 0, read)
                            }
                            output.flush()
                        }
                    }
                    input.closeEntry()
                }
            }
            currentCoroutineContext().ensureActive()
            require(staging.renameTo(destinationDir)) { "Could not publish extracted files" }
            staging = null
            Result.success(extractedFiles)
        } catch (cancelled: CancellationException) {
            staging?.let { it.deleteRecursively() }
            throw cancelled
        } catch (failure: Exception) {
            staging?.let { it.deleteRecursively() }
            Result.failure(failure)
        }
    }

    private fun validateEntryName(raw: String): String {
        require(raw.isNotBlank() && !raw.startsWith('/') && !raw.startsWith('\\') && !Regex("^[A-Za-z]:").containsMatchIn(raw)) {
            "Archive contains an absolute path"
        }
        val path = raw.removeSuffix("/")
        require(path.isNotBlank() && !raw.contains('\\') && path.split('/').none { it == ".." || it.isEmpty() || it == "." }) {
            "Archive contains an unsafe path"
        }
        val parts = path.split('/')
        require(parts.size <= limits.maxNestingDepth) { "Archive path is nested too deeply" }
        return parts.joinToString(File.separator)
    }
}
