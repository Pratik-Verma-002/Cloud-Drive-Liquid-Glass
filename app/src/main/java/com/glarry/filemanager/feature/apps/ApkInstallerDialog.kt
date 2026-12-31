package com.glarry.filemanager.feature.apps

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material3.TextButton
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.glarry.filemanager.core.common.FileActions
import com.glarry.filemanager.core.common.Formatters
import com.glarry.filemanager.core.design.AccentBlue
import com.glarry.filemanager.core.design.AccentBlueSoft
import com.glarry.filemanager.core.design.ApkTeal
import com.glarry.filemanager.core.design.BorderSubtle
import com.glarry.filemanager.core.design.DangerRed
import com.glarry.filemanager.core.design.DividerColor
import com.glarry.filemanager.core.design.LocalGlarryPalette
import com.glarry.filemanager.core.design.SuccessGreen
import com.glarry.filemanager.core.design.SuccessGreenSoft
import com.glarry.filemanager.core.design.SurfaceVariant
import com.glarry.filemanager.core.design.TextPrimary
import com.glarry.filemanager.core.design.TextSecondary
import com.glarry.filemanager.core.design.TextTertiary
import com.glarry.filemanager.core.design.WarningOrange
import com.glarry.filemanager.core.design.WarningOrangeSoft
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassIconButton
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassPillButton
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassPreset
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassSurface
import com.glarry.filemanager.core.design.liquidglass.liquidGlassCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

private enum class ApkInstallComparison {
    NOT_INSTALLED,
    UPDATE,
    SAME_VERSION,
    OLDER_VERSION
}

private data class ApkMetadata(
    val file: File,
    val appLabel: String,
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val installedVersionName: String?,
    val installedVersionCode: Long?,
    val comparison: ApkInstallComparison,
    val sizeBytes: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val permissions: List<String>,
    val sensitiveCount: Int,
    val sha256: String,
    val icon: Bitmap?
)

private val SENSITIVE_TOKENS = setOf(
    "CAMERA", "RECORD_AUDIO", "READ_CONTACTS", "WRITE_CONTACTS",
    "READ_SMS", "SEND_SMS", "RECEIVE_SMS", "READ_CALL_LOG", "CALL_PHONE",
    "ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION", "ACCESS_BACKGROUND_LOCATION",
    "MANAGE_EXTERNAL_STORAGE", "REQUEST_INSTALL_PACKAGES", "SYSTEM_ALERT_WINDOW",
    "READ_MEDIA_IMAGES", "READ_MEDIA_VIDEO", "READ_EXTERNAL_STORAGE"
)

private fun versionCodeOf(info: PackageInfo): Long =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode
    else @Suppress("DEPRECATION") info.versionCode.toLong()

private fun androidVersionLabel(sdk: Int): String = when (sdk) {
    21 -> "5.0"
    22 -> "5.1"
    23 -> "6.0"
    24 -> "7.0"
    25 -> "7.1"
    26 -> "8.0"
    27 -> "8.1"
    28 -> "9"
    29 -> "10"
    30 -> "11"
    31 -> "12"
    32 -> "12L"
    33 -> "13"
    34 -> "14"
    35 -> "15"
    36 -> "16"
    else -> "API $sdk"
}

private fun fileSha256(file: File): String {
    return runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(8192)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        digest.digest().joinToString(":") { "%02X".format(it) }
    }.getOrDefault("Unavailable")
}

private fun isSensitivePermission(fullPerm: String): Boolean {
    val short = fullPerm.substringAfterLast('.')
    return short in SENSITIVE_TOKENS
}

private fun resolveApkFile(context: Context, pathOrUri: String, displayName: String?): File? {
    if (!pathOrUri.startsWith("content://", ignoreCase = true)) {
        return File(pathOrUri).takeIf { it.exists() && it.isFile }
    }
    val dir = File(context.cacheDir, "apk_inspect").apply { mkdirs() }
    // Clean stale temp copies older than 1 hour
    val cutoff = System.currentTimeMillis() - 3_600_000L
    dir.listFiles()?.forEach { if (it.lastModified() < cutoff) it.delete() }
    val safeName = (displayName ?: "package.apk")
        .replace(Regex("[^A-Za-z0-9._-]"), "_")
        .let { if (it.endsWith(".apk", true)) it else "$it.apk" }
    val target = File(dir, "${pathOrUri.hashCode().toUInt()}_$safeName")
    return runCatching {
        context.contentResolver.openInputStream(Uri.parse(pathOrUri))?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        target.takeIf { it.exists() && it.length() > 0L }
    }.getOrNull()
}

private fun loadApkMetadata(context: Context, pathOrUri: String, displayName: String?): ApkMetadata? {
    val file = resolveApkFile(context, pathOrUri, displayName) ?: return null
    val pm = context.packageManager
    val flags = PackageManager.GET_PERMISSIONS
    val archiveInfo = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(file.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(file.absolutePath, flags)
        }
    } catch (_: Exception) {
        null
    } ?: return null

    val appInfo = archiveInfo.applicationInfo?.also {
        it.sourceDir = file.absolutePath
        it.publicSourceDir = file.absolutePath
    }
    val appLabel = runCatching { appInfo?.loadLabel(pm)?.toString() }.getOrNull()
        ?.takeIf { it.isNotBlank() }
        ?: displayName?.removeSuffix(".apk")
        ?: file.nameWithoutExtension
    val iconBmp = runCatching { appInfo?.loadIcon(pm)?.toBitmap(144, 144) }.getOrNull()
    val pkg = archiveInfo.packageName.orEmpty()
    val apkVersionCode = versionCodeOf(archiveInfo)
    val apkVersionName = archiveInfo.versionName?.takeIf { it.isNotBlank() } ?: apkVersionCode.toString()

    val installedInfo = if (pkg.isNotBlank()) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkg, 0)
            }
        }.getOrNull()
    } else null

    val installedCode = installedInfo?.let { versionCodeOf(it) }
    val installedName = installedInfo?.versionName?.takeIf { it.isNotBlank() } ?: installedCode?.toString()
    val comparison = when {
        installedInfo == null || installedCode == null -> ApkInstallComparison.NOT_INSTALLED
        apkVersionCode > installedCode -> ApkInstallComparison.UPDATE
        apkVersionCode == installedCode -> ApkInstallComparison.SAME_VERSION
        else -> ApkInstallComparison.OLDER_VERSION
    }

    val minSdk = appInfo?.minSdkVersion ?: 1
    val targetSdk = appInfo?.targetSdkVersion ?: 0
    val perms = archiveInfo.requestedPermissions?.toList().orEmpty().sorted()
    val sensitive = perms.count { isSensitivePermission(it) }

    return ApkMetadata(
        file = file,
        appLabel = appLabel,
        packageName = pkg,
        versionName = apkVersionName,
        versionCode = apkVersionCode,
        installedVersionName = installedName,
        installedVersionCode = installedCode,
        comparison = comparison,
        sizeBytes = file.length(),
        minSdk = minSdk,
        targetSdk = targetSdk,
        permissions = perms,
        sensitiveCount = sensitive,
        sha256 = fileSha256(file),
        icon = iconBmp
    )
}

/**
 * Built-in Liquid Glass APK Installer & Inspector dialog.
 * Displays real icon, package metadata, version comparison against any installed copy,
 * SDK compatibility, permissions, SHA-256 fingerprint, unknown-apps permission status,
 * and hands off verified FileProvider install directly to Android's package installer.
 */
@Composable
fun ApkInstallerDialog(
    pathOrUri: String,
    displayName: String? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalGlarryPalette.current

    var refreshNonce by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var metadata by remember { mutableStateOf<ApkMetadata?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var permissionsExpanded by remember { mutableStateOf(false) }
    var canInstallUnknown by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()
        )
    }

    // Re-check install permission and installed app status whenever user returns from Settings / Installer
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        canInstallUnknown = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()
        if (!isLoading) refreshNonce++
    }

    LaunchedEffect(pathOrUri, refreshNonce) {
        if (metadata == null) isLoading = true
        loadError = null
        val loaded = withContext(Dispatchers.IO) {
            runCatching { loadApkMetadata(context, pathOrUri, displayName) }.getOrNull()
        }
        if (loaded != null) {
            metadata = loaded
        } else {
            loadError = "This APK file is corrupted, incomplete, or cannot be read."
        }
        isLoading = false
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp),
            shape = RoundedCornerShape(30.dp),
            cornerRadius = 30.dp,
            preset = LiquidGlassPreset.Modal,
            useLiveBackdrop = false
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 18.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "APK Installer",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close",
                        onClick = onDismiss,
                        size = 34.dp
                    )
                }

                Spacer(Modifier.height(14.dp))

                when {
                    isLoading -> Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = palette.accent)
                            Spacer(Modifier.height(12.dp))
                            Text("Inspecting APK package…", color = TextSecondary, style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    loadError != null || metadata == null -> Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.WarningAmber, null, tint = DangerRed, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(
                            loadError ?: "Invalid APK file",
                            color = TextPrimary,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.height(18.dp))
                        LiquidGlassPillButton(
                            text = "Close",
                            primary = false,
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
                        )
                    }

                    else -> {
                        val info = metadata!!
                        val incompatible = info.minSdk > Build.VERSION.SDK_INT

                        // App Identity Hero
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(SurfaceVariant)
                                    .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                val bmp = info.icon
                                if (bmp != null) {
                                    Image(bmp.asImageBitmap(), info.appLabel, modifier = Modifier.size(56.dp))
                                } else {
                                    Icon(Icons.Rounded.Android, null, tint = ApkTeal, modifier = Modifier.size(34.dp))
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    info.appLabel,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    info.packageName.ifBlank { "Unknown package" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(6.dp))
                                val (badgeText, badgeBg, badgeFg) = when (info.comparison) {
                                    ApkInstallComparison.NOT_INSTALLED -> Triple("New App", WarningOrangeSoft, WarningOrange)
                                    ApkInstallComparison.UPDATE -> Triple("Update Available", AccentBlueSoft, AccentBlue)
                                    ApkInstallComparison.SAME_VERSION -> Triple("Installed", SuccessGreenSoft, SuccessGreen)
                                    ApkInstallComparison.OLDER_VERSION -> Triple("Older Version", SurfaceVariant, TextSecondary)
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(badgeBg)
                                        .padding(horizontal = 10.dp, vertical = 3.dp)
                                ) {
                                    Text(badgeText, color = badgeFg, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        // Metadata Grid
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassCard(shape = RoundedCornerShape(20.dp))
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ApkInfoRow("Version", "v${info.versionName} (${info.versionCode})")
                            if (info.installedVersionName != null) {
                                ApkInfoRow("Installed", "v${info.installedVersionName} (${info.installedVersionCode})")
                            }
                            ApkInfoRow("File Size", Formatters.formatFileSize(info.sizeBytes))
                            ApkInfoRow(
                                "Android",
                                "Min ${androidVersionLabel(info.minSdk)}" +
                                    if (info.targetSdk > 0) " • Target ${androidVersionLabel(info.targetSdk)}" else ""
                            )
                        }

                        if (incompatible) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(DangerRed.copy(alpha = 0.14f))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.WarningAmber, null, tint = DangerRed, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    "Requires Android ${androidVersionLabel(info.minSdk)} or newer (this device is API ${Build.VERSION.SDK_INT}).",
                                    color = DangerRed,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }

                        // Install Unknown Apps permission banner
                        if (!canInstallUnknown && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(WarningOrangeSoft)
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Security, null, tint = WarningOrange, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "Allow app installs",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = TextPrimary
                                    )
                                    Text(
                                        "Enable 'Install unknown apps' for Cloud Drive to install this APK.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                                TextButton(onClick = {
                                    runCatching {
                                        context.startActivity(
                                            Intent(
                                                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                                Uri.parse("package:${context.packageName}")
                                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        )
                                    }
                                }) {
                                    Text("Allow", color = WarningOrange, fontWeight = FontWeight.Bold)
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // Permissions Accordion
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassCard(shape = RoundedCornerShape(18.dp))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { permissionsExpanded = !permissionsExpanded }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Security, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    "Permissions (${info.permissions.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary,
                                    modifier = Modifier.weight(1f)
                                )
                                if (info.sensitiveCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(WarningOrangeSoft)
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            "${info.sensitiveCount} sensitive",
                                            color = WarningOrange,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(Modifier.width(6.dp))
                                }
                                Icon(
                                    if (permissionsExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    null,
                                    tint = TextSecondary
                                )
                            }
                            AnimatedVisibility(visible = permissionsExpanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 160.dp)
                                        .verticalScroll(rememberScrollState())
                                        .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    HorizontalDivider(color = DividerColor, modifier = Modifier.padding(bottom = 4.dp))
                                    if (info.permissions.isEmpty()) {
                                        Text("No special permissions requested.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                    } else {
                                        info.permissions.forEach { perm ->
                                            val short = perm.substringAfterLast('.')
                                            val sensitive = isSensitivePermission(perm)
                                            Text(
                                                "• $short",
                                                color = if (sensitive) WarningOrange else TextSecondary,
                                                fontWeight = if (sensitive) FontWeight.SemiBold else FontWeight.Normal,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))

                        // SHA-256 fingerprint (tap to copy)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .liquidGlassCard(shape = RoundedCornerShape(16.dp))
                                .clickable {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText("APK SHA-256", info.sha256))
                                    FileActions.toast(context, "SHA-256 copied")
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Fingerprint, null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text("SHA-256", style = MaterialTheme.typography.labelSmall, color = TextTertiary, fontWeight = FontWeight.SemiBold)
                                Text(
                                    info.sha256,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = TextSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(Icons.Rounded.ContentCopy, "Copy SHA-256", tint = palette.accent, modifier = Modifier.size(16.dp))
                        }

                        Spacer(Modifier.height(18.dp))

                        // Action Buttons
                        val installLabel = when (info.comparison) {
                            ApkInstallComparison.NOT_INSTALLED -> "Install App"
                            ApkInstallComparison.UPDATE -> "Update App"
                            ApkInstallComparison.SAME_VERSION -> "Reinstall"
                            ApkInstallComparison.OLDER_VERSION -> "Install Older"
                        }
                        LiquidGlassPillButton(
                            text = if (canInstallUnknown) installLabel else "Allow & Install",
                            icon = Icons.Rounded.InstallMobile,
                            primary = true,
                            onClick = { FileActions.installApk(context, info.file) },
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp)
                        )

                        Spacer(Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (info.comparison != ApkInstallComparison.NOT_INSTALLED && info.packageName.isNotBlank()) {
                                LiquidGlassPillButton(
                                    text = "Open",
                                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                    primary = false,
                                    onClick = { FileActions.launchApp(context, info.packageName) },
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp)
                                )
                            }
                            LiquidGlassPillButton(
                                text = "Share",
                                icon = Icons.Rounded.Share,
                                primary = false,
                                onClick = { FileActions.share(context, listOf(info.file)) },
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp)
                            )
                        }

                        if (info.comparison == ApkInstallComparison.SAME_VERSION) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = SuccessGreen, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "This version is already installed on your phone.",
                                    color = SuccessGreen,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ApkInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            color = TextPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
