package com.glarry.filemanager.feature.projects

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.CopyAll
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.glarry.filemanager.core.common.FileActions
import com.glarry.filemanager.core.common.Formatters
import com.glarry.filemanager.core.common.PathFormatters
import com.glarry.filemanager.core.design.AccentBlue
import com.glarry.filemanager.core.design.CodeCyan
import com.glarry.filemanager.core.design.ConfirmDeleteDialog
import com.glarry.filemanager.core.design.DangerRed
import com.glarry.filemanager.core.design.EmptyStateView
import com.glarry.filemanager.core.design.TextPrimary
import com.glarry.filemanager.core.design.TextSecondary
import com.glarry.filemanager.core.design.TextTertiary
import com.glarry.filemanager.core.design.bounceClick
import com.glarry.filemanager.core.design.glarryCheckboxColors
import com.glarry.filemanager.core.design.glarryDangerButtonColors
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassIconButton
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassPillButton
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassPreset
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassProgressBar
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassSegmentedTabs
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassSurface
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassTopBar
import com.glarry.filemanager.core.design.liquidglass.LocalLiquidBottomInset
import com.glarry.filemanager.core.design.liquidglass.liquidGlassCard
import com.glarry.filemanager.domain.usecase.DuplicateScanPhase
import com.glarry.filemanager.feature.preview.CodeViewerScreen
import java.io.File

@Composable
fun ProjectsScreen(
    viewModel: ProjectsViewModel,
    onOpenProjectFolder: (File) -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val bottomInset = LocalLiquidBottomInset.current
    var confirmTrashDuplicates by remember { mutableStateOf(false) }
    val tabs = listOf("Projects", "Duplicates")

    LaunchedEffect(Unit) {
        viewModel.loadProjectsIfNeeded()
    }
    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbar.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    state.activeCodeFile?.let { file ->
        CodeViewerScreen(
            pathOrUri = file.absolutePath,
            displayName = file.name,
            onClose = { viewModel.closeCodeViewer() }
        )
        return
    }

    BackHandler(enabled = state.selectedDuplicatePaths.isNotEmpty() && state.selectedTab == 1) {
        viewModel.clearDuplicateSelection()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            LiquidGlassTopBar(
                title = "Code & Tools",
                subtitle = if (state.selectedTab == 0) "Detected codebases" else "SHA-256 duplicate finder",
                actions = {
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Rescan",
                        onClick = {
                            if (state.selectedTab == 0) viewModel.loadProjects()
                            else if (!state.isScanningDuplicates) viewModel.scanDuplicates()
                        },
                        size = 38.dp
                    )
                },
                bottomContent = {
                    LiquidGlassSegmentedTabs(
                        tabs = tabs,
                        selectedIndex = state.selectedTab,
                        onSelect = { viewModel.setTab(it) }
                    )
                }
            )

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (state.selectedTab == 0) {
                    when {
                        state.isLoadingProjects -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            LiquidGlassSurface(
                                shape = RoundedCornerShape(24.dp),
                                cornerRadius = 24.dp,
                                preset = LiquidGlassPreset.Card,
                                useLiveBackdrop = false
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CircularProgressIndicator(color = AccentBlue)
                                    Spacer(Modifier.height(12.dp))
                                    Text("Scanning for projects…", color = TextSecondary)
                                }
                            }
                        }
                        state.projects.isEmpty() -> EmptyStateView(
                            icon = Icons.Rounded.Code,
                            title = "No code projects detected",
                            message = "Cloud Drive automatically finds Android, Node.js, Python, Rust, and Go project roots.",
                            actionLabel = "Scan Storage",
                            onActionClick = { viewModel.loadProjects() }
                        )
                        else -> LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = bottomInset),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(state.projects, key = { it.path }, contentType = { "project" }) { proj ->
                                LiquidGlassSurface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .bounceClick(onClick = { onOpenProjectFolder(File(proj.path)) }, pressedScale = 0.98f),
                                    shape = RoundedCornerShape(22.dp),
                                    cornerRadius = 22.dp,
                                    preset = LiquidGlassPreset.Card,
                                    useLiveBackdrop = false
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(46.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(CodeCyan.copy(alpha = 0.20f))
                                                .border(0.9.dp, CodeCyan.copy(alpha = 0.42f), RoundedCornerShape(14.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Code,
                                                contentDescription = null,
                                                tint = CodeCyan,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(14.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = proj.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = proj.type,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = AccentBlue,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "${proj.fileCount} entries • ${Formatters.formatDate(proj.lastModified)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                        Icon(Icons.Rounded.FolderOpen, null, tint = TextSecondary, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                    }
                } else {
                    when {
                        state.isScanningDuplicates -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            LiquidGlassSurface(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp),
                                shape = RoundedCornerShape(28.dp),
                                cornerRadius = 28.dp,
                                preset = LiquidGlassPreset.Card,
                                useLiveBackdrop = false
                            ) {
                                Column(
                                    modifier = Modifier.padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CircularProgressIndicator(color = AccentBlue)
                                    val progress = state.scanProgress
                                    if (progress != null) {
                                        Spacer(Modifier.height(18.dp))
                                        Text(
                                            if (progress.phase == DuplicateScanPhase.COLLECTING) {
                                                "Finding files… ${progress.done}"
                                            } else {
                                                "Comparing ${progress.done} of ${progress.total}"
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary
                                        )
                                        val fraction = progress.fraction
                                        if (fraction != null) {
                                            Spacer(Modifier.height(12.dp))
                                            LiquidGlassProgressBar(progress = fraction, height = 8.dp)
                                        }
                                        progress.currentName?.let { name ->
                                            Spacer(Modifier.height(8.dp))
                                            Text(
                                                name,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        TextButton(onClick = { viewModel.cancelDuplicateScan() }) {
                                            Text("Cancel scan", color = DangerRed, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                        state.duplicates.isEmpty() -> EmptyStateView(
                            icon = Icons.Rounded.CopyAll,
                            title = if (state.hasScannedDuplicates) "Storage is clean" else "Find duplicate files",
                            message = if (state.hasScannedDuplicates) {
                                "No duplicate files found across your storage."
                            } else {
                                "Compares exact file size and streaming SHA-256 hash so you can safely free up space."
                            },
                            actionLabel = if (state.hasScannedDuplicates) "Scan Again" else "Scan Now",
                            onActionClick = { viewModel.scanDuplicates() }
                        )
                        else -> LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 14.dp,
                                end = 14.dp,
                                top = 6.dp,
                                bottom = bottomInset + if (state.selectedDuplicatePaths.isNotEmpty()) 78.dp else 0.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            item(key = "summary", contentType = { "summary" }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .liquidGlassCard(shape = RoundedCornerShape(22.dp), accentTinted = true)
                                ) {
                                    Row(
                                        Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                "${state.duplicates.size} duplicate groups",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = TextPrimary
                                            )
                                            Text(
                                                "Up to ${Formatters.formatFileSize(state.reclaimableBytes)} reclaimable",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary
                                            )
                                        }
                                        LiquidGlassPillButton(
                                            text = "Select extra",
                                            icon = Icons.Rounded.AutoAwesome,
                                            primary = false,
                                            onClick = { viewModel.autoSelectDuplicatesKeepNewest() },
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 9.dp)
                                        )
                                    }
                                }
                            }
                            items(state.duplicates, key = { it.hash }, contentType = { "group" }) { group ->
                                LiquidGlassSurface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(22.dp),
                                    cornerRadius = 22.dp,
                                    preset = LiquidGlassPreset.Card,
                                    useLiveBackdrop = false
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "${Formatters.formatFileSize(group.size)} each • ${group.items.size} copies",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = AccentBlue,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = group.hash.take(10),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextTertiary
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        group.items.forEach { item ->
                                            val checked = item.path in state.selectedDuplicatePaths
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable { viewModel.toggleDuplicateSelection(item.path) }
                                                    .padding(vertical = 4.dp, horizontal = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Checkbox(
                                                    checked = checked,
                                                    onCheckedChange = null,
                                                    colors = glarryCheckboxColors()
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Column(Modifier.weight(1f)) {
                                                    Text(
                                                        text = item.name,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.Medium,
                                                        color = TextPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = remember(item.path) { PathFormatters.compactPath(item.path, maxSegments = 3) },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = TextSecondary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                IconButton(onClick = {
                                                    val f = File(item.path)
                                                    if (item.isCodeOrText) viewModel.viewCodeFile(f)
                                                    else FileActions.open(context, f)
                                                }) {
                                                    Icon(Icons.Rounded.FolderOpen, "Open", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Floating glass duplicate selection bar above the water dock
        if (state.selectedTab == 1 && state.selectedDuplicatePaths.isNotEmpty()) {
            LiquidGlassSurface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = bottomInset),
                shape = RoundedCornerShape(24.dp),
                cornerRadius = 24.dp,
                preset = LiquidGlassPreset.Chrome,
                useLiveBackdrop = false
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "${state.selectedDuplicatePaths.size} selected",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            "Free ${Formatters.formatFileSize(state.selectedBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    TextButton(onClick = { viewModel.clearDuplicateSelection() }) {
                        Text("Clear", color = TextSecondary)
                    }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = { confirmTrashDuplicates = true },
                        colors = glarryDangerButtonColors(),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Icon(Icons.Rounded.Delete, null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Trash")
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomInset)
        )
    }

    if (confirmTrashDuplicates) {
        ConfirmDeleteDialog(
            itemCount = state.selectedDuplicatePaths.size,
            localTrash = true,
            onDismiss = { confirmTrashDuplicates = false },
            onConfirm = {
                confirmTrashDuplicates = false
                viewModel.trashSelectedDuplicates()
            }
        )
    }
}
