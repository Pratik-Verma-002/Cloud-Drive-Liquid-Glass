package com.glarry.filemanager.data.apps

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import androidx.core.content.pm.PackageInfoCompat
import com.glarry.filemanager.data.local.LocalStorageProvider
import com.glarry.filemanager.data.local.TrashManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

enum class AppSource { INSTALLED, SYSTEM, APK_FILE }

enum class ApkStatus { NOT_INSTALLED, UPDATE_AVAILABLE, INSTALLED, OLDER_VERSION }

data class AppEntry(
    val key: String,
    val label: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val sizeBytes: Long,
    val updatedAt: Long,
    val source: AppSource,
    val apkPath: String?,
    val apkUri: String? = null,
    val apkStatus: ApkStatus? = null,
    val installedVersionName: String? = null
)

data class AppsSnapshot(
    val installed: List<AppEntry>,
    val system: List<AppEntry>,
    val apkFiles: List<AppEntry>
) {
    /** Downloaded APKs that are not on the phone yet (or newer than what is installed). */
    val notInstalled: List<AppEntry>
        get() = apkFiles.filter {
            it.apkStatus == ApkStatus.NOT_INSTALLED || it.apkStatus == ApkStatus.UPDATE_AVAILABLE
        }
}

class AppsProvider(private val context: Context) {

    private val pm: PackageManager = context.packageManager

    @Suppress("DEPRECATION")
    suspend fun load(): AppsSnapshot = withContext(Dispatchers.IO) {
        val installed = ArrayList<AppEntry>()
        val system = ArrayList<AppEntry>()
        val versions = HashMap<String, Pair<Long, String>>()

        for (pi in pm.getInstalledPackages(0)) {
            val ai = pi.applicationInfo ?: continue
            val code = PackageInfoCompat.getLongVersionCode(pi)
            val vName = pi.versionName ?: ""
            versions[pi.packageName] = code to vName

            val isPureSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0 &&
                (ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0

            val entry = AppEntry(
                key = "app_${pi.packageName}",
                label = ai.loadLabel(pm).toString(),
                packageName = pi.packageName,
                versionName = vName,
                versionCode = code,
                sizeBytes = apkSize(ai),
                updatedAt = pi.lastUpdateTime,
                source = if (isPureSystem) AppSource.SYSTEM else AppSource.INSTALLED,
                apkPath = ai.sourceDir
            )
            if (isPureSystem) system.add(entry) else installed.add(entry)
        }

        val apks = LocalStorageProvider(context).queryFiles(listOf("apk"))
        val trashManager = TrashManager(context)
        val apkEntries = ArrayList<AppEntry>(apks.size)
        for (apk in apks) {
            val realFile = apk.file ?: run {
                val uri = android.net.Uri.parse(apk.uriString)
                trashManager.resolveBackingFile(uri, apk.relativePath, apk.name)
            }
            val realPath = realFile?.absolutePath
            val info: PackageInfo? = try {
                if (realPath != null) pm.getPackageArchiveInfo(realPath, 0) else null
            } catch (_: Exception) {
                null
            }
            val ai = info?.applicationInfo
            if (info == null || ai == null) {
                apkEntries.add(
                    AppEntry(
                        key = "apk_${apk.id}_${apk.uriString}",
                        label = apk.name.removeSuffix(".apk"),
                        packageName = "",
                        versionName = "",
                        versionCode = 0,
                        sizeBytes = apk.size,
                        updatedAt = apk.modifiedAt,
                        source = AppSource.APK_FILE,
                        apkPath = realPath,
                        apkUri = apk.uriString,
                        apkStatus = ApkStatus.NOT_INSTALLED
                    )
                )
                continue
            }
            ai.sourceDir = realPath
            ai.publicSourceDir = realPath

            val code = PackageInfoCompat.getLongVersionCode(info)
            val current = versions[info.packageName]
            val status = when {
                current == null -> ApkStatus.NOT_INSTALLED
                code > current.first -> ApkStatus.UPDATE_AVAILABLE
                code < current.first -> ApkStatus.OLDER_VERSION
                else -> ApkStatus.INSTALLED
            }
            apkEntries.add(
                AppEntry(
                    key = "apk_${apk.id}_${apk.uriString}",
                    label = ai.loadLabel(pm).toString().ifBlank { apk.name },
                    packageName = info.packageName,
                    versionName = info.versionName ?: "",
                    versionCode = code,
                    sizeBytes = apk.size,
                    updatedAt = apk.modifiedAt,
                    source = AppSource.APK_FILE,
                    apkPath = realPath,
                    apkUri = apk.uriString,
                    apkStatus = status,
                    installedVersionName = current?.second
                )
            )
        }

        AppsSnapshot(
            installed = installed.sortedBy { it.label.lowercase() },
            system = system.sortedBy { it.label.lowercase() },
            apkFiles = apkEntries
        )
    }

    private fun apkSize(ai: ApplicationInfo): Long {
        var total = File(ai.sourceDir ?: return 0L).length()
        ai.splitSourceDirs?.forEach { total += File(it).length() }
        return total
    }
}
