package com.glarry.filemanager.data.drive

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.Manifest
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.glarry.filemanager.GlarryApp
import com.glarry.filemanager.MainActivity
import com.glarry.filemanager.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeout
import java.io.IOException

/**
 * Keeps a full Drive index fresh in the background. It is constrained to a connected
 * network, so a manual "Sync now" tapped while offline runs as soon as internet returns.
 */
class DriveSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        const val CHANNEL_ID = "glarry_drive_sync"
        private const val NOTIFICATION_ID = 7301
    }

    override suspend fun getForegroundInfo(): ForegroundInfo =
        foregroundInfo(notification("Syncing Google Drive", "Preparing your offline index…", 0, 0, true))

    override suspend fun doWork(): Result {
        val account = inputData.getString(DriveSyncManager.KEY_ACCOUNT) ?: return Result.failure()
        val full = inputData.getBoolean(DriveSyncManager.KEY_FULL, false)
        val app = applicationContext as? GlarryApp ?: return Result.failure()

        // Do NOT promote background index syncs to a dataSync foreground service:
        // Android 15+ enforces a strict 6h/day dataSync FGS timeout and kills the app
        // with ForegroundServiceDidNotStopInTimeException when background workers hold it.
        var lastUpdate = 0L
        val result = try {
            withTimeout(10L * 60_000L) {
                app.container.driveSyncManager.runSync(account, full) { loaded ->
                    val now = System.currentTimeMillis()
                    if (now - lastUpdate >= 700L) {
                        lastUpdate = now
                        // Fire-and-forget; progress must never block indexing.
                        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                            ContextCompat.checkSelfPermission(
                                applicationContext,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                        ) {
                            try {
                                NotificationManagerCompat.from(applicationContext).notify(
                                    NOTIFICATION_ID,
                                    notification(
                                        "Syncing Google Drive",
                                        "$loaded files indexed",
                                        loaded,
                                        0,
                                        true
                                    )
                                )
                            } catch (e: SecurityException) {
                                // Sync remains valid when notifications are denied by the user or OS.
                            }
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            kotlin.Result.failure(e)
        }

        result.onSuccess { count ->
            notify(
                notification(
                    "Drive sync complete",
                    "$count files available offline",
                    count,
                    count,
                    false
                )
            )
        }.onFailure { error ->
            notify(
                notification(
                    "Drive sync paused",
                    DriveAuth.friendlyMessage(error),
                    0,
                    0,
                    false
                )
            )
        }

        return if (result.isSuccess) {
            Result.success()
        } else {
            val error = result.exceptionOrNull()
            when {
                error is DriveConsentRequired || error is DriveReauthRequired -> Result.failure()
                error is IOException -> Result.retry()
                else -> Result.failure()
            }
        }
    }

    private fun foregroundInfo(notification: Notification): ForegroundInfo =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }

    private fun notification(
        title: String,
        text: String,
        progress: Int,
        max: Int,
        ongoing: Boolean
    ): Notification {
        createChannel()
        val openApp = PendingIntent.getActivity(
            applicationContext,
            0,
            Intent(applicationContext, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openApp)
            .setOnlyAlertOnce(true)
            .setOngoing(ongoing)
            .setAutoCancel(!ongoing)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
        if (max > 0) {
            builder.setProgress(max, progress, false)
        } else if (ongoing) {
            builder.setProgress(0, 0, true)
        }
        return builder.build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Drive sync",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps your Google Drive index available offline"
                setShowBadge(false)
            }
        )
    }

    private fun notify(notification: Notification) {
        try {
            NotificationManagerCompat.from(applicationContext).notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            // Notification permission was denied; sync still completed.
        }
    }
}
