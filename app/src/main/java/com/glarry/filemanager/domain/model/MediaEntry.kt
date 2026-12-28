package com.glarry.filemanager.domain.model

/** One photo or video that the full-screen viewer can show (local file or Google Drive). */
data class MediaEntry(
    val id: String,
    val name: String,
    val isVideo: Boolean,
    val localPath: String? = null,
    val localUri: String? = null,
    val driveFileId: String? = null,
    val driveAccount: String? = null,
    val thumbnailUrl: String? = null,
    val size: Long = 0L,
    val modifiedAt: Long = 0L
) {
    val isDrive: Boolean get() = driveFileId != null
}

fun StorageItem.toMediaEntry(): MediaEntry = MediaEntry(
    id = id,
    name = name,
    isVideo = category == FileCategory.VIDEOS,
    localPath = file?.absolutePath,
    localUri = if (provider == StorageProviderType.LOCAL) uriString else null,
    driveFileId = if (provider == StorageProviderType.GOOGLE_DRIVE) id.removePrefix("drive_") else null,
    driveAccount = accountId,
    thumbnailUrl = if (provider == StorageProviderType.GOOGLE_DRIVE) thumbnailUri else null,
    size = size,
    modifiedAt = modifiedAt
)

val StorageItem.isMedia: Boolean
    get() = !isDirectory && (category == FileCategory.IMAGES || category == FileCategory.VIDEOS)
