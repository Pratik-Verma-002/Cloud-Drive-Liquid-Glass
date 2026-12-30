package com.glarry.filemanager.feature.trash

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.glarry.filemanager.core.common.Formatters
import com.glarry.filemanager.core.design.AccentBlue
import com.glarry.filemanager.core.design.DangerRed
import com.glarry.filemanager.core.design.EmptyStateView
import com.glarry.filemanager.core.design.FileCategoryIcon
import com.glarry.filemanager.core.design.LocalGlarryPalette
import com.glarry.filemanager.core.design.SurfaceVariant
import com.glarry.filemanager.core.design.TextPrimary
import com.glarry.filemanager.core.design.TextSecondary
import com.glarry.filemanager.core.design.glarryDangerButtonColors
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassChip
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassIconButton
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassPreset
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassSegmentedTabs
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassSurface
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassTopBar
import com.glarry.filemanager.core.design.liquidglass.LocalLiquidBottomInset
import com.glarry.filemanager.data.local.MediaStoreTrashItem
import com.glarry.filemanager.data.local.db.TrashEntity
import com.glarry.filemanager.domain.model.FileCategory
import com.glarry.filemanager.domain.model.StorageItem
import java.io.File

@Composable
fun TrashScreen(
    viewModel: TrashViewModel,
    onBack: () -> Unit
) {
    val items by viewModel.items.collectAsState()
    val state by viewModel.uiState.collectAsState()
    val message by viewModel.message.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val bottomInset = LocalLiquidBottomInset.current
    val palette = LocalGlarryPalette.current
    var emptyConfirm by remember { mutableStateOf(false) }
    var deleteLocalFor by remember { mutableStateOf<TrashEntity?>(null) }
    var deleteMediaFor by remember { mutableStateOf<MediaStoreTrashItem?>(null) }
    var deleteDriveFor by remember { mutableStateOf<StorageItem?>(null) }

    LaunchedEffect(Unit) { viewModel.refreshAll() }
    LaunchedEffect(message) {
        message?.let { snackbar.showSnackbar(it); viewModel.consumeMessage() }
    }

    val deviceCount = items.size + state.mediaTrash.size
    val driveCount = state.driveItems.size
    val canEmptyCurrent = if (state.selectedTab == 0) deviceCount > 0 else driveCount > 0

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            LiquidGlassTopBar(
                title = "Trash",
                subtitle = when {
                    state.selectedTab == 0 && deviceCount == 0 -> "Device trash is empty"
                    state.selectedTab == 0 -> "$deviceCount items • 30-day recovery"
                    state.activeDriveAccount == null -> "No Google Drive connected"
                    driveCount == 0 -> "Drive trash is empty"
                    else -> "$driveCount items in ${state.activeDriveAccount?.email}"
                },
                onBack = onBack,
                actions = {
                    LiquidGlassIconButton(Icons.Rounded.Refresh, "Refresh", { viewModel.refreshAll() }, size = 36.dp)
                    if (canEmptyCurrent) {
                        TextButton(onClick = { emptyConfirm = true }) {
                            Text("Empty", color = DangerRed, fontWeight = FontWeight.Bold)
                        }
                    }
                },
                bottomContent = {
                    LiquidGlassSegmentedTabs(
                        tabs = listOf("Device ($deviceCount)", "Drive ($driveCount)"),
                        selectedIndex = state.selectedTab,
                        onSelect = { viewModel.selectTab(it) }
                    )
                }
            )

            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (state.selectedTab == 0) {
                    if (deviceCount == 0 && !state.isLoadingMediaTrash) {
                        EmptyStateView(
                            Icons.Rounded.Delete,
                            "Trash is empty",
                            "Files you delete from your phone stay here for 30 days so you can restore them."
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = bottomInset),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(items, key = { "local_${it.id}" }, contentType = { "local" }) { item ->
                                TrashRow(
                                    name = item.name,
                                    subtitle = "${Formatters.formatFileSize(item.size)} • deleted ${Formatters.formatDate(item.deletedAt)}",
                                    isDirectory = item.isDirectory,
                                    thumbnailPath = if (!item.isDirectory) item.trashPath else null,
                                    category = StorageItem.resolveCategory("", item.name.substringAfterLast('.', ""), item.isDirectory),
                                    driveToken = null,
                                    onRestore = { viewModel.restore(item) },
                                    onDelete = { deleteLocalFor = item }
                                )
                            }
                            if (state.mediaTrash.isNotEmpty()) {
                                item(key = "sys_header", contentType = { "header" }) {
                                    Text(
                                        "System media trash",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = TextSecondary,
                                        modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 2.dp)
                                    )
                                }
                                items(state.mediaTrash, key = { "media_${it.uri}" }, contentType = { "media" }) { item ->
                                    val cat = StorageItem.resolveCategory(item.mimeType, item.name.substringAfterLast('.', ""), false)
                                    TrashRow(
                                        name = item.name,
                                        subtitle = Formatters.formatFileSize(item.size),
                                        isDirectory = false,
                                        thumbnailPath = item.uri.toString(),
                                        category = cat,
                                        driveToken = null,
                                        onRestore = { viewModel.restoreMediaItem(item) },
                                        onDelete = { deleteMediaFor = item }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Column(Modifier.fillMaxSize()) {
                        if (state.driveAccounts.size > 1) {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(state.driveAccounts, key = { it.email }) { account ->
                                    LiquidGlassChip(
                                        label = account.email.substringBefore('@'),
                                        selected = account.email == state.activeDriveAccount?.email,
                                        onClick = { viewModel.switchDriveAccount(account.email) }
                                    )
                                }
                            }
                        }
                        when {
                            state.activeDriveAccount == null -> EmptyStateView(
                                Icons.Rounded.Delete,
                                "No Drive account connected",
                                "Connect a Google Drive account in the Drives tab to view and restore cloud trash."
                            )
                            state.isLoadingDrive && state.driveItems.isEmpty() -> Box(
                                Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) { CircularProgressIndicator(color = AccentBlue) }
                            state.driveError != null && state.driveItems.isEmpty() -> EmptyStateView(
                                Icons.Rounded.Delete,
                                "Could not load Drive trash",
                                state.driveError ?: "Check your internet connection and tap refresh."
                            )
                            state.driveItems.isEmpty() -> EmptyStateView(
                                Icons.Rounded.Delete,
                                "Drive trash is empty",
                                "Files deleted from Google Drive stay recoverable here for 30 days."
                            )
                            else -> LazyColumn(
                                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = bottomInset),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(state.driveItems, key = { it.id }, contentType = { "drive" }) { item ->
                                    TrashRow(
                                        name = item.name,
                                        subtitle = if (item.isDirectory) "Folder • ${Formatters.formatDate(item.modifiedAt)}"
                                        else "${Formatters.formatFileSize(item.size)} • ${Formatters.formatDate(item.modifiedAt)}",
                                        isDirectory = item.isDirectory,
                                        thumbnailPath = item.thumbnailUri,
                                        category = item.category,
                                        driveToken = state.driveToken,
                                        onRestore = { viewModel.restoreDriveItem(item) },
                                        onDelete = { deleteDriveFor = item }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = bottomInset)
        )
    }

    val dialogBg = if (palette.isDark) Color(0xFF0E1A30).copy(alpha = 0.94f) else Color(0xFFF6FAFF).copy(alpha = 0.96f)

    deleteLocalFor?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteLocalFor = null },
            containerColor = dialogBg,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Delete forever?", fontWeight = FontWeight.Bold) },
            text = { Text("\"${item.name}\" will be permanently deleted. This cannot be undone.", color = TextSecondary) },
            confirmButton = {
                Button(onClick = { viewModel.deleteForever(item); deleteLocalFor = null }, shape = RoundedCornerShape(999.dp), colors = glarryDangerButtonColors()) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteLocalFor = null }) { Text("Cancel", color = TextSecondary) } }
        )
    }

    deleteMediaFor?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteMediaFor = null },
            containerColor = dialogBg,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Delete forever?", fontWeight = FontWeight.Bold) },
            text = { Text("\"${item.name}\" will be permanently deleted from your phone.", color = TextSecondary) },
            confirmButton = {
                Button(onClick = { viewModel.deleteMediaForever(item); deleteMediaFor = null }, shape = RoundedCornerShape(999.dp), colors = glarryDangerButtonColors()) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteMediaFor = null }) { Text("Cancel", color = TextSecondary) } }
        )
    }

    deleteDriveFor?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteDriveFor = null },
            containerColor = dialogBg,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Delete from Drive forever?", fontWeight = FontWeight.Bold) },
            text = { Text("\"${item.name}\" will be permanently deleted from Google Drive. This cannot be undone.", color = TextSecondary) },
            confirmButton = {
                Button(onClick = { viewModel.deleteDriveForever(item); deleteDriveFor = null }, shape = RoundedCornerShape(999.dp), colors = glarryDangerButtonColors()) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteDriveFor = null }) { Text("Cancel", color = TextSecondary) } }
        )
    }

    if (emptyConfirm) {
        val count = if (state.selectedTab == 0) deviceCount else driveCount
        val where = if (state.selectedTab == 0) "Device Trash" else "Google Drive Trash"
        AlertDialog(
            onDismissRequest = { emptyConfirm = false },
            containerColor = dialogBg,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Empty $where?", fontWeight = FontWeight.Bold) },
            text = { Text("All $count items will be permanently deleted. This cannot be undone.", color = TextSecondary) },
            confirmButton = {
                Button(onClick = { viewModel.emptyTrash(); emptyConfirm = false }, shape = RoundedCornerShape(999.dp), colors = glarryDangerButtonColors()) { Text("Empty trash") }
            },
            dismissButton = { TextButton(onClick = { emptyConfirm = false }) { Text("Cancel", color = TextSecondary) } }
        )
    }
}

@Composable
private fun TrashRow(
    name: String,
    subtitle: String,
    isDirectory: Boolean,
    thumbnailPath: String?,
    category: FileCategory,
    driveToken: String?,
    onRestore: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val showThumb = !isDirectory && thumbnailPath != null &&
        (category == FileCategory.IMAGES || category == FileCategory.VIDEOS) &&
        (driveToken == null || thumbnailPath.startsWith("http"))
    LiquidGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        cornerRadius = 20.dp,
        preset = LiquidGlassPreset.Card,
        useLiveBackdrop = false
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showThumb) {
                val model = remember(thumbnailPath, driveToken) {
                    ImageRequest.Builder(context)
                        .data(if (thumbnailPath!!.startsWith("/")) File(thumbnailPath) else thumbnailPath)
                        .size(128)
                        .crossfade(false)
                        .apply {
                            if (driveToken != null && thumbnailPath.startsWith("http")) {
                                addHeader("Authorization", "Bearer $driveToken")
                                diskCachePolicy(CachePolicy.DISABLED)
                            }
                        }
                        .build()
                }
                AsyncImage(
                    model = model,
                    contentDescription = name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(SurfaceVariant)
                )
            } else {
                FileCategoryIcon(
                    category = category,
                    isDirectory = isDirectory,
                    modifier = Modifier.size(44.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onRestore) {
                Icon(Icons.Rounded.RestoreFromTrash, "Restore", tint = AccentBlue, modifier = Modifier.size(22.dp))
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteForever, "Delete forever", tint = DangerRed, modifier = Modifier.size(22.dp))
            }
        }
    }
}
