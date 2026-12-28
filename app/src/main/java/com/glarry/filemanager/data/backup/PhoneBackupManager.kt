package com.glarry.filemanager.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.UUID
import java.util.concurrent.TimeUnit

data class PhoneBackupConfig(
    val id: String,
    val email: String,
    val treeUri: String?,
    val entireSharedStorage: Boolean,
    val parentId: String,
    val newFolderName: String?,
    val wifiOnly: Boolean,
    val organized: Boolean = true,
    val includeArchives: Boolean = true
)

/** Stores only job settings. File contents are streamed directly to Drive. */
class PhoneBackupManager(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("phone_backup_jobs", Context.MODE_PRIVATE)
    private val work get() = WorkManager.getInstance(app)

    fun canBackUpEntireStorage(): Boolean =
        Build.VERSION.SDK_INT >= 30 && Environment.isExternalStorageManager()

    fun retainTree(uri: Uri): Boolean = try {
        try {
            app.contentResolver.takePersistableUriPermission(uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        } catch (_: SecurityException) {
            app.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        true
    } catch (_: SecurityException) {
        false
    }

    fun start(
        email: String, treeUri: String?, entireStorage: Boolean, parentId: String,
        newFolderName: String?, wifiOnly: Boolean,
        organized: Boolean = true, includeArchives: Boolean = true
    ): UUID {
        require(entireStorage || treeUri != null)
        require(!entireStorage || canBackUpEntireStorage())
        val folderName = newFolderName?.trim()?.takeIf { it.isNotEmpty() }
            ?: if (organized) BackupRules.DEFAULT_BACKUP_FOLDER else null
        val config = PhoneBackupConfig(
            UUID.randomUUID().toString(), email, treeUri, entireStorage, parentId,
            folderName, wifiOnly, organized, includeArchives
        )
        check(prefs.edit().apply {
            putString("email_" + config.id, email)
            putString("tree_" + config.id, treeUri)
            putBoolean("entire_" + config.id, entireStorage)
            putString("parent_" + config.id, parentId)
            putString("folder_" + config.id, config.newFolderName)
            putBoolean("wifi_" + config.id, wifiOnly)
            putBoolean("organized_" + config.id, organized)
            putBoolean("archives_" + config.id, includeArchives)
            putString("last_config", config.id)
        }.commit()) { "Could not save backup settings" }
        return enqueue(config)
    }

    fun config(id: String): PhoneBackupConfig? {
        val email = prefs.getString("email_" + id, null) ?: return null
        val parent = prefs.getString("parent_" + id, null) ?: return null
        return PhoneBackupConfig(
            id, email, prefs.getString("tree_" + id, null),
            prefs.getBoolean("entire_" + id, false), parent,
            prefs.getString("folder_" + id, null),
            prefs.getBoolean("wifi_" + id, false),
            prefs.getBoolean("organized_" + id, true),
            prefs.getBoolean("archives_" + id, true)
        )
    }

    fun lastConfig(): PhoneBackupConfig? = prefs.getString("last_config", null)?.let(::config)
    fun lastWorkId(): UUID? = prefs.getString("last_work", null)?.let {
        runCatching { UUID.fromString(it) }.getOrNull()
    }

    fun resume(config: PhoneBackupConfig): UUID = enqueue(config)

    private fun enqueue(config: PhoneBackupConfig): UUID {
        val request = OneTimeWorkRequestBuilder<PhoneBackupWorker>()
            .setInputData(workDataOf(PhoneBackupWorker.KEY_JOB to config.id))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(
                if (config.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED
            ).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()
        work.enqueueUniqueWork("phone-backup-" + config.id, ExistingWorkPolicy.REPLACE, request)
        prefs.edit().putString("last_work", request.id.toString()).apply()
        return request.id
    }

    fun info(id: UUID) = work.getWorkInfoByIdFlow(id)
    fun cancel(id: UUID) = work.cancelWorkById(id)
}
