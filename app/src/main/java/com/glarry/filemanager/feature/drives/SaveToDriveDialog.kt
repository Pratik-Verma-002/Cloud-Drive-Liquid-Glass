package com.glarry.filemanager.feature.drives

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.glarry.filemanager.GlarryApp
import com.glarry.filemanager.core.common.FileActions
import com.glarry.filemanager.core.common.Formatters
import com.glarry.filemanager.core.common.PathFormatters
import com.glarry.filemanager.core.design.AccentBlue
import com.glarry.filemanager.core.design.BorderSubtle
import com.glarry.filemanager.core.design.DangerRed
import com.glarry.filemanager.core.design.DividerColor
import com.glarry.filemanager.core.design.FolderYellow
import com.glarry.filemanager.core.design.LocalGlarryPalette
import com.glarry.filemanager.core.design.TextPrimary
import com.glarry.filemanager.core.design.TextSecondary
import com.glarry.filemanager.core.design.TextTertiary
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassChip
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassIconButton
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassPillButton
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassPreset
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassSurface
import com.glarry.filemanager.core.design.liquidglass.liquidGlassCard
import com.glarry.filemanager.data.drive.DriveAuth
import com.glarry.filemanager.domain.model.MediaEntry
import com.glarry.filemanager.domain.model.StorageItem
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.File

/** Represents one local photo, video, or file queued for upload to Google Drive. */
data class UploadCandidate(
    val uri: Uri,
    val name: String,
    val size: Long = 0L,
    val mimeType: String = "application/octet-stream"
) {
    companion object {
        fun fromStorageItem(item: StorageItem): UploadCandidate? {
            if (item.isDirectory || item.accountId != null) return null
            val uri = when {
                item.hasContentUri -> Uri.parse(item.uriString)
                item.file != null -> Uri.fromFile(item.file!!)
                item.path.startsWith("content://", true) || item.path.startsWith("file://", true) -> Uri.parse(item.path)
                else -> return null
            }
            val mime = item.mimeType.takeIf { it.isNotBlank() && it != "*/*" }
                ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(item.extension.lowercase())
                ?: "application/octet-stream"
            return UploadCandidate(uri = uri, name = item.name, size = item.size.coerceAtLeast(0L), mimeType = mime)
        }

        fun fromMediaEntry(context: Context, entry: MediaEntry): UploadCandidate? {
            if (entry.isDrive) return null
            val uri = when {
                entry.localUri != null -> Uri.parse(entry.localUri)
                entry.localPath != null -> Uri.fromFile(File(entry.localPath))
                else -> return null
            }
            val mime = runCatching {
                if (uri.scheme == "content") context.contentResolver.getType(uri)
                else null
            }.getOrNull()
                ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(entry.name.substringAfterLast('.', "").lowercase())
                ?: if (entry.isVideo) "video/*" else "image/*"
            return UploadCandidate(uri = uri, name = entry.name, size = entry.size.coerceAtLeast(0L), mimeType = mime)
        }

        fun fromPathOrUri(context: Context, pathOrUri: String, displayName: String? = null): UploadCandidate? {
            if (pathOrUri.startsWith("content://", true)) {
                val uri = Uri.parse(pathOrUri)
                val name = displayName ?: uri.lastPathSegment?.substringAfterLast('/') ?: "file"
                val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull()
                    ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
                    ?: "application/octet-stream"
                return UploadCandidate(uri = uri, name = name, size = 0L, mimeType = mime)
            }
            val file = File(pathOrUri)
            if (!file.exists() || !file.isFile) return null
            val mime = FileActions.mimeOf(file).takeIf { it != "*/*" } ?: "application/octet-stream"
            return UploadCandidate(uri = Uri.fromFile(file), name = displayName ?: file.name, size = file.length(), mimeType = mime)
        }
    }
}

/**
 * Reusable Liquid Glass dialog to save/upload any local photo, video, or file(s)
 * to an existing Google Drive folder or create a new folder on the spot,
 * plus one-tap Drive sync.
 */
@Composable
fun SaveToDriveDialog(
    items: List<UploadCandidate>,
    onDismiss: () -> Unit,
    onConnectDrive: () -> Unit,
    onQueued: (count: Int, folderName: String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val palette = LocalGlarryPalette.current
    val container = remember { (context.applicationContext as GlarryApp).container }
    val repository = container.repository
    val scope = rememberCoroutineScope()

    val accounts by remember { repository.getDriveAccounts() }.collectAsState(initial = emptyList())
    val syncStatus by container.driveSyncManager.status.collectAsState()

    var selectedEmail by remember { mutableStateOf<String?>(null) }
    var path by remember { mutableStateOf(listOf("root" to "My Drive")) }
    var folders by remember { mutableStateOf<List<StorageItem>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var retryNonce by remember { mutableIntStateOf(0) }

    var showCreateBox by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }
    var creatingFolder by remember { mutableStateOf(false) }

    val totalBytes = remember(items) { items.sumOf { it.size } }

    LaunchedEffect(accounts) {
        if (selectedEmail == null && accounts.isNotEmpty()) {
            selectedEmail = accounts.firstOrNull { it.isActive }?.email ?: accounts.first().email
        } else if (selectedEmail != null && accounts.none { it.email == selectedEmail }) {
            selectedEmail = accounts.firstOrNull()?.email
            path = listOf("root" to "My Drive")
        }
    }

    LaunchedEffect(selectedEmail, path, retryNonce) {
        val email = selectedEmail ?: return@LaunchedEffect
        loading = true
        error = null
        try {
            val collected = mutableListOf<StorageItem>()
            var pageToken: String? = null
            do {
                val page = repository.driveProvider.listFolder(email, path.last().first, pageToken).getOrThrow()
                collected.addAll(page.items.filter { it.isDirectory })
                pageToken = page.nextPageToken
            } while (pageToken != null)
            folders = collected.sortedBy { it.name.lowercase() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            folders = emptyList()
            error = DriveAuth.friendlyMessage(e)
        } finally {
            loading = false
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            shape = RoundedCornerShape(30.dp),
            cornerRadius = 30.dp,
            preset = LiquidGlassPreset.Modal,
            useLiveBackdrop = false
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .liquidGlassCard(shape = CircleShape, accentTinted = true),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.CloudUpload, null, tint = palette.accent, modifier = Modifier.size(21.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Save to Google Drive",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val summary = buildString {
                            append(if (items.size == 1) items.first().name else "${items.size} files selected")
                            if (totalBytes > 0L) append(" • ${Formatters.formatFileSize(totalBytes)}")
                        }
                        Text(
                            summary,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (selectedEmail != null) {
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.Sync,
                            contentDescription = "Sync Drive now",
                            tint = if (syncStatus.isSyncing) palette.accent else TextPrimary,
                            size = 34.dp,
                            onClick = {
                                val email = selectedEmail ?: return@LiquidGlassIconButton
                                container.driveSyncManager.enqueue(email, full = false)
                                FileActions.toast(context, "Syncing Google Drive…")
                                retryNonce++
                            }
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close",
                        size = 34.dp,
                        onClick = onDismiss
                    )
                }

                Spacer(Modifier.height(14.dp))

                if (accounts.isEmpty()) {
                    // No account connected state
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassCard(shape = RoundedCornerShape(22.dp))
                            .padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.Cloud, null, tint = palette.accent, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Connect Google Drive first",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Sign in once to create folders and upload any photo, video, or file straight from Cloud Drive.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))
                        LiquidGlassPillButton(
                            text = "Connect Drive",
                            icon = Icons.Rounded.Cloud,
                            primary = true,
                            onClick = {
                                onDismiss()
                                onConnectDrive()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 13.dp)
                        )
                    }
                } else {
                    // Account switcher when multiple accounts are connected
                    if (accounts.size > 1) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                        ) {
                            items(accounts, key = { it.email }) { acct ->
                                LiquidGlassChip(
                                    label = acct.email.substringBefore('@'),
                                    selected = acct.email == selectedEmail,
                                    leadingIcon = Icons.Rounded.Cloud,
                                    onClick = {
                                        if (selectedEmail != acct.email) {
                                            selectedEmail = acct.email
                                            path = listOf("root" to "My Drive")
                                            showCreateBox = false
                                        }
                                    }
                                )
                            }
                        }
                    }

                    // Destination toolbar: breadcrumb + Back + New Folder button
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlassCard(shape = RoundedCornerShape(22.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (path.size > 1) {
                                LiquidGlassIconButton(
                                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Up one folder",
                                    size = 32.dp,
                                    onClick = { path = path.dropLast(1) }
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            val crumbState = rememberLazyListState()
                            LaunchedEffect(path.size) {
                                if (path.isNotEmpty()) crumbState.animateScrollToItem(path.lastIndex)
                            }
                            LazyRow(
                                state = crumbState,
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                itemsIndexed(path) { idx, (_, name) ->
                                    val isLast = idx == path.lastIndex
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = name,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (isLast) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isLast) TextPrimary else AccentBlue,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .widthIn(max = 128.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable(enabled = !isLast) { path = path.take(idx + 1) }
                                                .padding(horizontal = 5.dp, vertical = 3.dp)
                                        )
                                        if (!isLast) {
                                            Icon(Icons.Rounded.ChevronRight, null, tint = TextTertiary, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                }
                            }
                            Spacer(Modifier.width(6.dp))
                            LiquidGlassIconButton(
                                icon = Icons.Rounded.CreateNewFolder,
                                contentDescription = "Create new folder",
                                accented = showCreateBox,
                                size = 34.dp,
                                onClick = { showCreateBox = !showCreateBox }
                            )
                        }

                        // Inline Create New Folder form
                        AnimatedVisibility(visible = showCreateBox) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = newFolderName,
                                    onValueChange = { newFolderName = it },
                                    label = { Text("New folder in ${path.last().second}") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedBorderColor = AccentBlue,
                                        focusedLabelColor = AccentBlue,
                                        unfocusedBorderColor = BorderSubtle
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        enabled = !creatingFolder,
                                        onClick = { showCreateBox = false; newFolderName = "" }
                                    ) {
                                        Text("Cancel", color = TextSecondary)
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    LiquidGlassPillButton(
                                        text = if (creatingFolder) "Creating…" else "Create & open",
                                        primary = true,
                                        enabled = newFolderName.isNotBlank() && !creatingFolder,
                                        onClick = {
                                            val email = selectedEmail ?: return@LiquidGlassPillButton
                                            val name = newFolderName.trim()
                                            creatingFolder = true
                                            error = null
                                            scope.launch {
                                                repository.driveProvider.createFolder(email, name, path.last().first)
                                                    .onSuccess { created ->
                                                        path = path + (created.id.removePrefix("drive_") to created.name)
                                                        newFolderName = ""
                                                        showCreateBox = false
                                                        container.driveSyncManager.enqueue(email, full = false)
                                                    }
                                                    .onFailure { e ->
                                                        error = DriveAuth.friendlyMessage(e)
                                                    }
                                                creatingFolder = false
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp)
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = DividerColor)

                        // Folder browser list
                        when {
                            loading -> Box(
                                modifier = Modifier.fillMaxWidth().height(150.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    CircularProgressIndicator(Modifier.size(26.dp), color = palette.accent, strokeWidth = 2.5.dp)
                                    Spacer(Modifier.height(8.dp))
                                    Text("Loading Drive folders…", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                                }
                            }
                            error != null -> Column(
                                modifier = Modifier.fillMaxWidth().padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    error.orEmpty(),
                                    color = DangerRed,
                                    style = MaterialTheme.typography.bodySmall,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(6.dp))
                                TextButton(onClick = { retryNonce++ }) {
                                    Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Retry", color = AccentBlue)
                                }
                            }
                            folders.isEmpty() -> Column(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Rounded.FolderOpen, null, tint = TextTertiary, modifier = Modifier.size(34.dp))
                                Spacer(Modifier.height(6.dp))
                                Text("No subfolders here", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                Text(
                                    "Tap 'Save here' to upload directly into ${path.last().second}, or tap + to create a folder.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextTertiary,
                                    textAlign = TextAlign.Center
                                )
                            }
                            else -> LazyColumn(
                                modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp)
                            ) {
                                items(folders, key = { it.id }) { folder ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                path = path + (folder.id.removePrefix("drive_") to folder.name)
                                            }
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(FolderYellow.copy(alpha = 0.16f))
                                                .border(0.8.dp, FolderYellow.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.Folder, null, tint = FolderYellow, modifier = Modifier.size(20.dp))
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Text(
                                            folder.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(Icons.Rounded.ChevronRight, null, tint = TextTertiary, modifier = Modifier.size(18.dp))
                                    }
                                    HorizontalDivider(color = DividerColor, modifier = Modifier.padding(start = 60.dp))
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    val trailLabel = remember(path) { PathFormatters.compactTrail(path.map { it.second }, maxChars = 36) }
                    Text(
                        "Destination: $trailLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )

                    Spacer(Modifier.height(14.dp))

                    // Primary Save / Upload CTA
                    LiquidGlassPillButton(
                        text = if (items.size == 1) "Save here" else "Save ${items.size} files here",
                        icon = Icons.Rounded.CloudUpload,
                        primary = true,
                        enabled = selectedEmail != null && items.isNotEmpty() && !creatingFolder,
                        onClick = {
                            val email = selectedEmail ?: return@LiquidGlassPillButton
                            val parentId = path.last().first
                            val folderName = path.last().second
                            items.forEach { file ->
                                container.transferManager.enqueueUpload(
                                    email = email,
                                    uri = file.uri,
                                    name = file.name,
                                    size = file.size,
                                    mimeType = file.mimeType,
                                    parentId = parentId
                                )
                            }
                            FileActions.toast(
                                context,
                                "Saving ${items.size} item(s) to $folderName — track in Transfer Center"
                            )
                            onQueued(items.size, folderName)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidGlassPillButton(
                            text = "New folder",
                            icon = Icons.Rounded.CreateNewFolder,
                            primary = false,
                            onClick = { showCreateBox = true },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        )
                        LiquidGlassPillButton(
                            text = if (syncStatus.isSyncing) "Syncing…" else "Sync now",
                            icon = Icons.Rounded.Sync,
                            primary = false,
                            enabled = selectedEmail != null && !syncStatus.isSyncing,
                            onClick = {
                                val email = selectedEmail ?: return@LiquidGlassPillButton
                                container.driveSyncManager.enqueue(email, full = false)
                                FileActions.toast(context, "Drive sync started")
                                retryNonce++
                            },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }
    }
}
