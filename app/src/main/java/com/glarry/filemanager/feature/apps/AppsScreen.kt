package com.glarry.filemanager.feature.apps

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.glarry.filemanager.core.common.FileActions
import com.glarry.filemanager.core.common.Formatters
import com.glarry.filemanager.core.design.*
import com.glarry.filemanager.core.design.liquidglass.*
import com.glarry.filemanager.data.apps.ApkStatus
import com.glarry.filemanager.data.apps.AppEntry
import com.glarry.filemanager.data.apps.AppSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private object AppIconCache {
    private val cache = LruCache<String, Bitmap>(250)
    fun get(k: String): Bitmap? = cache.get(k)
    fun load(context: Context, e: AppEntry): Bitmap? {
        cache.get(e.key)?.let { return it }
        val pm = context.packageManager
        val bmp = try {
            val d = if (e.source == AppSource.APK_FILE) {
                val info = pm.getPackageArchiveInfo(e.apkPath ?: return null, 0)
                info?.applicationInfo?.also { it.sourceDir = e.apkPath; it.publicSourceDir = e.apkPath }?.loadIcon(pm)
            } else pm.getApplicationIcon(e.packageName)
            d?.toBitmap(112, 112)
        } catch (t: Throwable) { null }
        if (bmp != null) cache.put(e.key, bmp)
        return bmp
    }
}

@Composable
private fun AppIcon(entry: AppEntry, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(AppIconCache.get(entry.key)?.asImageBitmap(), entry.key) {
        if (value == null) value = withContext(Dispatchers.IO) { AppIconCache.load(context, entry) }?.asImageBitmap()
    }
    Box(
        modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceVariant)
            .border(0.8.dp, BorderSubtle, RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center
    ) {
        val b = bitmap
        if (b != null) Image(b, entry.label, Modifier.fillMaxSize())
        else Icon(Icons.Rounded.Android, null, tint = ApkTeal)
    }
}

@Composable
fun AppsScreen(
    viewModel: AppsViewModel,
    onBack: () -> Unit,
    onOpenApk: (String, String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val bottomInset = LocalLiquidBottomInset.current
    var searchOpen by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var actionsFor by remember { mutableStateOf<AppEntry?>(null) }
    var deleteFor by remember { mutableStateOf<AppEntry?>(null) }

    LaunchedEffect(Unit) { viewModel.ensureLoaded() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { if (state.snapshot != null) viewModel.refresh() }
    LaunchedEffect(state.message) { state.message?.let { snackbar.showSnackbar(it); viewModel.consumeMessage() } }
    BackHandler(enabled = searchOpen) { searchOpen = false; viewModel.setQuery("") }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            LiquidGlassTopBar(
                title = "Apps",
                subtitle = "${state.visible.size} shown",
                onBack = onBack,
                actions = {
                    LiquidGlassIconButton(
                        icon = if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = "Search",
                        onClick = { searchOpen = !searchOpen; if (!searchOpen) viewModel.setQuery("") },
                        size = 36.dp
                    )
                    Box {
                        LiquidGlassIconButton(Icons.Rounded.SwapVert, "Sort", { sortMenu = true }, size = 36.dp)
                        DropdownMenu(sortMenu, { sortMenu = false }) {
                            AppsSort.values().forEach { s ->
                                DropdownMenuItem(
                                    text = { Text(s.label) },
                                    trailingIcon = { if (s == state.sort) Icon(Icons.Rounded.Check, null, tint = AccentBlue) },
                                    onClick = { viewModel.setSort(s); sortMenu = false }
                                )
                            }
                        }
                    }
                },
                bottomContent = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AnimatedVisibility(searchOpen) {
                            LiquidGlassSearchBar(
                                query = state.query,
                                onQueryChange = viewModel::setQuery,
                                placeholder = "Search apps"
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AppsTab.values().toList()) { t ->
                                LiquidGlassChip(
                                    label = "${t.label} · ${state.countFor(t)}",
                                    selected = state.tab == t,
                                    onClick = { viewModel.setTab(t) }
                                )
                            }
                        }
                    }
                }
            )

            Box(Modifier.weight(1f).fillMaxWidth()) {
                val list = state.visible
                when {
                    state.isLoading -> SkeletonList()
                    list.isEmpty() -> EmptyStateView(
                        icon = Icons.Rounded.Android,
                        title = when (state.tab) {
                            AppsTab.NOT_INSTALLED -> "No pending APKs"
                            AppsTab.APK_FILES -> "No APK files found"
                            else -> "No apps found"
                        },
                        message = when (state.tab) {
                            AppsTab.NOT_INSTALLED -> "Downloaded APKs that aren't installed yet will appear here."
                            AppsTab.APK_FILES -> "APK files stored on this device will appear here."
                            else -> "Try a different search."
                        },
                        actionLabel = "Rescan",
                        onActionClick = { viewModel.refresh() }
                    )
                    else -> LazyColumn(
                        Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 6.dp, bottom = bottomInset)
                    ) {
                        items(list, key = { it.key }, contentType = { "app" }) { app ->
                            AppRow(
                                app,
                                onClick = {
                                    if (app.source == AppSource.APK_FILE && (app.apkPath != null || app.apkUri != null)) {
                                        onOpenApk(app.apkPath ?: app.apkUri!!, app.label)
                                    } else {
                                        actionsFor = app
                                    }
                                },
                                modifier = Modifier.animateItem()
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

    actionsFor?.let { app ->
        val actions = buildList {
            when (app.source) {
                AppSource.APK_FILE -> {
                    val label = when (app.apkStatus) {
                        ApkStatus.UPDATE_AVAILABLE -> "Update"
                        ApkStatus.INSTALLED, ApkStatus.OLDER_VERSION -> "Reinstall"
                        else -> "Install"
                    }
                    add(SheetAction(label, Icons.Rounded.InstallMobile) {
                        val target = app.apkPath ?: app.apkUri
                        if (target != null) {
                            onOpenApk(target, app.label)
                        }
                    })
                    add(SheetAction("Share APK", Icons.Rounded.Share) {
                        when {
                            app.apkPath != null -> FileActions.share(context, listOf(File(app.apkPath)))
                            app.apkUri != null -> FileActions.shareUris(context, listOf(android.net.Uri.parse(app.apkUri)), listOf("application/vnd.android.package-archive"))
                        }
                    })
                    add(SheetAction("Delete APK file", Icons.Rounded.Delete, destructive = true) { deleteFor = app })
                }
                AppSource.INSTALLED -> {
                    add(SheetAction("Open", Icons.AutoMirrored.Rounded.OpenInNew) { FileActions.launchApp(context, app.packageName) })
                    add(SheetAction("App info", Icons.Rounded.Info) { FileActions.appInfo(context, app.packageName) })
                    add(SheetAction("Back up APK", Icons.Rounded.Save) { viewModel.backup(app) })
                    add(SheetAction("Uninstall", Icons.Rounded.Delete, destructive = true) { FileActions.uninstall(context, app.packageName) })
                }
                AppSource.SYSTEM -> {
                    add(SheetAction("Open", Icons.AutoMirrored.Rounded.OpenInNew) { FileActions.launchApp(context, app.packageName) })
                    add(SheetAction("App info", Icons.Rounded.Info) { FileActions.appInfo(context, app.packageName) })
                    add(SheetAction("Back up APK", Icons.Rounded.Save) { viewModel.backup(app) })
                }
            }
        }
        ItemActionsSheet(app.label, app.packageName.ifBlank { null }, actions) { actionsFor = null }
    }

    deleteFor?.let { app ->
        ConfirmDeleteDialog(1, app.label, localTrash = true, onDismiss = { deleteFor = null }, onConfirm = { viewModel.deleteApk(app); deleteFor = null })
    }
}

@Composable
private fun AppRow(app: AppEntry, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .liquidGlassCard(shape = RoundedCornerShape(18.dp))
            .bounceClick(onClick = onClick, pressedScale = 0.98f)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(app, Modifier.size(46.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(app.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = buildString {
                if (app.versionName.isNotBlank()) append("v${app.versionName} • ")
                append(Formatters.formatFileSize(app.sizeBytes))
                if (app.source != AppSource.APK_FILE) append(" • ${Formatters.formatDate(app.updatedAt)}")
            }
            Text(sub, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        app.apkStatus?.let { s ->
            val (txt, bg, fg) = when (s) {
                ApkStatus.NOT_INSTALLED -> Triple("Not installed", WarningOrangeSoft, WarningOrange)
                ApkStatus.UPDATE_AVAILABLE -> Triple("Update", AccentBlueSoft, AccentBlue)
                ApkStatus.INSTALLED -> Triple("Installed", SuccessGreenSoft, SuccessGreen)
                ApkStatus.OLDER_VERSION -> Triple("Older", SurfaceVariant, TextSecondary)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(bg)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(txt, color = fg, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }
    }
}
