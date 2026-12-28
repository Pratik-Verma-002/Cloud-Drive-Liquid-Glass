package com.glarry.filemanager.feature.category

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.glarry.filemanager.core.common.FileActions
import com.glarry.filemanager.core.common.Formatters
import com.glarry.filemanager.core.design.*
import com.glarry.filemanager.domain.model.CategorySpecs
import com.glarry.filemanager.domain.model.FileCategory
import com.glarry.filemanager.domain.model.StorageItem
import java.io.File

@Composable
fun CategoryScreen(
    category: FileCategory,
    viewModel: CategoryViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val state by viewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }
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

    Scaffold(
        topBar = {
            Surface(Modifier.fillMaxWidth(), color = PureWhite) {
                Column {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (state.isSelectionMode) {
                            IconButton(onClick = { viewModel.clearSelection() }) { Icon(Icons.Rounded.Close, "Cancel") }
                            Text("${state.selectedIds.size} selected", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            IconButton(onClick = { viewModel.selectAll() }) { Icon(Icons.Rounded.SelectAll, "Select all") }
                            IconButton(onClick = { FileActions.shareItems(context, viewModel.selectedItems()) }) { Icon(Icons.Rounded.Share, "Share") }
                            IconButton(onClick = { confirmDelete = state.visible.filter { it.id in state.selectedIds } }) { Icon(Icons.Rounded.Delete, "Delete") }
                        } else {
                            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                            Column(Modifier.weight(1f)) {
                                Text(CategorySpecs.title(category), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                                Text("${state.visible.size} files • ${Formatters.formatFileSize(state.totalSize)}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                            IconButton(onClick = { searchOpen = !searchOpen; if (!searchOpen) viewModel.setQuery("") }) {
                                Icon(if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search, "Search")
                            }
                            Box {
                                IconButton(onClick = { sortMenu = true }) { Icon(Icons.Rounded.SwapVert, "Sort") }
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
                    }
                    AnimatedVisibility(searchOpen && !state.isSelectionMode) {
                        OutlinedTextField(
                            value = state.query, onValueChange = viewModel::setQuery, singleLine = true,
                            placeholder = { Text("Search ${CategorySpecs.title(category).lowercase()}") },
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = AccentBlue, unfocusedBorderColor = BorderSubtle),
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                    if (state.filters.size > 1) {
                        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(state.filters, key = { it.key }) { f ->
                                val count = remember(state.all, f) { viewModel.countFor(f) }
                                FilterChip(
                                    selected = state.filterKey == f.key,
                                    onClick = { viewModel.setFilter(f.key) },
                                    label = { Text("${f.label} · $count") },
                                    colors = glarryFilterChipColors(),
                                    border = glarryFilterChipBorder(state.filterKey == f.key)
                                )
                            }
                        }
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = PureWhite
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).background(PureWhite)) {
            when {
                state.isLoading -> SkeletonList()
                state.storageError != null -> EmptyStateView(
                    icon = Icons.Rounded.FolderOff,
                    title = "Storage unavailable",
                    message = state.storageError.orEmpty(),
                    actionLabel = "Try again", onActionClick = { viewModel.refresh() }
                )
                state.visible.isEmpty() -> EmptyStateView(
                    icon = Icons.Rounded.FolderOff,
                    title = "Nothing here",
                    message = "No ${CategorySpecs.title(category).lowercase()} match this filter.",
                    actionLabel = "Rescan", onActionClick = { viewModel.refresh() }
                )
                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { listBounds = it.boundsInWindow() },
                    contentPadding = PaddingValues(bottom = 16.dp)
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

    actionsFor?.let { item ->
        ItemActionsSheet(
            title = item.name, subtitle = Formatters.formatFileSize(item.size),
            actions = buildList {
                add(SheetAction("Open", Icons.AutoMirrored.Rounded.OpenInNew) {
                    if (category == FileCategory.ARCHIVES) viewModel.inspect(item)
                    else if (category == FileCategory.AUDIO) playingTrack = item
                    else FileActions.openItem(context, item)
                })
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
        AlertDialog(
            onDismissRequest = { viewModel.closeArchive() },
            title = { Text(a.item.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column {
                    Text("${a.entries.count { !it.isDirectory }} files • ${Formatters.formatFileSize(a.entries.sumOf { it.size })} unpacked", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(Modifier.heightIn(max = 280.dp)) {
                        items(a.entries.take(200)) { e ->
                            Text((if (e.isDirectory) "📁 " else "📄 ") + e.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(vertical = 3.dp))
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { viewModel.extract(a.item) }, enabled = !a.extracting, colors = glarryPrimaryButtonColors()) {
                    Text(if (a.extracting) "Extracting…" else "Extract here")
                }
            },
            dismissButton = { TextButton(onClick = { viewModel.closeArchive() }) { Text("Close") } }
        )
    }
}
