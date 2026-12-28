package com.glarry.filemanager.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FavoriteEntity::class,
        CollectionEntity::class,
        CollectionItemEntity::class,
        RecentFileEntity::class,
        DriveAccountEntity::class,
        TransferEntity::class,
        TrashEntity::class,
        DriveIndexEntity::class,
        DriveSyncStateEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun collectionDao(): CollectionDao
    abstract fun recentFileDao(): RecentFileDao
    abstract fun driveAccountDao(): DriveAccountDao
    abstract fun transferDao(): TransferDao
    abstract fun trashDao(): TrashDao
    abstract fun driveIndexDao(): DriveIndexDao
    abstract fun driveSyncStateDao(): DriveSyncStateDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `transfers` (" +
                        "`id` TEXT NOT NULL, `name` TEXT NOT NULL, `direction` TEXT NOT NULL, " +
                        "`source` TEXT NOT NULL, `destination` TEXT NOT NULL, `accountId` TEXT, " +
                        "`mimeType` TEXT NOT NULL, `totalBytes` INTEGER NOT NULL, " +
                        "`transferredBytes` INTEGER NOT NULL, `status` TEXT NOT NULL, " +
                        "`errorMessage` TEXT, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `trash` (" +
                        "`id` TEXT NOT NULL, `name` TEXT NOT NULL, `originalPath` TEXT NOT NULL, " +
                        "`trashPath` TEXT NOT NULL, `isDirectory` INTEGER NOT NULL, " +
                        "`size` INTEGER NOT NULL, `deletedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                )
            }
        }

        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `drive_index` (" +
                        "`accountId` TEXT NOT NULL, `fileId` TEXT NOT NULL, `parentId` TEXT, " +
                        "`name` TEXT NOT NULL, `mimeType` TEXT NOT NULL, `extension` TEXT NOT NULL, " +
                        "`size` INTEGER NOT NULL, `modifiedAt` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, `thumbnailLink` TEXT, " +
                        "`isFolder` INTEGER NOT NULL, `isTrashed` INTEGER NOT NULL, " +
                        "`isStarred` INTEGER NOT NULL, `isShared` INTEGER NOT NULL, " +
                        "`webViewLink` TEXT, `syncedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`accountId`, `fileId`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_drive_index_accountId` " +
                        "ON `drive_index` (`accountId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_drive_index_parentId` " +
                        "ON `drive_index` (`parentId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_drive_index_accountId_isTrashed` " +
                        "ON `drive_index` (`accountId`, `isTrashed`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `drive_sync_state` (" +
                        "`accountId` TEXT NOT NULL, `lastSyncedAt` INTEGER NOT NULL, " +
                        "`changesToken` TEXT, `indexedCount` INTEGER NOT NULL, " +
                        "`lastError` TEXT, PRIMARY KEY(`accountId`))"
                )
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "glarry_database"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
