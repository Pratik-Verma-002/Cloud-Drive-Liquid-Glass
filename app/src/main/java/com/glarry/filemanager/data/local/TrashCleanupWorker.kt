package com.glarry.filemanager.data.local

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.glarry.filemanager.GlarryApp
import kotlinx.coroutines.CancellationException

/**
 * Daily housekeeping so Trash never grows forever. Runs without a notification and
 * only removes entries whose 30-day window has expired.
 */
class TrashCleanupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        const val UNIQUE_NAME = "glarry-trash-cleanup"
    }

    override suspend fun doWork(): Result {
        val app = applicationContext as? GlarryApp ?: return Result.success()
        return try {
            app.container.trashManager.purgeExpired(30)
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
