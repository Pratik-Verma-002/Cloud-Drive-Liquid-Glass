package com.glarry.filemanager.data.local.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.glarry.filemanager.domain.model.TransferStatus

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val id: String,
    val provider: String,
    val pathOrUri: String,
    val name: String,
    val isDirectory: Boolean,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "collections")
data class CollectionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String = "",
    val colorHex: String = "#1A73E8",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "collection_items", primaryKeys = ["collectionId", "itemId"])
data class CollectionItemEntity(
    val collectionId: String,
    val itemId: String,
    val provider: String,
    val pathOrUri: String,
    val name: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "recent_files")
data class RecentFileEntity(
    @PrimaryKey val id: String,
    val provider: String,
    val pathOrUri: String,
    val name: String,
    val mimeType: String,
    val size: Long,
    val openedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "drive_accounts")
data class DriveAccountEntity(
    @PrimaryKey val id: String, // email
    val email: String,
    val displayName: String,
    val photoUrl: String? = null,
    val totalStorageBytes: Long = 0L,
    val usedStorageBytes: Long = 0L,
    val isActive: Boolean = false,
    val authStatus: String = "AUTHENTICATED",
    val lastSyncedAt: Long = System.currentTimeMillis()
)

/** One row per background transfer. Tokens are never stored here. */
@Entity(tableName = "transfers")
data class TransferEntity(
    @PrimaryKey val id: String,
    val name: String,
    val direction: String,
    val source: String,
    val destination: String,
    val accountId: String? = null,
    val mimeType: String = "application/octet-stream",
    val totalBytes: Long = 0L,
    val transferredBytes: Long = 0L,
    val status: String = TransferStatus.QUEUED.name,
    val errorMessage: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

/** Metadata for files moved to the on-device trash. */
@Entity(tableName = "trash")
data class TrashEntity(
    @PrimaryKey val id: String,
    val name: String,
    val originalPath: String,
    val trashPath: String,
    val isDirectory: Boolean,
    val size: Long,
    val deletedAt: Long = System.currentTimeMillis()
)

/**
 * Offline index of one Google Drive account. Only metadata is stored here; file
 * contents stay in Drive until the user opens or downloads them.
 */
@Entity(
    tableName = "drive_index",
    primaryKeys = ["accountId", "fileId"],
    indices = [
        Index("accountId"),
        Index("parentId"),
        Index(value = ["accountId", "isTrashed"])
    ]
)
data class DriveIndexEntity(
    val accountId: String,
    val fileId: String,
    val parentId: String? = null,
    val name: String,
    val mimeType: String,
    val extension: String,
    val size: Long,
    val modifiedAt: Long,
    val createdAt: Long,
    val thumbnailLink: String? = null,
    val isFolder: Boolean = false,
    val isTrashed: Boolean = false,
    val isStarred: Boolean = false,
    val isShared: Boolean = false,
    val webViewLink: String? = null,
    val syncedAt: Long = System.currentTimeMillis()
)

/** Per-account sync bookmark. A null [changesToken] means a full sync is required. */
@Entity(tableName = "drive_sync_state")
data class DriveSyncStateEntity(
    @PrimaryKey val accountId: String,
    val lastSyncedAt: Long = 0L,
    val changesToken: String? = null,
    val indexedCount: Int = 0,
    val lastError: String? = null
)
