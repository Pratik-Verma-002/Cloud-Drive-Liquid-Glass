package com.glarry.filemanager.data.local

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Runs MediaStore's user-confirmed trash operations through the hosting activity. */
object MediaTrashRequests {
    private val mutex = Mutex()
    private var launch: ((PendingIntent) -> Unit)? = null
    private var pending: CompletableDeferred<Boolean>? = null

    fun attach(launcher: (PendingIntent) -> Unit) { launch = launcher }
    fun detach() {
        launch = null
        pending?.complete(false)
        pending = null
    }
    fun onResult(resultCode: Int) { pending?.complete(resultCode == Activity.RESULT_OK) }

    suspend fun request(context: Context, uri: Uri, trashed: Boolean?, delete: Boolean = false): Boolean =
        requestBatch(context, listOf(uri), trashed, delete)

    suspend fun requestBatch(context: Context, uris: List<Uri>, trashed: Boolean?, delete: Boolean = false): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        val valid = uris.filter { it.authority == MediaStore.AUTHORITY }
        if (valid.isEmpty()) return false
        return mutex.withLock {
            withContext(Dispatchers.Main.immediate) {
                val launcher = launch ?: return@withContext false
                val intent = try {
                    if (delete) MediaStore.createDeleteRequest(context.contentResolver, valid)
                    else MediaStore.createTrashRequest(context.contentResolver, valid, trashed == true)
                } catch (_: Exception) {
                    return@withContext false
                }
                val result = CompletableDeferred<Boolean>()
                pending = result
                try {
                    launcher(intent)
                    result.await()
                } finally {
                    if (pending === result) pending = null
                }
            }
        }
    }
}
