package com.glarry.filemanager.feature.files

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.glarry.filemanager.core.common.FileActions
import com.glarry.filemanager.core.common.Formatters
import com.glarry.filemanager.core.design.AccentBlue
import com.glarry.filemanager.core.design.ConfirmDeleteDialog
import com.glarry.filemanager.core.design.CreateFolderDialog
import com.glarry.filemanager.core.design.DangerRed
import com.glarry.filemanager.core.design.DragScrollTarget
import com.glarry.filemanager.core.design.EmptyStateView
import com.glarry.filemanager.core.design.FileGridItem
import com.glarry.filemanager.core.design.FileRowItem
import com.glarry.filemanager.core.design.ItemActionsSheet
import com.glarry.filemanager.core.design.ItemDetailsDialog
import com.glarry.filemanager.core.design.RenameDialog
import com.glarry.filemanager.core.design.SheetAction
import com.glarry.filemanager.core.design.SkeletonList
import com.glarry.filemanager.core.design.TextPrimary
import com.glarry.filemanager.core.design.TextSecondary
import com.glarry.filemanager.core.design.dragSelectItem
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassChip
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassIconButton
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassPillButton
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassSearchBar
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassTopBar
import com.glarry.filemanager.core.design.liquidglass.LocalLiquidBottomInset
import com.glarry.filemanager.core.design.liquidglass.liquidGlassCard
import com.glarry.filemanager.core.design.rememberDragSelectState
import com.glarry.filemanager.domain.model.FileCategory
import com.glarry.filemanager.domain.model.FileSortField
import com.glarry.filemanager.domain.model.SortDirection
import com.glarry.filemanager.domain.model.StorageItem
import java.io.File

@Composable
fun FilesScreen(
    viewModel: FilesViewModel,
    onOpenFile: (String) -> Unit,
    onOpenMedia: (List<StorageItem>, Int) -> Unit = { _, _ -> },
    onOpenAudio: (List<StorageItem>, StorageItem) -> Unit = { _, _ -> },
    onOpenCode: (String, String) -> Unit = { _, _ -> },
    onOpenApk: (String, String) -> Unit = { _, _ -> },
    onSaveToDrive: (List<StorageItem>) -> Unit = {},
    onOpenTransfers: () -> Unit = {},
    onOpenTrash: () -> Unit = {}
) {
    val context = LocalContext.current
    val bottomInset = LocalLiquidBottomInset.current
    var actionsFor by remember { mutableStateOf<StorageItem?>(null) }
    var detailsFor by remember { mutableStateOf<StorageItem?>(null) }
    var deleteSingle by remember { mutableStateOf<StorageItem?>(null) }
    val treePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) viewModel.openSafTree(uri)
    }

    fun openItem(item: StorageItem) {
        val dir = item.file
        when {
            item.isDirectory && dir != null -> viewModel.loadDirectory(dir)
            item.isDirectory && item.hasContentUri -> viewModel.openSafDirectory(item)
            item.category == FileCategory.IMAGES || item.category == FileCategory.VIDEOS -> {
                viewModel.recordOpened(item)
                val media = viewModel.uiState.value.filteredItems.filter {
                    !it.isDirectory && (it.category == FileCategory.IMAGES || it.category == FileCategory.VIDEOS)
                }
                onOpenMedia(media, media.indexOfFirst { it.id == item.id }.coerceAtLeast(0))
            }
            item.isAudio -> {
                viewModel.recordOpened(item)
                val tracks = viewModel.uiState.value.filteredItems.filter { it.isAudio }
                onOpenAudio(tracks.ifEmpty { listOf(item) }, item)
            }
            item.isApk -> {
                viewModel.recordOpened(item)
                onOpenApk(item.path, item.name)
            }
            item.isCodeOrText -> {
                viewModel.recordOpened(item)
                onOpenCode(item.path, item.name)
            }
            else -> {
                viewModel.recordOpened(item)
                onOpenFile(item.path)
            }
        }
    }

    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()
    var gridBounds by remember { mutableStateOf<Rect?>(null) }
    var listBounds by remember { mutableStateOf<Rect?>(null) }
    val dragSelect = rememberDragSelectState(
        scrollTarget = if (state.isGridView) DragScrollTarget.Grid(gridState)
        else DragScrollTarget.List(listState),
        viewport = { if (state.isGridView) gridBounds else listBounds },
        hitTest = hitTest@{ position ->
            val bounds = (if (state.isGridView) gridBounds else listBounds) ?: return@hitTest null
            val local = position - bounds.topLeft
            val key = if (state.isGridView) {
                gridState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                    local.x >= info.offset.x && local.x <= info.offset.x + info.size.width &&
                        local.y >= info.offset.y && local.y <= info.offset.y + info.size.height
                }?.key
            } else {
                listState.layoutInfo.visibleItemsInfo.firstOrNull { info ->
                    local.y >= info.offset && local.y <= info.offset + info.size
                }?.key
            }
            key as? String
        },
        onItemHit = { id ->
            state.filteredItems.firstOrNull { it.id == id }?.let { viewModel.selectItem(it) }
        }
    )

    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var itemToRename by remember { mutableStateOf<StorageItem?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var isSearchActive by remember { mutableStateOf(false) }

    BackHandler(enabled = state.isSelectionMode || isSearchActive || !state.isAtRoot || state.safStack.isNotEmpty()) {
        when {
            state.isSelectionMode -> viewModel.clearSelection()
            isSearchActive -> { isSearchActive = false; viewModel.setSearchQuery("") }
            else -> viewModel.navigateUp()
        }
    }

    LaunchedEffect(state.statusMessage, state.canUndo) {
        state.statusMessage?.let { message ->
            val result = snackbarHostState.showSnackbar(
                message = message,
                actionLabel = if (state.canUndo) "Undo" else null,
                duration = if (state.canUndo) SnackbarDuration.Long else SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete()
            viewModel.clearStatusMessage()
        }
    }

    val crumbs = remember(state.currentDirectory, state.safStack) {
        if (state.safStack.isNotEmpty()) {
            state.safStack.mapIndexed { idx, loc ->
                loc.name to { viewModel.browseSafStack(idx) }
            }
        } else {
            val rootPath = viewModel.repository.getRootDirectory().absolutePath
            val currentPath = state.currentDirectory.absolutePath
            val isOnPrimary = currentPath.startsWith(rootPath)
            val rootLabel = if (isOnPrimary) "Internal" else "Storage"
            val list = mutableListOf<Pair<String, () -> Unit>>(
                rootLabel to { viewModel.loadDirectory(viewModel.repository.getRootDirectory()) }
            )
            val relative = if (isOnPrimary) currentPath.removePrefix(rootPath)
            else currentPath.removePrefix("/storage/")
            var cumulative = if (isOnPrimary) rootPath else "/storage"
            relative.split(File.separator).filter { it.isNotBlank() }.forEach { part ->
                cumulative += File.separator + part
                val target = File(cumulative)
                list.add(part to { viewModel.loadDirectory(target) })
            }
            list
        }
    }
    val crumbListState = rememberLazyListState()
    LaunchedEffect(crumbs.size, state.currentDirectory.absolutePath, state.safStack.size) {
        if (crumbs.isNotEmpty()) crumbListState.animateScrollToItem(crumbs.lastIndex)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            LiquidGlassTopBar(
                title = if (state.isSelectionMode) "${state.selectedIds.size} selected" else "Files",
                subtitle = if (state.isSelectionMode) "Selection mode" else "${state.filteredItems.size} items",
                leading = when {
                    state.isSelectionMode -> {
                        {
                            LiquidGlassIconButton(
                                icon = Icons.Default.Close,
                                contentDescription = "Close selection",
                                onClick = { viewModel.clearSelection() },
                                size = 38.dp
                            )
                        }
                    }
                    state.safStack.isNotEmpty() || !state.isAtRoot -> {
                        {
                            LiquidGlassIconButton(
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                onClick = { viewModel.navigateUp() },
                                size = 38.dp
                            )
                        }
                    }
                    else -> null
                },
                actions = {
                    if (state.isSelectionMode) {
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.CloudUpload,
                            contentDescription = "Save to Drive",
                            accented = true,
                            onClick = {
                                val chosen = viewModel.selectedItems().filter { !it.isDirectory }
                                if (chosen.isNotEmpty()) {
                                    onSaveToDrive(chosen)
                                    viewModel.clearSelection()
                                }
                            },
                            size = 34.dp
                        )
                        LiquidGlassIconButton(Icons.Default.SelectAll, "Select all", { viewModel.selectAll() }, size = 34.dp)
                        LiquidGlassIconButton(Icons.Default.Share, "Share", { FileActions.shareItems(context, viewModel.selectedItems()) }, size = 34.dp)
                        LiquidGlassIconButton(Icons.Default.Delete, "Delete", { showDeleteConfirmDialog = true }, size = 34.dp, tint = DangerRed)
                        Box {
                            LiquidGlassIconButton(Icons.Rounded.MoreVert, "More", { showMoreMenu = true }, size = 34.dp)
                            DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Copy") },
                                    leadingIcon = { Icon(Icons.Default.ContentCopy, null) },
                                    onClick = { showMoreMenu = false; viewModel.copySelected() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Cut / Move") },
                                    leadingIcon = { Icon(Icons.Default.ContentCut, null) },
                                    onClick = { showMoreMenu = false; viewModel.cutSelected() }
                                )
                            }
                        }
                    } else {
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.Search,
                            contentDescription = "Search",
                            onClick = { isSearchActive = !isSearchActive; if (!isSearchActive) viewModel.setSearchQuery("") },
                            size = 36.dp
                        )
                        LiquidGlassIconButton(
                            icon = if (state.isGridView) Icons.Default.ViewList else Icons.Default.GridView,
                            contentDescription = "Toggle view",
                            onClick = { viewModel.toggleViewMode() },
                            size = 36.dp
                        )
                        Box {
                            LiquidGlassIconButton(Icons.Default.Sort, "Sort", { showSortMenu = true }, size = 36.dp)
                            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                                DropdownMenuItem(text = { Text("Name (A to Z)") }, onClick = { viewModel.setSort(FileSortField.NAME, SortDirection.ASCENDING); showSortMenu = false })
                                DropdownMenuItem(text = { Text("Name (Z to A)") }, onClick = { viewModel.setSort(FileSortField.NAME, SortDirection.DESCENDING); showSortMenu = false })
                                DropdownMenuItem(text = { Text("Date (Newest first)") }, onClick = { viewModel.setSort(FileSortField.DATE_MODIFIED, SortDirection.DESCENDING); showSortMenu = false })
                                DropdownMenuItem(text = { Text("Size (Largest first)") }, onClick = { viewModel.setSort(FileSortField.SIZE, SortDirection.DESCENDING); showSortMenu = false })
                            }
                        }
                        Box {
                            LiquidGlassIconButton(Icons.Rounded.MoreVert, "More", { showMoreMenu = true }, size = 36.dp)
                            DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("New folder") },
                                    leadingIcon = { Icon(Icons.Default.CreateNewFolder, null) },
                                    onClick = { showMoreMenu = false; showCreateFolderDialog = true }
                                )
                                DropdownMenuItem(
                                    text = { Text("Trash") },
                                    leadingIcon = { Icon(Icons.Default.Delete, null) },
                                    onClick = { showMoreMenu = false; onOpenTrash() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Transfer Center") },
                                    leadingIcon = { Icon(Icons.Rounded.SwapVert, null) },
                                    onClick = { showMoreMenu = false; onOpenTransfers() }
                                )
                                DropdownMenuItem(
                                    text = { Text("Choose folder with SAF…") },
                                    leadingIcon = { Icon(Icons.Rounded.Folder, null) },
                                    onClick = { showMoreMenu = false; treePicker.launch(null) }
                                )
                                if (state.savedSafTreeUri != null) {
                                    DropdownMenuItem(
                                        text = { Text("Browse selected folder") },
                                        leadingIcon = { Icon(Icons.Rounded.Folder, null) },
                                        onClick = { showMoreMenu = false; viewModel.browseSavedSafTree() }
                                    )
                                }
                            }
                        }
                    }
                },
                bottomContent = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnimatedVisibility(visible = isSearchActive && !state.isSelectionMode) {
                            LiquidGlassSearchBar(
                                query = state.searchQuery,
                                onQueryChange = { viewModel.setSearchQuery(it) },
                                placeholder = "Search files & folders..."
                            )
                        }
                        LazyRow(
                            state = crumbListState,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            itemsIndexed(crumbs) { index, (label, onTap) ->
                                val isLast = index == crumbs.lastIndex
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .then(
                                                if (isLast) Modifier.liquidGlassCard(shape = RoundedCornerShape(999.dp), accentTinted = true)
                                                else Modifier.clip(RoundedCornerShape(999.dp))
                                            )
                                            .clickable(enabled = !isLast, onClick = onTap)
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isLast) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isLast) AccentBlue else TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .widthIn(max = 148.dp)
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                    if (!isLast) {
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            tint = TextSecondary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (state.savedSafTreeUri != null) {
                    item {
                        LiquidGlassChip(
                            label = "Selected folder",
                            selected = state.safStack.isNotEmpty(),
                            onClick = { viewModel.browseSavedSafTree() }
                        )
                    }
                }
                items(viewModel.quickLinks) { (label, dir) ->
                    val here = state.safStack.isEmpty() && state.currentDirectory.absolutePath == dir.absolutePath
                    LiquidGlassChip(
                        label = label,
                        selected = here,
                        onClick = { viewModel.loadDirectory(dir) }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when {
                    state.isLoading -> SkeletonList()
                    state.filteredItems.isEmpty() -> EmptyStateView(
                        icon = Icons.Rounded.Folder,
                        title = "Folder is empty",
                        message = "No files or subdirectories found in this directory.",
                        actionLabel = "Create New Folder",
                        onActionClick = { showCreateFolderDialog = true }
                    )
                    state.isGridView -> LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        state = gridState,
                        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = bottomInset),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { gridBounds = it.boundsInWindow() }
                    ) {
                        items(state.filteredItems, key = { it.id }, contentType = { if (it.isDirectory) "dir" else "file" }) { item ->
                            val isSelected = item.id in state.selectedIds
                            FileGridItem(
                                item = item,
                                isSelectionMode = state.isSelectionMode,
                                isSelected = isSelected,
                                modifier = Modifier
                                    .animateItem()
                                    .dragSelectItem(item.id, dragSelect, enabled = true),
                                onClick = {
                                    if (dragSelect.shouldSuppressClick(item.id)) return@FileGridItem
                                    if (state.isSelectionMode) viewModel.toggleItemSelection(item) else openItem(item)
                                },
                                onLongClick = null
                            )
                        }
                    }
                    else -> LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .onGloballyPositioned { listBounds = it.boundsInWindow() },
                        contentPadding = PaddingValues(top = 4.dp, bottom = bottomInset)
                    ) {
                        items(state.filteredItems, key = { it.id }, contentType = { if (it.isDirectory) "dir" else "file" }) { item ->
                            val isSelected = item.id in state.selectedIds
                            FileRowItem(
                                item = item,
                                isSelectionMode = state.isSelectionMode,
                                isSelected = isSelected,
                                modifier = Modifier
                                    .animateItem()
                                    .dragSelectItem(item.id, dragSelect, enabled = true),
                                onClick = {
                                    if (dragSelect.shouldSuppressClick(item.id)) return@FileRowItem
                                    if (state.isSelectionMode) viewModel.toggleItemSelection(item) else openItem(item)
                                },
                                onLongClick = null,
                                onFavoriteToggle = { viewModel.toggleFavorite(item) },
                                onMoreOptions = { actionsFor = item }
                            )
                        }
                    }
                }
            }
        }

        if (state.clipboardState.isActive && state.clipboardState.items.isNotEmpty()) {
            LiquidGlassPillButton(
                text = "Paste (${state.clipboardState.items.size})",
                icon = Icons.Default.ContentPaste,
                primary = true,
                onClick = { viewModel.pasteClipboard() },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 18.dp, bottom = bottomInset + 8.dp),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 13.dp)
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomInset)
        )
    }

    if (showCreateFolderDialog) {
        CreateFolderDialog(
            onDismiss = { showCreateFolderDialog = false },
            onConfirm = { name ->
                viewModel.createFolder(name)
                showCreateFolderDialog = false
            }
        )
    }

    if (showDeleteConfirmDialog) {
        ConfirmDeleteDialog(
            itemCount = state.selectedIds.size,
            localTrash = state.safStack.isEmpty(),
            onDismiss = { showDeleteConfirmDialog = false },
            onConfirm = {
                viewModel.deleteSelected()
                showDeleteConfirmDialog = false
            }
        )
    }

    actionsFor?.let { item ->
        val isZip = item.extension.equals("zip", true)
        ItemActionsSheet(
            title = item.name,
            subtitle = if (item.isDirectory) "Folder" else Formatters.formatFileSize(item.size),
            actions = buildList {
                if (!item.isDirectory) {
                    add(SheetAction("Open", Icons.Default.OpenInNew) { openItem(item) })
                    add(SheetAction("Save to Google Drive", Icons.Rounded.CloudUpload) { onSaveToDrive(listOf(item)) })
                    if (item.isCodeOrText) {
                        add(SheetAction("Open with external app", Icons.Default.OpenInNew) { onOpenFile(item.path) })
                    }
                    add(SheetAction("Share", Icons.Default.Share) { FileActions.shareItems(context, listOf(item)) })
                }
                if (isZip) add(SheetAction("Extract here", Icons.Default.Unarchive) { viewModel.extractHere(item) })
                add(SheetAction("Rename", Icons.Default.Edit) { itemToRename = item })
                add(SheetAction("Details", Icons.Default.Info) { detailsFor = item })
                add(SheetAction("Delete", Icons.Default.Delete, destructive = true) { deleteSingle = item })
            },
            onDismiss = { actionsFor = null }
        )
    }
    detailsFor?.let { ItemDetailsDialog(it) { detailsFor = null } }
    deleteSingle?.let { item ->
        ConfirmDeleteDialog(
            itemCount = 1,
            itemName = item.name,
            localTrash = item.file != null,
            onDismiss = { deleteSingle = null },
            onConfirm = { viewModel.deleteItems(listOf(item)); deleteSingle = null }
        )
    }

    itemToRename?.let { item ->
        RenameDialog(
            currentName = item.name,
            onDismiss = { itemToRename = null },
            onConfirm = { newName ->
                viewModel.renameItem(item, newName)
                itemToRename = null
            }
        )
    }
}
