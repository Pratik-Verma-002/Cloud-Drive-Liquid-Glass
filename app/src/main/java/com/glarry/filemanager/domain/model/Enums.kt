package com.glarry.filemanager.domain.model

enum class StorageProviderType {
    LOCAL,
    GOOGLE_DRIVE
}

enum class FileCategory {
    ALL,
    IMAGES,
    VIDEOS,
    AUDIO,
    DOCUMENTS,
    ARCHIVES,
    APK,
    CODE,
    OTHERS
}

enum class FileSortField {
    NAME,
    DATE_MODIFIED,
    SIZE,
    TYPE
}

enum class SortDirection {
    ASCENDING,
    DESCENDING
}

enum class FileCapability {
    CAN_READ,
    CAN_WRITE,
    CAN_DELETE,
    CAN_RENAME,
    CAN_COPY,
    CAN_MOVE,
    CAN_SHARE,
    CAN_EXTRACT,
    CAN_UPLOAD,
    CAN_DOWNLOAD
}

enum class SyncStatus {
    LOCAL_ONLY,
    CLOUD_ONLY,
    SYNCED,
    PENDING_UPLOAD,
    PENDING_DOWNLOAD,
    ERROR
}

enum class AuthStatus {
    NOT_AUTHENTICATED,
    AUTHENTICATED,
    NEEDS_REAUTH,
    ERROR
}

enum class TransferDirection {
    UPLOAD,
    DOWNLOAD,
    LOCAL_COPY,
    LOCAL_MOVE
}

enum class TransferStatus {
    QUEUED,
    RUNNING,
    COMPLETED,
    FAILED,
    CANCELLED,
    PAUSED
}

enum class ConflictResolution {
    SKIP,
    REPLACE,
    KEEP_BOTH
}
