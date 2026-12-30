package com.glarry.filemanager.core.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Android
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxColors
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButtonColors
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.glarry.filemanager.core.common.PathFormatters
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassPillButton
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassPreset
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassProgressBar
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassSurface
import com.glarry.filemanager.core.design.liquidglass.LiquidWaterNavBar
import com.glarry.filemanager.core.design.liquidglass.liquidGlassCard
import com.glarry.filemanager.domain.model.FileCategory
import com.glarry.filemanager.domain.model.StorageItem

/**
 * Shared high-contrast Liquid Glass control palettes tuned for Light, Dark, AMOLED, and Material You.
 */
@Composable
fun glarrySwitchColors(): SwitchColors {
    val palette = LocalGlarryPalette.current
    return SwitchDefaults.colors(
        checkedThumbColor = Color.White,
        checkedTrackColor = palette.accent,
        checkedBorderColor = palette.accentSecondary.copy(alpha = 0.7f),
        uncheckedThumbColor = if (palette.isDark) Color(0xFFE2E8F0) else Color.White,
        uncheckedTrackColor = if (palette.isDark) Color.White.copy(alpha = 0.14f) else Color(0xFF94A3B8).copy(alpha = 0.36f),
        uncheckedBorderColor = if (palette.isDark) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.75f)
    )
}

@Composable
fun glarryRadioColors(): RadioButtonColors = RadioButtonDefaults.colors(
    selectedColor = AccentBlue,
    unselectedColor = TextSecondary
)

@Composable
fun glarryCheckboxColors(): CheckboxColors = CheckboxDefaults.colors(
    checkedColor = AccentBlue,
    checkmarkColor = if (LocalGlarryPalette.current.isDark) Color(0xFF041427) else Color.White,
    uncheckedColor = TextSecondary
)

@Composable
fun glarryFilterChipColors(): SelectableChipColors {
    val palette = LocalGlarryPalette.current
    return FilterChipDefaults.filterChipColors(
        containerColor = palette.glassSurface,
        labelColor = palette.textPrimary,
        iconColor = palette.textSecondary,
        selectedContainerColor = palette.accentSoft,
        selectedLabelColor = palette.accent,
        selectedLeadingIconColor = palette.accent
    )
}

@Composable
fun glarryFilterChipBorder(selected: Boolean): BorderStroke {
    val palette = LocalGlarryPalette.current
    return BorderStroke(
        width = 1.dp,
        color = if (selected) palette.accent.copy(alpha = 0.58f) else palette.border
    )
}

@Composable
fun glarryPrimaryButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = AccentBlue,
    contentColor = if (LocalGlarryPalette.current.isDark) Color(0xFF041427) else Color.White,
    disabledContainerColor = SurfaceVariant,
    disabledContentColor = TextTertiary
)

@Composable
fun glarryDangerButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = DangerRed,
    contentColor = Color.White,
    disabledContainerColor = SurfaceVariant,
    disabledContentColor = TextTertiary
)

/**
 * Water-style floating Liquid Glass navigation dock (delegates to [LiquidWaterNavBar]).
 */
@Composable
fun GlarryBottomBar(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    minimized: Boolean = false
) {
    LiquidWaterNavBar(
        currentRoute = currentRoute,
        onNavigate = onNavigate,
        minimized = minimized
    )
}

@Composable
fun FileCategoryIcon(
    category: FileCategory,
    isDirectory: Boolean,
    modifier: Modifier = Modifier
) {
    val icon: ImageVector
    val color: Color

    when {
        isDirectory -> {
            icon = Icons.Rounded.Folder
            color = FolderYellow
        }
        category == FileCategory.IMAGES -> {
            icon = Icons.Rounded.Image
            color = ImagePurple
        }
        category == FileCategory.VIDEOS -> {
            icon = Icons.Rounded.Movie
            color = VideoRed
        }
        category == FileCategory.AUDIO -> {
            icon = Icons.Rounded.AudioFile
            color = AudioGreen
        }
        category == FileCategory.DOCUMENTS -> {
            icon = Icons.Rounded.Description
            color = DocumentBlue
        }
        category == FileCategory.ARCHIVES -> {
            icon = Icons.Rounded.Archive
            color = ArchiveOrange
        }
        category == FileCategory.APK -> {
            icon = Icons.Rounded.Android
            color = ApkTeal
        }
        category == FileCategory.CODE -> {
            icon = Icons.Rounded.Code
            color = CodeCyan
        }
        else -> {
            icon = Icons.Rounded.InsertDriveFile
            color = TextSecondary
        }
    }

    val isDark = LocalGlarryPalette.current.isDark
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        color.copy(alpha = if (isDark) 0.28f else 0.22f),
                        color.copy(alpha = if (isDark) 0.14f else 0.10f)
                    )
                )
            )
            .border(
                width = 0.85.dp,
                color = color.copy(alpha = if (isDark) 0.42f else 0.28f),
                shape = RoundedCornerShape(14.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(23.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileRowItem(
    item: StorageItem,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    onFavoriteToggle: (() -> Unit)? = null,
    onMoreOptions: (() -> Unit)? = null,
    showPath: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clickableModifier = if (onLongClick != null) {
        Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
    } else {
        Modifier.combinedClickable(onClick = onClick)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .liquidGlassCard(
                shape = RoundedCornerShape(18.dp),
                elevated = isSelected,
                accentTinted = isSelected,
                borderWidth = if (isSelected) 1.3.dp else 0.9.dp
            )
            .then(clickableModifier)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSelectionMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = null,
                    colors = glarryCheckboxColors(),
                    modifier = Modifier.padding(end = 8.dp)
                )
            }

            if (!item.isDirectory && (item.category == FileCategory.IMAGES || item.category == FileCategory.VIDEOS) && item.thumbnailUri != null) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SurfaceVariant)
                        .border(0.8.dp, BorderSubtle, RoundedCornerShape(14.dp))
                ) {
                    AsyncImage(
                        model = remember(item.id, item.thumbnailUri) {
                            ImageRequest.Builder(context)
                                .data(item.thumbnailUri)
                                .diskCachePolicy(if (item.accountId != null) CachePolicy.DISABLED else CachePolicy.ENABLED)
                                .size(128)
                                .crossfade(false)
                                .build()
                        },
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                FileCategoryIcon(
                    category = item.category,
                    isDirectory = item.isDirectory,
                    modifier = Modifier.size(46.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                val subtitle = if (item.isDirectory) {
                    if (item.childCount > 0) "${item.childCount} items • ${Formatters.formatDate(item.modifiedAt)}"
                    else "Folder • ${Formatters.formatDate(item.modifiedAt)}"
                } else if (showPath) {
                    val folder = PathFormatters.compactFolder(item.displayFolder, maxSegments = 2)
                    if (folder.isNotBlank()) "${Formatters.formatFileSize(item.size)} • $folder"
                    else "${Formatters.formatFileSize(item.size)} • ${Formatters.formatDate(item.modifiedAt)}"
                } else {
                    "${Formatters.formatFileSize(item.size)} • ${Formatters.formatDate(item.modifiedAt)}"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (onFavoriteToggle != null && !isSelectionMode) {
                IconButton(onClick = onFavoriteToggle, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = if (item.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (item.isFavorite) DangerRed else TextTertiary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            if (onMoreOptions != null && !isSelectionMode) {
                IconButton(onClick = onMoreOptions, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "More",
                        tint = TextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileGridItem(
    item: StorageItem,
    isSelectionMode: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clickableModifier = if (onLongClick != null) {
        Modifier.combinedClickable(onClick = onClick, onLongClick = onLongClick)
    } else {
        Modifier.combinedClickable(onClick = onClick)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassCard(
                shape = RoundedCornerShape(20.dp),
                elevated = isSelected,
                accentTinted = isSelected,
                borderWidth = if (isSelected) 1.6.dp else 1.dp
            )
            .then(clickableModifier)
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SurfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (!item.isDirectory && (item.category == FileCategory.IMAGES || item.category == FileCategory.VIDEOS) && item.thumbnailUri != null) {
                    AsyncImage(
                        model = remember(item.id, item.thumbnailUri) {
                            ImageRequest.Builder(context)
                                .data(item.thumbnailUri)
                                .diskCachePolicy(if (item.accountId != null) CachePolicy.DISABLED else CachePolicy.ENABLED)
                                .size(240)
                                .crossfade(false)
                                .build()
                        },
                        contentDescription = item.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    FileCategoryIcon(
                        category = item.category,
                        isDirectory = item.isDirectory,
                        modifier = Modifier.size(50.dp)
                    )
                }

                if (isSelectionMode) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) Color.White else Color.Black.copy(alpha = 0.28f))
                    ) {
                        Icon(
                            imageVector = if (isSelected) Icons.Filled.CheckCircle else Icons.Outlined.CheckCircleOutline,
                            contentDescription = null,
                            tint = if (isSelected) AccentBlue else Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(7.dp))

            Text(
                text = item.name,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = if (item.isDirectory) {
                    if (item.childCount > 0) "${item.childCount} items" else "Folder"
                } else Formatters.formatFileSize(item.size),
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    message: String,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        LiquidGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            cornerRadius = 28.dp,
            preset = LiquidGlassPreset.Card,
            useLiveBackdrop = false
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .liquidGlassCard(shape = CircleShape, accentTinted = true),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = AccentBlue,
                        modifier = Modifier.size(34.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )

                if (actionLabel != null && onActionClick != null) {
                    Spacer(modifier = Modifier.height(20.dp))
                    LiquidGlassPillButton(
                        text = actionLabel,
                        onClick = onActionClick,
                        primary = true,
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun StorageUsageBar(
    usedBytes: Long,
    totalBytes: Long,
    label: String = "Internal Storage"
) {
    val palette = LocalGlarryPalette.current
    val usedFormatted = Formatters.formatFileSize(usedBytes)
    val totalFormatted = Formatters.formatFileSize(totalBytes)
    val progress = if (totalBytes > 0) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    val pct = (progress * 100).toInt()

    LiquidGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        cornerRadius = 24.dp,
        preset = LiquidGlassPreset.Card,
        useLiveBackdrop = false
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "$usedFormatted of $totalFormatted used",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .liquidGlassCard(shape = RoundedCornerShape(999.dp), accentTinted = true)
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (progress > 0.9f) palette.danger else palette.accent
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            LiquidGlassProgressBar(
                progress = progress,
                height = 10.dp,
                danger = progress > 0.9f
            )
        }
    }
}

@Composable
fun RenameDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var newName by remember { mutableStateOf(currentName) }
    val palette = LocalGlarryPalette.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (palette.isDark) Color(0xFF0E1A30).copy(alpha = 0.94f) else Color(0xFFF6FAFF).copy(alpha = 0.96f),
        shape = RoundedCornerShape(28.dp),
        title = { Text("Rename", fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text("New Name") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AccentBlue,
                    unfocusedBorderColor = BorderSubtle,
                    focusedLabelColor = AccentBlue
                )
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (newName.isNotBlank() && newName != currentName) {
                        onConfirm(newName.trim())
                    }
                },
                shape = RoundedCornerShape(999.dp),
                colors = glarryPrimaryButtonColors()
            ) {
                Text("Rename")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
fun CreateFolderDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var folderName by remember { mutableStateOf("") }
    val palette = LocalGlarryPalette.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (palette.isDark) Color(0xFF0E1A30).copy(alpha = 0.94f) else Color(0xFFF6FAFF).copy(alpha = 0.96f),
        shape = RoundedCornerShape(28.dp),
        title = { Text("New Folder", fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = folderName,
                onValueChange = { folderName = it },
                label = { Text("Folder Name") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AccentBlue,
                    unfocusedBorderColor = BorderSubtle,
                    focusedLabelColor = AccentBlue
                )
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    if (folderName.isNotBlank()) {
                        onConfirm(folderName.trim())
                    }
                },
                shape = RoundedCornerShape(999.dp),
                colors = glarryPrimaryButtonColors()
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
fun ConfirmDeleteDialog(
    itemCount: Int,
    itemName: String? = null,
    trashMode: Boolean = false,
    localTrash: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val palette = LocalGlarryPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (palette.isDark) Color(0xFF0E1A30).copy(alpha = 0.94f) else Color(0xFFF6FAFF).copy(alpha = 0.96f),
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                when {
                    trashMode -> "Move to Drive trash?"
                    localTrash -> "Move to Trash?"
                    else -> "Delete Permanently"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            val what = if (itemCount == 1 && itemName != null) "\"$itemName\"" else "$itemCount items"
            val msg = when {
                trashMode -> "Move $what to your Google Drive trash? You can restore it for 30 days."
                localTrash -> "Move $what to Trash? You can restore it within 30 days."
                else -> "Are you sure you want to permanently delete $what? This cannot be undone."
            }
            Text(msg, color = TextSecondary)
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = RoundedCornerShape(999.dp),
                colors = glarryDangerButtonColors()
            ) {
                Text(if (trashMode || localTrash) "Move to trash" else "Delete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

data class SheetAction(
    val label: String,
    val icon: ImageVector,
    val destructive: Boolean = false,
    val onClick: () -> Unit
)

/** Translucent Liquid Glass bottom sheet shown on long-press / "more". */
@Composable
fun ItemActionsSheet(
    title: String,
    subtitle: String? = null,
    actions: List<SheetAction>,
    onDismiss: () -> Unit
) {
    val palette = LocalGlarryPalette.current
    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = if (palette.isDark) Color(0xFF0B1629).copy(alpha = 0.92f) else Color(0xFFF4F9FF).copy(alpha = 0.94f),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
    ) {
        Column(modifier = Modifier.padding(bottom = 28.dp)) {
            Column(Modifier.padding(horizontal = 24.dp, vertical = 4.dp)) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            actions.forEach { action ->
                val tint = if (action.destructive) DangerRed else TextPrimary
                val iconBg = if (action.destructive) DangerRedSoft else AccentBlueSoft
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 3.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .combinedClickable(onClick = { onDismiss(); action.onClick() })
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(iconBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            action.icon,
                            contentDescription = null,
                            tint = if (action.destructive) DangerRed else AccentBlue,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(
                        action.label,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.Medium,
                        color = tint
                    )
                }
            }
        }
    }
}

@Composable
fun ItemDetailsDialog(item: StorageItem, onDismiss: () -> Unit) {
    val palette = LocalGlarryPalette.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (palette.isDark) Color(0xFF0E1A30).copy(alpha = 0.94f) else Color(0xFFF6FAFF).copy(alpha = 0.96f),
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                "Details",
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DetailLine("Name", item.name)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Location", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            PathFormatters.compactPath(item.path, maxSegments = 4).ifBlank { item.path },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        )
                    }
                }
                if (!item.isDirectory) DetailLine("Size", Formatters.formatFileSize(item.size))
                DetailLine("Type", if (item.isDirectory) "Folder" else item.mimeType)
                DetailLine("Modified", Formatters.formatDate(item.modifiedAt))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = AccentBlue, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
fun DetailLine(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        Text(value, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
    }
}
