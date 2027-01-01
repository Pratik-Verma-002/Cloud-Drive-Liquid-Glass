package com.glarry.filemanager.feature.category

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.glarry.filemanager.core.common.FileActions
import com.glarry.filemanager.core.common.Formatters
import com.glarry.filemanager.core.design.*
import com.glarry.filemanager.core.design.liquidglass.*
import com.glarry.filemanager.domain.model.CategorySpecs
import com.glarry.filemanager.domain.model.FileCategory
import com.glarry.filemanager.domain.model.StorageItem

@Composable
fun CategoryScreen(
    category: FileCategory,
    viewModel: CategoryViewModel,
    onBack: () -> Unit,
    onOpenMedia: (List<StorageItem>, Int) -> Unit = { _, _ -> },
    onOpenCode: (String, String) -> Unit = { _, _ -> },
    onOpenApk: (String, String) -> Unit = { _, _ -> },
    onSaveToDrive: (List<StorageItem>) -> Unit = {}
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val bottomInset = LocalLiquidBottomInset.current
    var searchOpen by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<List<StorageItem>?>(null) }
    var actionsFor by remember { mutableStateOf<StorageItem?>(null) }
    var detailsFor by remember { mutableStateOf<StorageItem?>(null) }
    var playingTrack by remember { mutableStateOf<StorageItem?>(null) }
    val listState = rememberLazyListState()
    var listBounds by remember { mutableStateOf<Rect?>(null) }
    val dragSelect = rememberDragSelectState(
        scrollTarget = DragScrollTarget.List(listState),
        viewport = { listBounds },
        hitTest = hitTest@{ position ->
            val bounds = listBounds ?: return@hitTest null
            val local = position - bounds.topLeft
            listState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                local.y >= info.offset && local.y <= info.offset + info.size
            }?.key as? String
        },
        onItemHit = { id ->
            if (state.visible.any { it.id == id }) viewModel.select(id)
        }
    )

    LaunchedEffect(category) { viewModel.open(category) }
    LaunchedEffect(state.message) { state.message?.let { snackbar.showSnackbar(it); viewModel.consumeMessage() } }
    BackHandler(enabled = state.isSelectionMode) { viewModel.clearSelection() }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            LiquidGlassTopBar(
                title = if (state.isSelectionMode) "${state.selectedIds.size} selected" else CategorySpecs.title(category),
                subtitle = if (state.isSelectionMode) "Selection mode" else "${state.visible.size} files • ${Formatters.formatFileSize(state.totalSize)}",
                onBack = if (!state.isSelectionMode) onBack else null,
                leading = if (state.isSelectionMode) {
                    { LiquidGlassIconButton(Icons.Rounded.Close, "Cancel", { viewModel.clearSelection() }, size = 36.dp) }
                } else null,
                actions = {
                    if (state.isSelectionMode) {
                        LiquidGlassIconButton(Icons.Rounded.SelectAll, "Select all", { viewModel.selectAll() }, size = 34.dp)
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.CloudUpload,
                            contentDescription = "Save to Drive",
                            accented = true,
                            onClick = {
                                val chosen = state.visible.filter { it.id in state.selectedIds && !it.isDirectory }
                                if (chosen.isNotEmpty()) {
                                    onSaveToDrive(chosen)
                                    viewModel.clearSelection()
                                }
                            },
                            size = 34.dp
                        )
                        LiquidGlassIconButton(Icons.Rounded.Share, "Share", { FileActions.shareItems(context, viewModel.selectedItems()) }, size = 34.dp)
                        LiquidGlassIconButton(Icons.Rounded.Delete, "Delete", { confirmDelete = state.visible.filter { it.id in state.selectedIds } }, size = 34.dp, tint = DangerRed)
                    } else {
                        LiquidGlassIconButton(
                            if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                            "Search",
                            { searchOpen = !searchOpen; if (!searchOpen) viewModel.setQuery("") },
                            size = 36.dp
                        )
                        Box {
                            LiquidGlassIconButton(Icons.Rounded.SwapVert, "Sort", { sortMenu = true }, size = 36.dp)
                            DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                                CategorySort.values().forEach { s ->
                                    DropdownMenuItem(
                                        text = { Text(s.label) },
                                        trailingIcon = { if (s == state.sort) Icon(Icons.Rounded.Check, null, tint = AccentBlue) },
                                        onClick = { viewModel.setSort(s); sortMenu = false }
                                    )
                                }
                            }
                        }
                    }
                },
                bottomContent = if ((searchOpen && !state.isSelectionMode) || state.filters.size > 1) {
                    {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            AnimatedVisibility(searchOpen && !state.isSelectionMode) {
                                LiquidGlassSearchBar(
                                    query = state.query,
                                    onQueryChange = viewModel::setQuery,
                                    placeholder = "Search ${CategorySpecs.title(category).lowercase()}"
                                )
                            }
                            if (state.filters.size > 1) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(state.filters, key = { it.key }) { f ->
                                        val count = remember(state.all, f) { viewModel.countFor(f) }
                                        LiquidGlassChip(
                                            label = "${f.label} · $count",
                                            selected = state.filterKey == f.key,
                                            onClick = { viewModel.setFilter(f.key) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else null
            )

            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.isLoading -> SkeletonList()
                    state.storageError != null -> EmptyStateView(
                        icon = Icons.Rounded.FolderOff,
                        title = "Storage unavailable",
                        message = state.storageError.orEmpty(),
                        actionLabel = "Try again",
                        onActionClick = { viewModel.refresh() }
                    )
                    state.visible.isEmpty() -> EmptyStateView(
                        icon = Icons.Rounded.FolderOff,
                        title = "Nothing here",
                        message = "No ${CategorySpecs.title(category).lowercase()} match this filter.",
                        actionLabel = "Rescan",
                        onActionClick = { viewModel.refresh() }
                    )
                    else -> LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { listBounds = it.boundsInWindow() },
                        contentPadding = PaddingValues(top = 6.dp, bottom = bottomInset)
                    ) {
                        items(state.visible, key = { it.id }, contentType = { "item" }) { item ->
                            FileRowItem(
                                item = item,
                                isSelectionMode = state.isSelectionMode,
                                isSelected = item.id in state.selectedIds,
                                showPath = true,
                                onClick = {
                                    if (dragSelect.shouldSuppressClick(item.id)) return@FileRowItem
                                    when {
                                        state.isSelectionMode -> viewModel.toggle(item.id)
                                        category == FileCategory.ARCHIVES -> viewModel.inspect(item)
                                        category == FileCategory.AUDIO -> playingTrack = item
                                        item.category == FileCategory.IMAGES || item.category == FileCategory.VIDEOS -> {
                                            val media = state.visible.filter { it.category == FileCategory.IMAGES || it.category == FileCategory.VIDEOS }
                                            onOpenMedia(media.ifEmpty { listOf(item) }, media.indexOfFirst { it.id == item.id }.coerceAtLeast(0))
                                        }
                                        item.isApk -> onOpenApk(item.path, item.name)
                                        item.isCodeOrText -> onOpenCode(item.path, item.name)
                                        else -> FileActions.openItem(context, item)
                                    }
                                },
                                onLongClick = null,
                                onMoreOptions = { actionsFor = item },
                                modifier = Modifier
                                    .animateItem()
                                    .dragSelectItem(item.id, dragSelect, enabled = true)
                            )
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

    actionsFor?.let { item ->
        ItemActionsSheet(
            title = item.name,
            subtitle = Formatters.formatFileSize(item.size),
            actions = buildList {
                add(SheetAction("Open", Icons.AutoMirrored.Rounded.OpenInNew) {
                    when {
                        category == FileCategory.ARCHIVES -> viewModel.inspect(item)
                        category == FileCategory.AUDIO -> playingTrack = item
                        item.category == FileCategory.IMAGES || item.category == FileCategory.VIDEOS -> {
                            val media = state.visible.filter { it.category == FileCategory.IMAGES || it.category == FileCategory.VIDEOS }
                            onOpenMedia(media.ifEmpty { listOf(item) }, media.indexOfFirst { it.id == item.id }.coerceAtLeast(0))
                        }
                        item.isApk -> onOpenApk(item.path, item.name)
                        item.isCodeOrText -> onOpenCode(item.path, item.name)
                        else -> FileActions.openItem(context, item)
                    }
                })
                if (!item.isDirectory) {
                    add(SheetAction("Save to Google Drive", Icons.Rounded.CloudUpload) { onSaveToDrive(listOf(item)) })
                }
                add(SheetAction("Share", Icons.Rounded.Share) { FileActions.shareItems(context, listOf(item)) })
                add(SheetAction("Details", Icons.Rounded.Info) { detailsFor = item })
                add(SheetAction("Delete", Icons.Rounded.Delete, destructive = true) { confirmDelete = listOf(item) })
            },
            onDismiss = { actionsFor = null }
        )
    }
    detailsFor?.let { ItemDetailsDialog(it) { detailsFor = null } }
    playingTrack?.let { AudioPlayerDialog(state.visible, it) { playingTrack = null } }
    confirmDelete?.let { list ->
        ConfirmDeleteDialog(
            itemCount = list.size,
            itemName = list.firstOrNull()?.name,
            localTrash = true,
            onDismiss = { confirmDelete = null },
            onConfirm = { viewModel.delete(list); confirmDelete = null }
        )
    }

    state.archive?.let { a ->
        val palette = LocalGlarryPalette.current
        AlertDialog(
            onDismissRequest = { viewModel.closeArchive() },
            containerColor = if (palette.isDark) Color(0xFF0E1A30).copy(alpha = 0.94f) else Color(0xFFF6FAFF).copy(alpha = 0.96f),
            shape = RoundedCornerShape(28.dp),
            title = { Text(a.item.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column {
                    Text("${a.entries.count { !it.isDirectory }} files • ${Formatters.formatFileSize(a.entries.sumOf { it.size })} unpacked", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(Modifier.heightIn(max = 280.dp)) {
                        items(a.entries.take(200)) { e ->
                            Text((if (e.isDirectory) "📁 " else "📄 ") + e.name, style = MaterialTheme.typography.bodySmall, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(vertical = 3.dp))
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.extract(a.item) }, enabled = !a.extracting, shape = RoundedCornerShape(999.dp), colors = glarryPrimaryButtonColors()) {
                    Text(if (a.extracting) "Extracting…" else "Extract here")
                }
            },
            dismissButton = { TextButton(onClick = { viewModel.closeArchive() }) { Text("Close", color = TextSecondary) } }
        )
    }
}
