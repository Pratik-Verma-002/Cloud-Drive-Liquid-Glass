package com.glarry.filemanager.domain.model

import java.io.File

data class StorageItem(
    val id: String,
    val provider: StorageProviderType,
    val accountId: String? = null,
    val parentId: String? = null,
    val name: String,
    val path: String,
    val uriString: String,
    val mimeType: String,
    val extension: String,
    val size: Long,
    val modifiedAt: Long,
    val createdAt: Long = modifiedAt,
    val isDirectory: Boolean,
    val thumbnailUri: String? = null,
    val isFavorite: Boolean = false,
    val capabilities: Set<FileCapability> = defaultCapabilities(provider, isDirectory),
    val syncStatus: SyncStatus = if (provider == StorageProviderType.LOCAL) SyncStatus.LOCAL_ONLY else SyncStatus.CLOUD_ONLY,
    val category: FileCategory = resolveCategory(mimeType, extension, isDirectory),
    val childCount: Int = 0,
    val relativePath: String? = null
) {
    val file: File?
        get() = if (provider == StorageProviderType.LOCAL && path.isNotBlank() &&
            !path.startsWith("content://", ignoreCase = true) && !path.startsWith("file://", ignoreCase = true)
        ) File(path) else null

    val hasContentUri: Boolean
        get() = provider == StorageProviderType.LOCAL && uriString.startsWith("content://", ignoreCase = true)

    val isAudio: Boolean
        get() = !isDirectory && category == FileCategory.AUDIO

    val isApk: Boolean
        get() = !isDirectory && (extension.equals("apk", true) || mimeType == "application/vnd.android.package-archive")

    val isHtml: Boolean
        get() = !isDirectory && (extension.lowercase() in HTML_EXTENSIONS || mimeType == "text/html" || mimeType == "image/svg+xml")

    val isMarkdown: Boolean
        get() = !isDirectory && (extension.lowercase() in MARKDOWN_EXTENSIONS || mimeType == "text/markdown")

    val isCodeOrText: Boolean
        get() = !isDirectory && (
            extension.lowercase() in CODE_EXTENSIONS ||
                mimeType.startsWith("text/") ||
                mimeType == "application/json" ||
                mimeType == "application/xml" ||
                mimeType == "application/javascript" ||
                mimeType == "image/svg+xml"
            )

    val displayFolder: String
        get() {
            relativePath?.trim('/')?.takeIf { it.isNotBlank() }?.let { return it }
            if (path.startsWith("content://", ignoreCase = true)) return "Device"
            return path.substringBeforeLast('/', "").substringAfterLast('/', "")
        }

    companion object {
        val AUDIO_EXTENSIONS = setOf(
            "mp3", "wav", "flac", "aac", "ogg", "m4a", "opus", "wma", "amr", "m4b", "mid", "midi"
        )
        val VIDEO_EXTENSIONS = setOf(
            "mp4", "mkv", "webm", "avi", "mov", "3gp", "flv", "m4v", "ts"
        )
        val HTML_EXTENSIONS = setOf("html", "htm", "xhtml", "svg")
        val MARKDOWN_EXTENSIONS = setOf("md", "markdown", "mdown", "mkd")
        val CODE_EXTENSIONS = setOf(
            "kt", "kts", "java", "py", "js", "mjs", "cjs", "jsx", "ts", "tsx",
            "html", "htm", "xhtml", "svg", "css", "scss", "sass", "less",
            "xml", "json", "jsonc", "yaml", "yml", "toml",
            "md", "markdown", "mdown", "mkd",
            "sh", "bash", "zsh", "bat", "ps1",
            "c", "cpp", "cc", "h", "hpp",
            "go", "rs", "rb", "php", "sql", "dart", "swift", "r", "vue", "svelte",
            "gradle", "properties", "env", "ini", "cfg", "conf", "log", "txt", "csv"
        )

        fun defaultCapabilities(provider: StorageProviderType, isDirectory: Boolean): Set<FileCapability> {
            return if (provider == StorageProviderType.LOCAL) {
                setOf(
                    FileCapability.CAN_READ,
                    FileCapability.CAN_WRITE,
                    FileCapability.CAN_DELETE,
                    FileCapability.CAN_RENAME,
                    FileCapability.CAN_COPY,
                    FileCapability.CAN_MOVE,
                    FileCapability.CAN_SHARE,
                    FileCapability.CAN_UPLOAD
                )
            } else {
                setOf(
                    FileCapability.CAN_READ,
                    FileCapability.CAN_WRITE,
                    FileCapability.CAN_DELETE,
                    FileCapability.CAN_RENAME,
                    FileCapability.CAN_DOWNLOAD,
                    FileCapability.CAN_SHARE
                )
            }
        }

        fun resolveCategory(mimeType: String, extension: String, isDirectory: Boolean): FileCategory {
            if (isDirectory) return FileCategory.ALL
            val ext = extension.lowercase()
            return when {
                mimeType.startsWith("image/") || ext in listOf("jpg", "jpeg", "png", "webp", "gif", "svg", "bmp", "heic") -> FileCategory.IMAGES
                mimeType.startsWith("video/") || ext in listOf("mp4", "mkv", "webm", "avi", "mov", "3gp", "flv") -> FileCategory.VIDEOS
                mimeType.startsWith("audio/") || ext in AUDIO_EXTENSIONS -> FileCategory.AUDIO
                ext in listOf("kt", "kts", "java", "py", "js", "ts", "html", "css", "xml", "json", "md", "sh", "c", "cpp", "h", "gradle") -> FileCategory.CODE
                mimeType == "application/pdf" || ext == "pdf" -> FileCategory.DOCUMENTS
                mimeType.startsWith("text/") || ext in listOf("txt", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "csv", "rtf", "odt", "ods", "odp", "epub") -> FileCategory.DOCUMENTS
                ext in listOf("zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz") -> FileCategory.ARCHIVES
                ext == "apk" || mimeType == "application/vnd.android.package-archive" -> FileCategory.APK
                else -> FileCategory.OTHERS
            }
        }
    }
}
