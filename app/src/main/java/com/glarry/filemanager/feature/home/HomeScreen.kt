package com.glarry.filemanager.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.glarry.filemanager.core.common.Formatters
import com.glarry.filemanager.core.design.AccentBlue
import com.glarry.filemanager.core.design.AccentCyan
import com.glarry.filemanager.core.design.ApkTeal
import com.glarry.filemanager.core.design.ArchiveOrange
import com.glarry.filemanager.core.design.AudioGreen
import com.glarry.filemanager.core.design.BorderSubtle
import com.glarry.filemanager.core.design.CodeCyan
import com.glarry.filemanager.core.design.DocumentBlue
import com.glarry.filemanager.core.design.FolderYellow
import com.glarry.filemanager.core.design.ImagePurple
import com.glarry.filemanager.core.design.LocalGlarryPalette
import com.glarry.filemanager.core.design.StorageUsageBar
import com.glarry.filemanager.core.design.TextPrimary
import com.glarry.filemanager.core.design.TextSecondary
import com.glarry.filemanager.core.design.VideoRed
import com.glarry.filemanager.core.design.bounceClick
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassBrandMark
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassIconButton
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassPreset
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassSurface
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassTopBar
import com.glarry.filemanager.core.design.liquidglass.LocalLiquidBottomInset
import com.glarry.filemanager.core.design.liquidglass.liquidGlassCard
import com.glarry.filemanager.domain.model.FileCategory
import com.glarry.filemanager.domain.model.StorageItem

@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onNavigateCategory: (FileCategory) -> Unit,
    onNavigateFiles: () -> Unit,
    onNavigateDrives: () -> Unit,
    onNavigateProjects: () -> Unit,
    onNavigateDownloads: () -> Unit,
    onOpenFile: (String) -> Unit,
    onOpenImages: (List<StorageItem>, Int) -> Unit
) {
    val state by viewModel.uiState.collectAsState()
    val bottomInset = LocalLiquidBottomInset.current
    val palette = LocalGlarryPalette.current

    Column(modifier = Modifier.fillMaxSize()) {
        LiquidGlassTopBar(
            title = "Cloud Drive",
            subtitle = "Liquid Glass File Studio",
            leading = { LiquidGlassBrandMark(size = 38.dp, cornerRadius = 11.dp) },
            actions = {
                LiquidGlassIconButton(
                    icon = Icons.Rounded.Search,
                    contentDescription = "Search files",
                    onClick = onNavigateFiles,
                    size = 38.dp
                )
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp)
                .padding(top = 6.dp, bottom = bottomInset)
        ) {
            StorageUsageBar(
                usedBytes = state.usedStorageBytes,
                totalBytes = state.totalStorageBytes,
                label = "Internal Storage"
            )

            Spacer(modifier = Modifier.height(22.dp))

            SectionHeader("Categories")
            Spacer(modifier = Modifier.height(10.dp))

            val rowOne = listOf(
                Triple(Icons.Rounded.Image, "Images", ImagePurple) to { onNavigateCategory(FileCategory.IMAGES) },
                Triple(Icons.Rounded.Movie, "Videos", VideoRed) to { onNavigateCategory(FileCategory.VIDEOS) },
                Triple(Icons.Rounded.AudioFile, "Audio", AudioGreen) to { onNavigateCategory(FileCategory.AUDIO) },
                Triple(Icons.Rounded.Description, "Docs", DocumentBlue) to { onNavigateCategory(FileCategory.DOCUMENTS) },
                Triple(Icons.Rounded.Archive, "Archives", ArchiveOrange) to { onNavigateCategory(FileCategory.ARCHIVES) }
            )
            val rowTwo = listOf(
                Triple(Icons.Rounded.Android, "Apps", ApkTeal) to { onNavigateCategory(FileCategory.APK) },
                Triple(Icons.Rounded.Download, "Downloads", AccentBlue) to { onNavigateDownloads() },
                Triple(Icons.Rounded.Code, "Code", CodeCyan) to { onNavigateProjects() },
                Triple(Icons.Rounded.Folder, "Browse", FolderYellow) to { onNavigateFiles() },
                Triple(Icons.Rounded.Cloud, "Drive", AccentCyan) to { onNavigateDrives() }
            )

            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                cornerRadius = 26.dp,
                preset = LiquidGlassPreset.Card,
                useLiveBackdrop = false
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp)) {
                    listOf(rowOne, rowTwo).forEachIndexed { rowIndex, row ->
                        if (rowIndex > 0) Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            row.forEach { (meta, action) ->
                                CategoryPill(
                                    icon = meta.first,
                                    title = meta.second,
                                    color = meta.third,
                                    modifier = Modifier.weight(1f),
                                    onClick = action
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader("Cloud Accounts")
                Box(
                    modifier = Modifier
                        .liquidGlassCard(shape = RoundedCornerShape(999.dp), accentTinted = true)
                        .bounceClick(onClick = onNavigateDrives)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "Manage",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.accent
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (state.connectedDrives.isEmpty()) {
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bounceClick(onClick = onNavigateDrives, pressedScale = 0.98f),
                    shape = RoundedCornerShape(24.dp),
                    cornerRadius = 24.dp,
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
                                .liquidGlassCard(shape = CircleShape, accentTinted = true),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Cloud,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Connect Google Drive",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Text(
                                text = "Browse, upload & sync cloud files",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .liquidGlassCard(shape = CircleShape, accentTinted = true),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add",
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            } else {
                state.connectedDrives.forEach { drive ->
                    LiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp)
                            .bounceClick(onClick = onNavigateDrives, pressedScale = 0.98f),
                        shape = RoundedCornerShape(22.dp),
                        cornerRadius = 22.dp,
                        preset = LiquidGlassPreset.Card,
                        useLiveBackdrop = false
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .liquidGlassCard(shape = CircleShape, accentTinted = true),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Cloud,
                                    contentDescription = null,
                                    tint = palette.accent,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = drive.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = drive.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = TextSecondary
                            )
                        }
                    }
                }
            }

            if (state.quickImages.isNotEmpty()) {
                Spacer(modifier = Modifier.height(22.dp))
                SectionHeader("Recent Photos")
                Spacer(modifier = Modifier.height(10.dp))

                val homeContext = LocalContext.current
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp)
                ) {
                    itemsIndexed(state.quickImages, key = { _, img -> img.id }, contentType = { _, _ -> "img" }) { index, img ->
                        Box(
                            modifier = Modifier
                                .size(98.dp)
                                .bounceClick(onClick = { onOpenImages(state.quickImages, index) }, pressedScale = 0.94f)
                                .clip(RoundedCornerShape(18.dp))
                                .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
                        ) {
                            AsyncImage(
                                model = remember(img.id, img.thumbnailUri) {
                                    ImageRequest.Builder(homeContext)
                                        .data(img.thumbnailUri ?: img.path)
                                        .size(240)
                                        .crossfade(false)
                                        .build()
                                },
                                contentDescription = img.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            } else if (state.mediaError != null) {
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "Recent photos unavailable: ${state.mediaError}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }

            if (state.recentFiles.isNotEmpty()) {
                Spacer(modifier = Modifier.height(22.dp))
                SectionHeader("Recently Opened")
                Spacer(modifier = Modifier.height(10.dp))

                state.recentFiles.take(5).forEach { recent ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .liquidGlassCard(shape = RoundedCornerShape(18.dp))
                            .bounceClick(onClick = { onOpenFile(recent.pathOrUri) }, pressedScale = 0.98f)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .liquidGlassCard(shape = RoundedCornerShape(12.dp), accentTinted = true),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = recent.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${Formatters.formatFileSize(recent.size)} • ${Formatters.formatDate(recent.openedAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = TextPrimary,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
fun CategoryPill(
    icon: ImageVector,
    title: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isDark = LocalGlarryPalette.current.isDark
    Column(
        modifier = modifier
            .bounceClick(onClick = onClick, pressedScale = 0.92f)
            .clip(RoundedCornerShape(16.dp))
            .padding(vertical = 6.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            color.copy(alpha = if (isDark) 0.30f else 0.24f),
                            color.copy(alpha = if (isDark) 0.14f else 0.10f)
                        )
                    )
                )
                .border(
                    width = 0.9.dp,
                    color = color.copy(alpha = if (isDark) 0.44f else 0.30f),
                    shape = RoundedCornerShape(14.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = color,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
