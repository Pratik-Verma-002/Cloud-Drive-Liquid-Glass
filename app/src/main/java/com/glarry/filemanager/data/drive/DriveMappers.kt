package com.glarry.filemanager.data.drive

import com.glarry.filemanager.data.local.db.DriveIndexEntity
import com.glarry.filemanager.domain.model.StorageItem
import com.glarry.filemanager.domain.model.StorageProviderType

fun DriveIndexEntity.toStorageItem(): StorageItem = StorageItem(
    id = "drive_$fileId",
    provider = StorageProviderType.GOOGLE_DRIVE,
    accountId = accountId,
    parentId = parentId,
    name = name,
    path = "Google Drive/$name",
    uriString = "gdrive://$fileId",
    mimeType = mimeType,
    extension = extension,
    size = size,
    modifiedAt = modifiedAt,
    createdAt = createdAt,
    isDirectory = isFolder,
    thumbnailUri = thumbnailLink,
    isFavorite = isStarred
)

fun DriveIndexEntry.toEntity(accountId: String, now: Long = System.currentTimeMillis()): DriveIndexEntity =
    DriveIndexEntity(
        accountId = accountId,
        fileId = fileId,
        parentId = parentId,
        name = name,
        mimeType = mimeType,
        extension = extension,
        size = size,
        modifiedAt = modifiedAt,
        createdAt = createdAt,
        thumbnailLink = thumbnailLink,
        isFolder = isFolder,
        isTrashed = isTrashed,
        isStarred = isStarred,
        isShared = isShared,
        webViewLink = webViewLink,
        syncedAt = now
    )
