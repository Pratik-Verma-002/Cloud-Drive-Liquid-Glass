package com.glarry.filemanager

import android.database.Cursor
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.glarry.filemanager.data.local.db.AppDatabase
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppDatabaseMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java
    )

    @Test
    fun migrateVersion1To3PreservesExistingUserRows() {
        helper.createDatabase(TEST_DB, 1).apply {
            insertBaseRows(this)
            close()
        }

        helper.runMigrationsAndValidate(
            TEST_DB, 3, true, AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3
        ).use { db ->
            assertEquals(1, count(db.query("SELECT * FROM favorites WHERE id='fav-1'")))
            assertEquals(1, count(db.query("SELECT * FROM collections WHERE id='collection-1'")))
            assertEquals(1, count(db.query("SELECT * FROM collection_items WHERE itemId='item-1'")))
            assertEquals(1, count(db.query("SELECT * FROM recent_files WHERE id='recent-1'")))
            assertEquals(1, count(db.query("SELECT * FROM drive_accounts WHERE id='owner@example.test'")))
            assertEquals(0, count(db.query("SELECT * FROM transfers")))
            assertEquals(0, count(db.query("SELECT * FROM trash")))
            assertEquals(0, count(db.query("SELECT * FROM drive_sync_state")))
        }
    }

    @Test
    fun migrateVersion2To3PreservesTransferAndTrashRows() {
        helper.createDatabase(TEST_DB, 2).apply {
            insertBaseRows(this)
            execSQL("INSERT INTO transfers(id,name,direction,source,destination,mimeType,totalBytes,transferredBytes,status,createdAt,updatedAt) VALUES('transfer-1','photo.jpg','UPLOAD','content://picked','folder-1','image/jpeg',25,25,'COMPLETED',10,20)")
            execSQL("INSERT INTO trash(id,name,originalPath,trashPath,isDirectory,size,deletedAt) VALUES('trash-1','old.txt','/old.txt','/trash/old.txt',0,12,30)")
            close()
        }

        helper.runMigrationsAndValidate(TEST_DB, 3, true, AppDatabase.MIGRATION_2_3).use { db ->
            assertEquals(1, count(db.query("SELECT * FROM transfers WHERE id='transfer-1' AND totalBytes=25")))
            assertEquals(1, count(db.query("SELECT * FROM trash WHERE id='trash-1' AND originalPath='/old.txt'")))
            assertEquals(1, count(db.query("SELECT * FROM drive_accounts WHERE id='owner@example.test'")))
            assertEquals(0, count(db.query("SELECT * FROM drive_sync_state")))
            db.execSQL("INSERT INTO drive_sync_state(accountId,lastSyncedAt,indexedCount) VALUES('owner@example.test',42,1)")
            assertEquals(1, count(db.query("SELECT * FROM drive_sync_state WHERE accountId='owner@example.test'")))
        }
    }

    private fun insertBaseRows(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("INSERT INTO favorites(id,provider,pathOrUri,name,isDirectory,addedAt) VALUES('fav-1','LOCAL','/photo.jpg','photo.jpg',0,1)")
        db.execSQL("INSERT INTO collections(id,name,description,colorHex,createdAt) VALUES('collection-1','Trips','','#ffffff',2)")
        db.execSQL("INSERT INTO collection_items(collectionId,itemId,provider,pathOrUri,name,addedAt) VALUES('collection-1','item-1','LOCAL','/photo.jpg','photo.jpg',3)")
        db.execSQL("INSERT INTO recent_files(id,provider,pathOrUri,name,mimeType,size,openedAt) VALUES('recent-1','LOCAL','/photo.jpg','photo.jpg','image/jpeg',25,4)")
        db.execSQL("INSERT INTO drive_accounts(id,email,displayName,photoUrl,totalStorageBytes,usedStorageBytes,isActive,authStatus,lastSyncedAt) VALUES('owner@example.test','owner@example.test','Owner',NULL,1000,100,1,'AUTHENTICATED',5)")
    }

    private fun count(cursor: Cursor): Int = cursor.use { if (it.moveToFirst()) it.count else 0 }

    companion object { private const val TEST_DB = "glarry-migration-test" }
}
