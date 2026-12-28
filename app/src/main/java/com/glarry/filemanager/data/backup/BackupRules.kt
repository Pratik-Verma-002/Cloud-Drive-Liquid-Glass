package com.glarry.filemanager.data.backup

import java.security.MessageDigest

enum class BackupCategory(val folderName: String) {
    SCREENSHOTS("Screenshots"),
    IMAGES("Images"),
    VIDEOS("Videos"),
    MUSIC("Music"),
    PDFS("PDFs"),
    DOCS("Docs"),
    APPS("Apps"),
    ARCHIVES("Archives")
}

object BackupRules {
    const val DEFAULT_BACKUP_FOLDER = "Backup Data"

    private val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "heif", "bmp", "dng", "raw", "svg")
    private val VIDEO_EXTS = setOf("mp4", "mkv", "webm", "avi", "mov", "3gp", "flv", "m4v")
    private val AUDIO_EXTS = setOf("mp3", "wav", "flac", "aac", "ogg", "m4a", "opus", "wma", "amr", "m4b", "mid", "midi")
    private val DOC_EXTS = setOf(
        "doc", "docx", "xls", "xlsx", "ppt", "pptx",
        "txt", "csv", "rtf", "odt", "ods", "odp", "epub", "md"
    )
    private val APP_EXTS = setOf("apk", "xapk", "apks")
    private val ARCHIVE_EXTS = setOf("zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "xz")

    fun operationId(job: String, sourceKey: String): String =
        MessageDigest.getInstance("SHA-256").digest(("$job:$sourceKey").toByteArray())
            .joinToString("") { "%02x".format(it.toInt() and 255) }

    fun matchesCopy(expectedMd5: String, expectedSize: Long, remoteMd5: String?, remoteSize: Long?): Boolean =
        expectedMd5.isNotBlank() && remoteMd5 != null && remoteSize != null &&
            expectedMd5.equals(remoteMd5, ignoreCase = true) &&
            (expectedSize < 0 || expectedSize == remoteSize)

    /** Returns true for protected Android dirs, hidden dot-folders/files, trash, and caches. */
    fun shouldSkipPath(relativePath: String): Boolean {
        val normalized = relativePath.replace('\\', '/').trimStart('/')
        if (normalized.isEmpty()) return false
        val segments = normalized.split('/').filter { it.isNotEmpty() }
        if (segments.any { it.startsWith('.') }) return true
        val lower = normalized.lowercase()
        if (lower == "android/data" || lower.startsWith("android/data/")) return true
        if (lower == "android/obb" || lower.startsWith("android/obb/")) return true
        if (lower == "android/obj" || lower.startsWith("android/obj/")) return true
        if (lower.startsWith("lost.dir/") || lower == "lost.dir") return true
        return false
    }

    /** Classifies a file into its Backup Data subfolder, or null if it should be skipped. */
    fun classify(
        name: String,
        mimeType: String = "",
        relativePath: String = "",
        includeArchives: Boolean = true
    ): BackupCategory? {
        if (shouldSkipPath(relativePath) || name.startsWith('.')) return null
        val ext = name.substringAfterLast('.', "").lowercase()
        val mime = mimeType.lowercase()
        val pathLower = "$relativePath/$name".replace('\\', '/').lowercase()
        val isImage = mime.startsWith("image/") || ext in IMAGE_EXTS
        return when {
            isImage && pathLower.contains("screenshot") -> BackupCategory.SCREENSHOTS
            isImage -> BackupCategory.IMAGES
            mime.startsWith("video/") || ext in VIDEO_EXTS -> BackupCategory.VIDEOS
            mime.startsWith("audio/") || ext in AUDIO_EXTS -> BackupCategory.MUSIC
            mime == "application/pdf" || ext == "pdf" -> BackupCategory.PDFS
            ext in APP_EXTS || mime == "application/vnd.android.package-archive" -> BackupCategory.APPS
            includeArchives && (ext in ARCHIVE_EXTS || mime == "application/zip" || mime == "application/x-zip-compressed") ->
                BackupCategory.ARCHIVES
            ext in DOC_EXTS || mime == "text/plain" || mime == "application/msword" ||
                mime.startsWith("application/vnd.openxmlformats-officedocument.") -> BackupCategory.DOCS
            else -> null
        }
    }
}
