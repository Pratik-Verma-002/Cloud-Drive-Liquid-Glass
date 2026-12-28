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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.glarry.filemanager.core.common.Formatters
import com.glarry.filemanager.core.design.AccentBlue
import com.glarry.filemanager.core.design.AccentBlueSoft
import com.glarry.filemanager.core.design.DangerRed
import com.glarry.filemanager.core.design.FileCategoryIcon
import com.glarry.filemanager.core.design.PureWhite
import com.glarry.filemanager.core.design.SurfaceVariant
import com.glarry.filemanager.core.design.TextSecondary
import com.glarry.filemanager.core.design.glarryDangerButtonColors
import com.glarry.filemanager.core.design.glarryFilterChipBorder
import com.glarry.filemanager.core.design.glarryFilterChipColors
import com.glarry.filemanager.core.design.TextTertiary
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

    Scaffold(
        topBar = {
            Surface(Modifier.fillMaxWidth(), color = PureWhite) {
                Column {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Trash",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                when {
                                    state.selectedTab == 0 && deviceCount == 0 -> "Device trash is empty"
                                    state.selectedTab == 0 -> "$deviceCount items • auto-delete after 30 days"
                                    state.activeDriveAccount == null -> "No Google Drive connected"
                                    driveCount == 0 -> "Drive trash is empty"
                                    else -> "$driveCount items in ${state.activeDriveAccount?.email}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = { viewModel.refreshAll() }) {
                            Icon(Icons.Rounded.Refresh, "Refresh")
                        }
                        if (canEmptyCurrent) {
                            TextButton(onClick = { emptyConfirm = true }) {
                                Text("Empty", color = DangerRed)
                            }
                        }
                    }

                    TabRow(
                        selectedTabIndex = state.selectedTab,
                        containerColor = PureWhite,
                        contentColor = AccentBlue,
                        indicator = { positions ->
                            TabRowDefaults.SecondaryIndicator(
                                Modifier.tabIndicatorOffset(positions[state.selectedTab]),
                                color = AccentBlue,
                                height = 3.dp
                            )
                        }
                    ) {
                        listOf("Device ($deviceCount)", "Google Drive ($driveCount)").forEachIndexed { index, label ->
                            val selected = state.selectedTab == index
                            Tab(
                                selected = selected,
                                onClick = { viewModel.selectTab(index) },
                                text = {
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selected) AccentBlue else TextSecondary
                                    )
                                }
                            )
                        }
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = PureWhite
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).background(PureWhite)) {
            if (state.selectedTab == 0) {
                if (deviceCount == 0 && !state.isLoadingMediaTrash) {
                    EmptyTrash("Trash is empty", "Files you delete from your phone stay here for 30 days so you can restore them.")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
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
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextSecondary,
                                    modifier = Modifier.padding(top = 8.dp, bottom = 2.dp)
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
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(state.driveAccounts, key = { it.email }) { account ->
                                FilterChip(
                                    selected = account.email == state.activeDriveAccount?.email,
                                    onClick = { viewModel.switchDriveAccount(account.email) },
                                    label = { Text(account.email.substringBefore('@')) },
                                    colors = glarryFilterChipColors(),
                                    border = glarryFilterChipBorder(account.email == state.activeDriveAccount?.email)
                                )
                            }
                        }
                    }
                    when {
                        state.activeDriveAccount == null -> EmptyTrash(
                            "No Drive account connected",
                            "Connect a Google Drive account in the Drives tab to view and restore cloud trash."
                        )
                        state.isLoadingDrive && state.driveItems.isEmpty() -> Box(
                            Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) { CircularProgressIndicator(color = AccentBlue) }
                        state.driveError != null && state.driveItems.isEmpty() -> EmptyTrash(
                            "Could not load Drive trash",
                            state.driveError ?: "Check your internet connection and tap refresh."
                        )
                        state.driveItems.isEmpty() -> EmptyTrash(
                            "Drive trash is empty",
                            "Files deleted from Google Drive stay recoverable here for 30 days."
                        )
                        else -> LazyColumn(
                            contentPadding = PaddingValues(16.dp),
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

    deleteLocalFor?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteLocalFor = null },
            title = { Text("Delete forever?") },
            text = { Text("\"${item.name}\" will be permanently deleted. This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = { viewModel.deleteForever(item); deleteLocalFor = null },
                    colors = glarryDangerButtonColors()
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteLocalFor = null }) { Text("Cancel") } }
        )
    }

    deleteMediaFor?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteMediaFor = null },
            title = { Text("Delete forever?") },
            text = { Text("\"${item.name}\" will be permanently deleted from your phone.") },
            confirmButton = {
                Button(
                    onClick = { viewModel.deleteMediaForever(item); deleteMediaFor = null },
                    colors = glarryDangerButtonColors()
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteMediaFor = null }) { Text("Cancel") } }
        )
    }

    deleteDriveFor?.let { item ->
        AlertDialog(
            onDismissRequest = { deleteDriveFor = null },
            title = { Text("Delete from Drive forever?") },
            text = { Text("\"${item.name}\" will be permanently deleted from Google Drive. This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = { viewModel.deleteDriveForever(item); deleteDriveFor = null },
                    colors = glarryDangerButtonColors()
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteDriveFor = null }) { Text("Cancel") } }
        )
    }

    if (emptyConfirm) {
        val count = if (state.selectedTab == 0) deviceCount else driveCount
        val where = if (state.selectedTab == 0) "Device Trash" else "Google Drive Trash"
        AlertDialog(
            onDismissRequest = { emptyConfirm = false },
            title = { Text("Empty $where?") },
            text = { Text("All $count items will be permanently deleted. This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = { viewModel.emptyTrash(); emptyConfirm = false },
                    colors = glarryDangerButtonColors()
                ) { Text("Empty trash") }
            },
            dismissButton = { TextButton(onClick = { emptyConfirm = false }) { Text("Cancel") } }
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceVariant)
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
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(PureWhite)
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

@Composable
private fun EmptyTrash(title: String, body: String) {
    Column(
        Modifier.fillMaxSize().padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            Modifier.size(88.dp).clip(RoundedCornerShape(24.dp)).background(SurfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Delete, null, tint = TextTertiary, modifier = Modifier.size(40.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary,
            textAlign = TextAlign.Center
        )
    }
}
