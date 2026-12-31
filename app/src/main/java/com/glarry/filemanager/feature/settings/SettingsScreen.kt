package com.glarry.filemanager.feature.settings

import android.os.Build
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.glarry.filemanager.BuildConfig
import com.glarry.filemanager.core.common.Formatters
import com.glarry.filemanager.core.design.AccentBlue
import com.glarry.filemanager.core.design.DividerColor
import com.glarry.filemanager.core.design.TextPrimary
import com.glarry.filemanager.core.design.TextSecondary
import com.glarry.filemanager.core.design.ThemeMode
import com.glarry.filemanager.core.design.ThemePreferences
import com.glarry.filemanager.core.design.glarryRadioColors
import com.glarry.filemanager.core.design.glarrySwitchColors
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassBrandMark
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassPillButton
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassPreset
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassSurface
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassTopBar
import com.glarry.filemanager.core.design.liquidglass.LocalLiquidBottomInset
import com.glarry.filemanager.core.design.liquidglass.liquidGlassCard

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenTransfers: () -> Unit = {},
    onOpenTrash: () -> Unit = {}
) {
    val state by viewModel.uiState.collectAsState()
    val themeMode by ThemePreferences.mode.collectAsState()
    val dynamicColor by ThemePreferences.dynamicColor.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val bottomInset = LocalLiquidBottomInset.current

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            LiquidGlassTopBar(
                title = "Settings",
                subtitle = "Theme, storage & privacy"
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp)
                    .padding(top = 6.dp, bottom = bottomInset)
            ) {
                SettingsSectionTitle("Appearance")
                Spacer(Modifier.height(8.dp))
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    cornerRadius = 24.dp,
                    preset = LiquidGlassPreset.Card,
                    useLiveBackdrop = false
                ) {
                    Column(Modifier.padding(vertical = 8.dp)) {
                        ThemeMode.values().forEachIndexed { idx, mode ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { ThemePreferences.setMode(mode) }
                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = themeMode == mode,
                                    onClick = { ThemePreferences.setMode(mode) },
                                    colors = glarryRadioColors()
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        mode.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextPrimary
                                    )
                                    if (mode == ThemeMode.SYSTEM) {
                                        Text(
                                            "Matches your phone's dark mode",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary
                                        )
                                    }
                                }
                            }
                            if (idx < ThemeMode.values().lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 18.dp),
                                    color = DividerColor
                                )
                            }
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp),
                                color = DividerColor
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "Use wallpaper colours",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = TextPrimary
                                    )
                                    Text(
                                        "Adapts Liquid Glass aurora tints to your wallpaper.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Switch(
                                    checked = dynamicColor,
                                    onCheckedChange = { ThemePreferences.setDynamicColor(it) },
                                    colors = glarrySwitchColors()
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))
                SettingsSectionTitle("Tools")
                Spacer(Modifier.height(8.dp))
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    cornerRadius = 24.dp,
                    preset = LiquidGlassPreset.Card,
                    useLiveBackdrop = false
                ) {
                    Column {
                        ToolRow(
                            icon = Icons.Rounded.SwapVert,
                            title = "Transfer Center",
                            subtitle = "Uploads, downloads and large copies",
                            onClick = onOpenTransfers
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp), color = DividerColor)
                        ToolRow(
                            icon = Icons.Rounded.Delete,
                            title = "Trash",
                            subtitle = "Restore deleted files, or empty the bin",
                            onClick = onOpenTrash
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))
                SettingsSectionTitle("Storage & Cache")
                Spacer(Modifier.height(8.dp))
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    cornerRadius = 24.dp,
                    preset = LiquidGlassPreset.Card,
                    useLiveBackdrop = false
                ) {
                    Column {
                        Row(
                            Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Show hidden files", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                                Text(
                                    "Display dotfiles and hidden folders in the Files tab.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Switch(
                                checked = state.showHiddenFiles,
                                onCheckedChange = viewModel::setShowHiddenFiles,
                                colors = glarrySwitchColors()
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp), color = DividerColor)
                        Row(
                            Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("Offline Drive previews", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                                Text(
                                    "Optional thumbnails only, up to 50 MB on unmetered networks.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Switch(
                                checked = state.offlinePreviews,
                                onCheckedChange = viewModel::setOfflinePreviews,
                                colors = glarrySwitchColors()
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 18.dp), color = DividerColor)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .liquidGlassCard(shape = RoundedCornerShape(12.dp), accentTinted = true),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CleaningServices,
                                    contentDescription = null,
                                    tint = AccentBlue,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Thumbnail & Temp Cache",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "Used: ${Formatters.formatFileSize(state.cacheSizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            LiquidGlassPillButton(
                                text = "Clear",
                                onClick = { viewModel.clearCache() },
                                enabled = !state.isClearingCache,
                                primary = true,
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 9.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(22.dp))
                SettingsSectionTitle("Privacy & Security")
                Spacer(Modifier.height(8.dp))
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    cornerRadius = 24.dp,
                    preset = LiquidGlassPreset.Card,
                    useLiveBackdrop = false
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .liquidGlassCard(shape = RoundedCornerShape(12.dp), accentTinted = true),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Security,
                                    contentDescription = null,
                                    tint = AccentBlue,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "Your files and Google Drive",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Local browsing and previews run on this device. When you choose an upload, Cloud Drive sends the selected file to the Google Drive account you chose. Google handles sign-in and Drive authorization; access tokens stay in memory and are not stored by Cloud Drive.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))
                SettingsSectionTitle("About")
                Spacer(Modifier.height(8.dp))
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    cornerRadius = 24.dp,
                    preset = LiquidGlassPreset.Card,
                    useLiveBackdrop = false
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidGlassBrandMark(size = 54.dp, cornerRadius = 15.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "Cloud Drive — Liquid Glass",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Text(
                                text = "Version ${BuildConfig.VERSION_NAME} • ${BuildConfig.APPLICATION_ID}",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Jetpack Compose, AGSL Liquid Glass shaders, Room, Media3 & Drive API v3.",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomInset)
        )
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = TextPrimary,
        modifier = Modifier.padding(horizontal = 6.dp)
    )
}

@Composable
private fun ToolRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .liquidGlassCard(shape = RoundedCornerShape(12.dp), accentTinted = true),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = AccentBlue, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextSecondary)
    }
}
