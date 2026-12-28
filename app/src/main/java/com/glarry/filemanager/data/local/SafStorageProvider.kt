package com.glarry.filemanager.data.local

import android.content.Context
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.documentfile.provider.DocumentFile
import com.glarry.filemanager.domain.model.ConflictResolution
import com.glarry.filemanager.domain.model.FileCapability
import com.glarry.filemanager.domain.model.FileCategory
import com.glarry.filemanager.domain.model.StorageItem
import com.glarry.filemanager.domain.model.StorageProviderType
import com.glarry.filemanager.domain.operations.VerifiedStreamCopy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

/** SAF and content-URI access for user-granted document trees and provider-backed media. */
class SafStorageProvider(private val context: Context) {
    private val resolver get() = context.contentResolver
    private val preferences get() = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun persistTreePermission(uri: Uri): Boolean {
        return try {
            try {
                resolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            preferences.edit().putString(KEY_TREE_URI, uri.toString()).apply()
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun savedTreeUri(): Uri? {
        val raw = preferences.getString(KEY_TREE_URI, null) ?: return null
        val uri = Uri.parse(raw)
        val grant = resolver.persistedUriPermissions.firstOrNull { it.uri == uri }
        if (grant == null || !grant.isReadPermission) return null
        return uri
    }

    suspend fun list(uri: Uri): List<StorageItem> = withContext(Dispatchers.IO) {
        val dir = document(uri) ?: throw IllegalStateException("This storage provider does not expose this folder")
        if (!dir.exists()) throw IllegalStateException("The selected folder is unavailable")
        if (!dir.canRead()) throw SecurityException("Permission to read this folder was revoked")
        if (!dir.isDirectory) throw IllegalArgumentException("The selected document is not a folder")
        try {
            dir.listFiles().map(::toItem).sortedWith(compareByDescending<StorageItem> { it.isDirectory }.thenBy { it.name.lowercase() })
        } catch (e: SecurityException) {
            throw SecurityException("Permission to read this folder was revoked", e)
        }
    }

    fun parentUri(uri: Uri): Uri? {
        val current = document(uri) ?: return null
        return current.parentFile?.uri
    }

    suspend fun copy(
        source: StorageItem,
        destinationUri: Uri,
        move: Boolean,
        conflictResolution: ConflictResolution = ConflictResolution.KEEP_BOTH,
        onProgress: (Long) -> Unit = {}
    ): Result<Uri> = withContext(Dispatchers.IO) {
        var staged: DocumentFile? = null
        try {
            val destination = document(destinationUri) ?: error("Destination folder is unavailable")
            require(destination.isDirectory && destination.canWrite()) { "No write permission for the selected folder" }
            val node = sourceNode(source)
            require(!isDestinationInsideSource(node, destinationUri)) { "Cannot copy a folder into itself or one of its descendants" }
            val targetName = resolveDocumentName(destination, node.name, conflictResolution)
            val token = UUID.randomUUID().toString()
            staged = if (node.directory) destination.createDirectory(".glarry-copy-$token")
            else destination.createFile(node.mimeType, ".glarry-copy-$token")
            checkNotNull(staged) { "The storage provider could not create a temporary document" }
            copyNodeToDocument(node, staged!!, onProgress)
            verifyDocumentTree(node, staged!!)
            currentCoroutineContext().ensureActive()
            check(!destination.listFiles().any { it.name == targetName }) { "A file with that name already exists" }
            check(staged!!.renameTo(targetName)) { "The storage provider could not publish the verified copy" }
            staged = null
            val published = destination.listFiles().firstOrNull { it.name == targetName }
                ?: error("The provider did not return the published document")
            staged = published
            verifyDocumentTree(node, published)
            staged = null
            if (move) check(deleteNode(node)) { "Destination verified, but source deletion was denied; both copies were kept" }
            Result.success(published.uri)
        } catch (cancelled: CancellationException) {
            staged?.let(::deleteDocumentTree)
            throw cancelled
        } catch (error: Exception) {
            staged?.let(::deleteDocumentTree)
            Result.failure(error)
        }
    }

    suspend fun copyToFile(
        source: StorageItem,
        destinationDir: File,
        move: Boolean,
        conflictResolution: ConflictResolution = ConflictResolution.KEEP_BOTH,
        onProgress: (Long) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        var staged: File? = null
        try {
            require(destinationDir.isDirectory && destinationDir.canWrite()) { "Destination folder is unavailable or not writable" }
            val node = sourceNode(source)
            val target = resolveFile(destinationDir, node.name, conflictResolution)
            staged = File(destinationDir, ".glarry-copy-${UUID.randomUUID()}${if (node.directory) "" else ".partial"}")
            if (node.directory) check(staged!!.mkdir()) { "Could not create temporary destination folder" }
            else check(staged!!.createNewFile()) { "Could not create temporary destination file" }
            copyNodeToFile(node, staged!!, onProgress)
            verifyFileTree(node, staged!!)
            currentCoroutineContext().ensureActive()
            check(!target.exists()) { "A file with that name already exists" }
            check(staged!!.renameTo(target)) { "Could not publish the verified copy" }
            staged = null
            if (move) check(deleteNode(node)) { "Destination verified, but source deletion was denied; both copies were kept" }
            Result.success(target)
        } catch (cancelled: CancellationException) {
            staged?.deleteRecursively()
            throw cancelled
        } catch (error: Exception) {
            staged?.deleteRecursively()
            Result.failure(error)
        }
    }

    suspend fun rename(uri: Uri, newName: String): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            require(validName(newName)) { "Invalid destination name" }
            val item = document(uri)
            val renamed = if (item != null) {
                if (!item.canWrite()) throw SecurityException("Rename permission was revoked")
                item.renameTo(newName)
            } else if (uri.authority == "media" && android.os.Build.VERSION.SDK_INT >= 29) {
                resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, newName) }, null, null) > 0
            } else false
            if (!renamed) return@withContext Result.failure(IllegalStateException("This provider does not support renaming this document"))
            Result.success(item?.uri ?: uri)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { Result.failure(e) }
    }

    suspend fun createFolder(parentUri: Uri, name: String): Result<Uri> = withContext(Dispatchers.IO) {
        try {
            require(validName(name)) { "Invalid folder name" }
            val parent = document(parentUri) ?: error("Selected folder is unavailable")
            if (!parent.isDirectory || !parent.canWrite()) throw SecurityException("No permission to create a folder here")
            if (parent.listFiles().any { it.name.equals(name, ignoreCase = true) }) {
                return@withContext Result.failure(IllegalStateException("An item with that name already exists"))
            }
            val created = parent.createDirectory(name) ?: error("The provider refused to create the folder")
            Result.success(created.uri)
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { Result.failure(e) }
    }

    suspend fun delete(uri: Uri): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            val doc = document(uri)
            val deleted = if (doc != null) {
                if (!doc.canWrite()) throw SecurityException("Delete permission was revoked")
                doc.delete()
            } else {
                resolver.delete(uri, null, null) > 0
            }
            if (deleted) Result.success(true) else Result.failure(IllegalStateException("Provider refused to delete this item"))
        } catch (e: CancellationException) { throw e }
        catch (e: Exception) { Result.failure(e) }
    }

    fun openInput(uri: Uri) = resolver.openInputStream(uri)

    private data class Node(
        val name: String,
        val mimeType: String,
        val directory: Boolean,
        val uri: Uri,
        val file: File? = null,
        val document: DocumentFile? = null
    )

    private fun sourceNode(item: StorageItem): Node {
        val file = item.file
        if (file != null) {
            require(file.exists() && file.canRead()) { "Source file is unavailable" }
            return Node(file.name, item.mimeType.ifBlank { mimeOf(file.name) }, file.isDirectory, Uri.fromFile(file), file)
        }
        val uri = Uri.parse(item.uriString)
        val doc = document(uri)
        if (doc != null) {
            if (!doc.exists() || !doc.canRead()) throw SecurityException("Source document is unavailable or permission was revoked")
            return Node(doc.name ?: item.name, doc.type ?: item.mimeType, doc.isDirectory, uri, document = doc)
        }
        require(uri.scheme == "content") { "Source does not have a readable content URI" }
        return Node(item.name, item.mimeType.ifBlank { mimeOf(item.name) }, false, uri)
    }

    private suspend fun childNodes(node: Node): List<Node> = when {
        node.file?.isDirectory == true -> node.file.listFiles()?.map { child ->
            Node(child.name, mimeOf(child.name), child.isDirectory, Uri.fromFile(child), child)
        } ?: throw IllegalStateException("Could not read source folder")
        node.document?.isDirectory == true -> node.document.listFiles().map { child ->
            Node(child.name ?: "", child.type ?: "application/octet-stream", child.isDirectory, child.uri, document = child)
        }
        else -> emptyList()
    }

    private fun input(node: Node) = when {
        node.file != null -> FileInputStream(node.file)
        else -> resolver.openInputStream(node.uri) ?: throw IllegalStateException("Could not open source; access may have been revoked")
    }

    private suspend fun copyNodeToDocument(node: Node, target: DocumentFile, progress: (Long) -> Unit) {
        currentCoroutineContext().ensureActive()
        if (node.directory) {
            for (child in childNodes(node)) {
                val childTarget = if (child.directory) target.createDirectory(child.name)
                else target.createFile(child.mimeType, child.name)
                checkNotNull(childTarget) { "Provider refused to create ${child.name}" }
                copyNodeToDocument(child, childTarget!!, progress)
            }
        } else {
            input(node).use { src ->
                val out = resolver.openOutputStream(target.uri, "w")
                    ?: throw IllegalStateException("Provider refused to open the destination")
                out.use {
                    VerifiedStreamCopy.copyAndVerify(src, it, {
                        resolver.openInputStream(target.uri)
                            ?: throw IllegalStateException("Provider refused to verify the destination")
                    }, progress)
                }
            }
        }
    }

    private suspend fun copyNodeToFile(node: Node, target: File, progress: (Long) -> Unit) {
        currentCoroutineContext().ensureActive()
        if (node.directory) {
            val children = childNodes(node)
            for (child in children) {
                val childTarget = File(target, child.name)
                if (child.directory) check(childTarget.mkdir()) { "Could not create ${child.name}" }
                else check(childTarget.createNewFile()) { "Could not create ${child.name}" }
                copyNodeToFile(child, childTarget, progress)
            }
        } else {
            input(node).use { src ->
                FileOutputStream(target).use { out ->
                    VerifiedStreamCopy.copyAndVerify(src, out, { FileInputStream(target) }, progress)
                    out.fd.sync()
                }
            }
        }
    }

    private suspend fun verifyDocumentTree(source: Node, target: DocumentFile) {
        currentCoroutineContext().ensureActive()
        if (source.directory) {
            check(target.isDirectory) { "Copied folder could not be verified" }
            val sourceChildren = childNodes(source).associateBy { it.name }
            val targetChildren = target.listFiles().associateBy { it.name ?: "" }
            check(sourceChildren.keys == targetChildren.keys) { "Copied folder contents did not verify" }
            sourceChildren.forEach { (name, child) -> verifyDocumentTree(child, targetChildren.getValue(name)) }
        } else {
            val size = input(source).use { src -> countBytes(src) }
            check(target.length() == size) { "Copied file size did not verify" }
        }
    }

    private suspend fun verifyFileTree(source: Node, target: File) {
        currentCoroutineContext().ensureActive()
        if (source.directory) {
            check(target.isDirectory) { "Copied folder could not be verified" }
            val sourceChildren = childNodes(source).associateBy { it.name }
            val targetChildren = target.listFiles()?.associateBy { it.name } ?: error("Could not read copied folder")
            check(sourceChildren.keys == targetChildren.keys) { "Copied folder contents did not verify" }
            sourceChildren.forEach { (name, child) -> verifyFileTree(child, targetChildren.getValue(name)) }
        } else {
            check(target.isFile && target.length() == input(source).use { countBytes(it) }) {
                "Copied file size did not verify"
            }
        }
    }

    private suspend fun deleteNode(node: Node): Boolean = when {
        node.file != null -> if (node.directory) node.file.deleteRecursively() else node.file.delete()
        node.document != null -> node.document.delete()
        else -> resolver.delete(node.uri, null, null) > 0
    }

    private fun resolveDocumentName(parent: DocumentFile, name: String, resolution: ConflictResolution): String {
        val existing = parent.listFiles().mapNotNull { it.name }.toSet()
        if (name !in existing) return name
        return when (resolution) {
            ConflictResolution.SKIP, ConflictResolution.REPLACE -> throw IllegalStateException("Destination already exists; SAF replace/skip is not supported")
            ConflictResolution.KEEP_BOTH -> uniqueName(name, existing)
        }
    }

    private fun resolveFile(parent: File, name: String, resolution: ConflictResolution): File {
        val original = File(parent, name)
        if (!original.exists()) return original
        return when (resolution) {
            ConflictResolution.SKIP, ConflictResolution.REPLACE -> throw IllegalStateException("Destination already exists; SAF replace/skip is not supported")
            ConflictResolution.KEEP_BOTH -> File(parent, uniqueName(name, parent.list()?.toSet().orEmpty()))
        }
    }

    private fun uniqueName(name: String, existing: Set<String>): String {
        val base = name.substringBeforeLast('.', name)
        val ext = if (name.contains('.')) ".${name.substringAfterLast('.')}" else ""
        var index = 1
        var candidate: String
        do { candidate = "$base ($index)$ext"; index++ } while (candidate in existing)
        return candidate
    }

    private fun document(uri: Uri): DocumentFile? = when {
        DocumentsContract.isTreeUri(uri) -> DocumentFile.fromTreeUri(context, uri)
        DocumentsContract.isDocumentUri(context, uri) -> DocumentFile.fromSingleUri(context, uri)
        else -> null
    }

    private fun isDestinationInsideSource(source: Node, destinationUri: Uri): Boolean {
        if (!source.directory) return false
        val sourceUri = source.document?.uri ?: return source.uri == destinationUri
        if (sourceUri.authority != destinationUri.authority) return false
        return try {
            val sourceId = DocumentsContract.getDocumentId(sourceUri)
            val destinationId = if (DocumentsContract.isTreeUri(destinationUri)) {
                DocumentsContract.getTreeDocumentId(destinationUri)
            } else DocumentsContract.getDocumentId(destinationUri)
            destinationId == sourceId || destinationId.startsWith("$sourceId/")
        } catch (_: IllegalArgumentException) {
            sourceUri == destinationUri
        }
    }

    private fun deleteDocumentTree(document: DocumentFile) {
        if (document.isDirectory) document.listFiles().forEach(::deleteDocumentTree)
        document.delete()
    }

    private suspend fun countBytes(input: java.io.InputStream): Long {
        var total = 0L
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            currentCoroutineContext().ensureActive()
            val read = input.read(buffer)
            if (read < 0) return total
            if (read > 0) total = Math.addExact(total, read.toLong())
        }
    }

    private fun toItem(doc: DocumentFile): StorageItem {
        val uri = doc.uri.toString()
        val name = doc.name ?: "(unnamed)"
        val mime = if (doc.isDirectory) "inode/directory" else doc.type ?: mimeOf(name)
        val capabilities = buildSet {
            if (doc.canRead()) add(FileCapability.CAN_READ)
            add(FileCapability.CAN_COPY)
            if (doc.canWrite()) {
                add(FileCapability.CAN_WRITE)
                add(FileCapability.CAN_DELETE)
                add(FileCapability.CAN_RENAME)
                add(FileCapability.CAN_MOVE)
            }
            if (!doc.isDirectory) add(FileCapability.CAN_SHARE)
        }
        return StorageItem(
            id = "saf_$uri", provider = StorageProviderType.LOCAL, name = name,
            path = uri, uriString = uri, mimeType = mime, extension = name.substringAfterLast('.', ""),
            size = if (doc.isDirectory) 0 else doc.length(), modifiedAt = doc.lastModified(),
            isDirectory = doc.isDirectory, thumbnailUri = if (doc.isDirectory) null else uri,
            capabilities = capabilities,
            category = StorageItem.resolveCategory(mime, name.substringAfterLast('.', ""), doc.isDirectory)
        )
    }

    private fun mimeOf(name: String): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
            ?: "application/octet-stream"

    private fun validName(name: String) = name.isNotBlank() && name != "." && name != ".." &&
        !name.contains('/') && !name.contains('\\')

    companion object {
        private const val PREFS = "glarry_saf_locations"
        private const val KEY_TREE_URI = "last_tree_uri"
    }
}
