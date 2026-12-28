package com.glarry.filemanager.data.backup

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.net.Uri
import android.provider.DocumentsContract
import com.glarry.filemanager.data.drive.GoogleDriveProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.security.MessageDigest

data class BackupReceipt(
    val id: String, val job: String, val email: String, val name: String,
    val source: String, val isUri: Boolean, val remoteId: String, val md5: String, val size: Long
)

/** Small records of verified copies, never file contents. */
class BackupReceipts(context: Context) : SQLiteOpenHelper(
    context.applicationContext, "phone_backup_receipts.db", null, 1
) {
    private val app = context.applicationContext

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE receipts (
            id TEXT PRIMARY KEY, job TEXT NOT NULL, email TEXT NOT NULL, name TEXT NOT NULL,
            source TEXT NOT NULL, is_uri INTEGER NOT NULL, remote_id TEXT NOT NULL,
            md5 TEXT NOT NULL, size INTEGER NOT NULL)""")
        db.execSQL("CREATE INDEX receipts_job ON receipts(job)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("No receipt migration from $oldVersion to $newVersion")
    }

    fun save(receipt: BackupReceipt) {
        val values = ContentValues().apply {
            put("id", receipt.id); put("job", receipt.job); put("email", receipt.email)
            put("name", receipt.name); put("source", receipt.source)
            put("is_uri", if (receipt.isUri) 1 else 0); put("remote_id", receipt.remoteId)
            put("md5", receipt.md5); put("size", receipt.size)
        }
        writableDatabase.insertWithOnConflict("receipts", null, values, SQLiteDatabase.CONFLICT_REPLACE)
            .also { check(it != -1L) { "Could not save backup receipt" } }
    }

    fun find(id: String): BackupReceipt? =
        readableDatabase.rawQuery(
            "SELECT id,job,email,name,source,is_uri,remote_id,md5,size FROM receipts WHERE id=? LIMIT 1",
            arrayOf(id)
        ).use { cursor ->
            if (!cursor.moveToFirst()) null
            else BackupReceipt(
                cursor.getString(0), cursor.getString(1), cursor.getString(2),
                cursor.getString(3), cursor.getString(4), cursor.getInt(5) != 0,
                cursor.getString(6), cursor.getString(7), cursor.getLong(8)
            )
        }

    fun page(job: String, offset: Int, limit: Int = 100): List<BackupReceipt> =
        readableDatabase.rawQuery(
            "SELECT id,job,email,name,source,is_uri,remote_id,md5,size FROM receipts WHERE job=? ORDER BY id LIMIT ? OFFSET ?",
            arrayOf(job, limit.toString(), offset.toString())
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(BackupReceipt(cursor.getString(0), cursor.getString(1),
                    cursor.getString(2), cursor.getString(3), cursor.getString(4), cursor.getInt(5) != 0,
                    cursor.getString(6), cursor.getString(7), cursor.getLong(8)))
            }
        }

    /** Deletes only a user-selected original after checking the current local and remote contents. */
    suspend fun deleteOriginal(receipt: BackupReceipt, provider: GoogleDriveProvider): Result<Unit> =
        withContext(Dispatchers.IO) {
            try {
                val remote = provider.getBackupFile(receipt.email, receipt.remoteId).getOrThrow()
                check(remote.trashed != true && remote.md5Checksum.equals(receipt.md5, true) &&
                    remote.getSize() == receipt.size) { "Drive copy changed or is unavailable" }
                val file = if (receipt.isUri) null else File(receipt.source)
                if (file != null) check(file.isFile && !Files.isSymbolicLink(file.toPath())) {
                    "Original is unavailable or is no longer a regular file"
                }
                val uri = if (receipt.isUri) Uri.parse(receipt.source) else null
                val input = file?.inputStream() ?: uri?.let { app.contentResolver.openInputStream(it) }
                    ?: error("Cannot read original")
                val (hash, size) = input.use { digest(it) }
                check(hash.equals(receipt.md5, true) && size == receipt.size) {
                    "Original changed since backup"
                }
                currentCoroutineContext().ensureActive()
                val deleted = if (file != null) file.delete()
                else DocumentsContract.deleteDocument(app.contentResolver, requireNotNull(uri))
                check(deleted) { "Android did not allow deleting this original" }
                writableDatabase.delete("receipts", "id=?", arrayOf(receipt.id))
                Result.success(Unit)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { Result.failure(e) }
        }

    private suspend fun digest(input: InputStream): Pair<String, Long> {
        val md5 = MessageDigest.getInstance("MD5")
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var size = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val count = input.read(buffer)
            if (count < 0) break
            if (count > 0) { md5.update(buffer, 0, count); size += count }
        }
        return md5.digest().joinToString("") { "%02x".format(it.toInt() and 255) } to size
    }
}
