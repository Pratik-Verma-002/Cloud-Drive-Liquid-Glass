package com.glarry.filemanager.data.drive

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.glarry.filemanager.GlarryApp
import com.glarry.filemanager.data.local.db.AppDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.util.concurrent.TimeUnit

/** Optional, bounded thumbnail cache. Full Drive files are never saved here. */
object OfflinePreviews {
    private const val TAG = "drive-offline-previews"
    @Volatile private var imageLoader: ImageLoader? = null

    fun enabled(context: Context): Boolean =
        context.getSharedPreferences(TAG, Context.MODE_PRIVATE).getBoolean("enabled", false)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(TAG, Context.MODE_PRIVATE).edit().putBoolean("enabled", enabled).apply()
        if (!enabled) {
            WorkManager.getInstance(context).cancelAllWorkByTag(TAG)
            loader(context).diskCache?.clear()
            loader(context).memoryCache?.clear()
        }
    }

    fun loader(context: Context): ImageLoader = imageLoader ?: synchronized(this) {
        imageLoader ?: ImageLoader.Builder(context.applicationContext)
            .diskCache {
                DiskCache.Builder().directory(context.applicationContext.cacheDir.resolve("drive_previews"))
                    .maxSizeBytes(50L * 1024 * 1024).build()
            }
            .memoryCache { MemoryCache.Builder(context.applicationContext).maxSizeBytes(8 * 1024 * 1024).build() }
            .respectCacheHeaders(false)
            .build().also { imageLoader = it }
    }

    fun key(account: String, fileId: String, modifiedAt: Long) = "$account:$fileId:$modifiedAt"

    fun schedule(context: Context, account: String) {
        if (!enabled(context)) return
        val request = OneTimeWorkRequestBuilder<PreviewWorker>()
            .setInputData(workDataOf("account" to account))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).build())
            .addTag(TAG).build()
        WorkManager.getInstance(context).enqueueUniqueWork("$TAG-$account", ExistingWorkPolicy.KEEP, request)
    }
}

class PreviewWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val account = inputData.getString("account") ?: return Result.failure()
        if (!OfflinePreviews.enabled(applicationContext)) return Result.success()
        return try {
            val app = applicationContext as GlarryApp
            val token = app.container.repository.accountManager.getToken(account)
            val dao = AppDatabase.getInstance(applicationContext).driveIndexDao()
            val loader = OfflinePreviews.loader(applicationContext)
            var offset = 0
            while (OfflinePreviews.enabled(applicationContext)) {
                currentCoroutineContext().ensureActive()
                val page = dao.previewPage(account, offset, 100)
                if (page.isEmpty()) break
                for (entry in page) {
                    currentCoroutineContext().ensureActive()
                    if (!OfflinePreviews.enabled(applicationContext)) break
                    val url = entry.thumbnailLink ?: continue
                    val request = ImageRequest.Builder(applicationContext).data(url)
                        .addHeader("Authorization", "Bearer $token")
                        .diskCacheKey(OfflinePreviews.key(account, entry.fileId, entry.modifiedAt))
                        .memoryCachePolicy(CachePolicy.DISABLED).size(300).build()
                    val result = loader.execute(request)
                    if (result !is SuccessResult && runAttemptCount < 2) return Result.retry()
                }
                offset += page.size
            }
            Result.success()
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { if (runAttemptCount < 2) Result.retry() else Result.failure() }
    }
}
