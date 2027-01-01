package com.glarry.filemanager

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.glarry.filemanager.core.common.FileActions
import com.glarry.filemanager.core.design.AccentBlue
import com.glarry.filemanager.core.design.GlarryTheme
import com.glarry.filemanager.core.design.TextPrimary
import com.glarry.filemanager.core.design.TextSecondary
import com.glarry.filemanager.core.design.liquidglass.LiquidAmbientBackground
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassPillButton
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassPreset
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassSurface
import com.glarry.filemanager.core.design.liquidglass.LiquidScrollController
import com.glarry.filemanager.core.design.liquidglass.LiquidWaterNavBar
import com.glarry.filemanager.core.design.liquidglass.LocalLiquidBackdrop
import com.glarry.filemanager.core.design.liquidglass.LocalLiquidBottomInset
import com.glarry.filemanager.core.design.liquidglass.LocalLiquidScrollController
import com.glarry.filemanager.core.design.liquidglass.liquidBackdropSource
import com.glarry.filemanager.core.design.liquidglass.liquidGlassCard
import com.glarry.filemanager.core.design.liquidglass.rememberLiquidBackdropState
import com.glarry.filemanager.core.navigation.NavRoute
import com.glarry.filemanager.core.permissions.PermissionHelper
import com.glarry.filemanager.core.preferences.AppPreferences
import com.glarry.filemanager.data.local.MediaTrashRequests
import com.glarry.filemanager.domain.model.FileCategory
import com.glarry.filemanager.domain.model.MediaEntry
import com.glarry.filemanager.domain.model.StorageItem
import com.glarry.filemanager.domain.model.StorageProviderType
import com.glarry.filemanager.domain.model.toMediaEntry
import com.glarry.filemanager.feature.apps.ApkInstallerDialog
import com.glarry.filemanager.feature.apps.AppsScreen
import com.glarry.filemanager.feature.apps.AppsViewModel
import com.glarry.filemanager.feature.category.AudioPlayerDialog
import com.glarry.filemanager.feature.category.CategoryScreen
import com.glarry.filemanager.feature.category.CategoryViewModel
import com.glarry.filemanager.feature.drives.DrivesScreen
import com.glarry.filemanager.feature.drives.DrivesViewModel
import com.glarry.filemanager.feature.drives.SaveToDriveDialog
import com.glarry.filemanager.feature.drives.UploadCandidate
import com.glarry.filemanager.feature.files.FilesScreen
import com.glarry.filemanager.feature.files.FilesViewModel
import com.glarry.filemanager.feature.gallery.GalleryRequest
import com.glarry.filemanager.feature.gallery.GalleryScreen
import com.glarry.filemanager.feature.gallery.GalleryViewModel
import com.glarry.filemanager.feature.gallery.TAB_PHOTOS
import com.glarry.filemanager.feature.gallery.TAB_VIDEOS
import com.glarry.filemanager.feature.home.HomeScreen
import com.glarry.filemanager.feature.home.HomeViewModel
import com.glarry.filemanager.feature.onboarding.OnboardingScreen
import com.glarry.filemanager.feature.preview.CodeViewerScreen
import com.glarry.filemanager.feature.preview.MediaViewer
import com.glarry.filemanager.feature.projects.ProjectsScreen
import com.glarry.filemanager.feature.projects.ProjectsViewModel
import com.glarry.filemanager.feature.settings.SettingsScreen
import com.glarry.filemanager.feature.settings.SettingsViewModel
import com.glarry.filemanager.feature.splash.GlarrySplashScreen
import com.glarry.filemanager.feature.transfers.TransfersScreen
import com.glarry.filemanager.feature.transfers.TransfersViewModel
import com.glarry.filemanager.feature.trash.TrashScreen
import com.glarry.filemanager.feature.trash.TrashViewModel
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContent {
            GlarryTheme {
                var showSplash by rememberSaveable { mutableStateOf(true) }
                Box(Modifier.fillMaxSize()) {
                    MainAppScreen()
                    if (showSplash) {
                        GlarrySplashScreen(onFinished = { showSplash = false })
                    }
                }
            }
        }
    }
}

private data class ViewerRequest(val items: List<MediaEntry>, val index: Int)
private data class AudioRequest(val tracks: List<StorageItem>, val initial: StorageItem)
private data class CodeRequest(val pathOrUri: String, val name: String?)
private data class ApkRequest(val pathOrUri: String, val name: String?)

private const val OVERLAY_APPS = "apps"
private const val OVERLAY_CATEGORY = "category:"
private const val OVERLAY_TRANSFERS = "transfers"
private const val OVERLAY_TRASH = "trash"

@Composable
fun MainAppScreen() {
    val context = LocalContext.current

    var currentRoute by rememberSaveable { mutableStateOf(NavRoute.Home.route) }
    var overlay by rememberSaveable { mutableStateOf<String?>(null) }
    var lastOverlay by rememberSaveable { mutableStateOf<String?>(null) }
    var utilityOverlay by rememberSaveable { mutableStateOf<String?>(null) }
    var galleryRequest by remember { mutableStateOf(GalleryRequest()) }
    var viewer by remember { mutableStateOf<ViewerRequest?>(null) }
    var audioRequest by remember { mutableStateOf<AudioRequest?>(null) }
    var codeRequest by remember { mutableStateOf<CodeRequest?>(null) }
    var apkRequest by remember { mutableStateOf<ApkRequest?>(null) }
    var uploadRequest by remember { mutableStateOf<List<UploadCandidate>?>(null) }

    val mediaTrashLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        MediaTrashRequests.onResult(result.resultCode)
    }
    DisposableEffect(mediaTrashLauncher) {
        MediaTrashRequests.attach { pendingIntent ->
            try {
                mediaTrashLauncher.launch(IntentSenderRequest.Builder(pendingIntent).build())
            } catch (_: Exception) {
                MediaTrashRequests.onResult(android.app.Activity.RESULT_CANCELED)
            }
        }
        onDispose { MediaTrashRequests.detach() }
    }

    val homeVm: HomeViewModel = viewModel()
    val galleryVm: GalleryViewModel = viewModel()
    val filesVm: FilesViewModel = viewModel()
    val drivesVm: DrivesViewModel = viewModel()
    val categoryVm: CategoryViewModel = viewModel()
    val appsVm: AppsViewModel = viewModel()
    val transfersVm: TransfersViewModel = viewModel()
    val trashVm: TrashViewModel = viewModel()

    val onboarded by AppPreferences.onboarded.collectAsState()
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    if (!onboarded) {
        Box(Modifier.fillMaxSize()) {
            LiquidAmbientBackground()
            OnboardingScreen(
                onGetStarted = { AppPreferences.completeOnboarding() },
                onConnectDrive = {
                    AppPreferences.completeOnboarding()
                    currentRoute = NavRoute.Drives.route
                }
            )
        }
        return
    }

    var hasPermission by remember { mutableStateOf(PermissionHelper.hasStoragePermission(context)) }
    var skippedPermission by rememberSaveable { mutableStateOf(false) }
    val legacyPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasPermission = PermissionHelper.hasStoragePermission(context)
    }
    val mediaPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (PermissionHelper.hasMediaPermissions(context)) {
            galleryVm.loadLocal()
            homeVm.loadData()
        }
    }
    val settingsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        hasPermission = PermissionHelper.hasStoragePermission(context)
        if (hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !PermissionHelper.hasMediaPermissions(context)
        ) {
            runCatching {
                mediaPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.READ_MEDIA_IMAGES,
                        Manifest.permission.READ_MEDIA_VIDEO,
                        Manifest.permission.READ_MEDIA_AUDIO
                    )
                )
            }
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val granted = PermissionHelper.hasStoragePermission(context)
        if (granted && !hasPermission) {
            homeVm.loadData()
            galleryVm.loadLocal()
            filesVm.loadDirectory(filesVm.uiState.value.currentDirectory)
        }
        hasPermission = granted
    }

    fun requestPermission() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                settingsLauncher.launch(PermissionHelper.requestManageStorageIntent(context))
            } else {
                legacyPermissionLauncher.launch(
                    arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                )
            }
        } catch (_: Exception) {
            FileActions.toast(context, "Please grant storage access from system settings")
        }
    }

    LaunchedEffect(onboarded, hasPermission, skippedPermission) {
        if (onboarded && (hasPermission || skippedPermission) &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            runCatching { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
    }

    fun openOverlay(key: String) { overlay = key; lastOverlay = key }
    fun openMedia(items: List<StorageItem>, index: Int) {
        if (items.isEmpty()) return
        viewer = ViewerRequest(items.map { it.toMediaEntry() }, index)
    }
    fun openGallery(tab: Int) {
        galleryRequest = GalleryRequest(tab, galleryRequest.nonce + 1)
        overlay = null
        currentRoute = NavRoute.Gallery.route
    }
    fun openPath(path: String) {
        if (path.startsWith("content://", ignoreCase = true)) {
            val uri = Uri.parse(path)
            val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull() ?: "*/*"
            val name = uri.lastPathSegment?.substringAfterLast('/')
            val ext = name?.substringAfterLast('.', "")?.lowercase().orEmpty()
            when {
                mime == "application/vnd.android.package-archive" || ext == "apk" -> {
                    apkRequest = ApkRequest(path, name)
                }
                mime.startsWith("image/") && mime != "image/svg+xml" -> {
                    viewer = ViewerRequest(listOf(MediaEntry(path, name ?: "Image", false, localUri = path)), 0)
                }
                mime.startsWith("video/") -> {
                    viewer = ViewerRequest(listOf(MediaEntry(path, name ?: "Video", true, localUri = path)), 0)
                }
                mime.startsWith("audio/") -> {
                    val item = StorageItem(
                        id = "uri_${uri.hashCode()}",
                        provider = StorageProviderType.LOCAL,
                        name = name ?: "Audio",
                        path = path,
                        uriString = path,
                        mimeType = mime,
                        extension = ext,
                        size = 0L,
                        modifiedAt = System.currentTimeMillis(),
                        isDirectory = false,
                        category = FileCategory.AUDIO
                    )
                    audioRequest = AudioRequest(listOf(item), item)
                }
                mime.startsWith("text/") || mime in setOf("application/json", "application/xml", "application/javascript", "image/svg+xml") || ext in StorageItem.CODE_EXTENSIONS -> {
                    codeRequest = CodeRequest(path, name)
                }
                else -> FileActions.openUri(context, uri, mime)
            }
            return
        }
        val file = File(path)
        if (!file.exists()) {
            FileActions.toast(context, "File no longer exists")
            return
        }
        val ext = file.extension.lowercase()
        when {
            ext == "apk" -> {
                apkRequest = ApkRequest(file.absolutePath, file.name)
            }
            ext in setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif") ->
                viewer = ViewerRequest(listOf(MediaEntry(path, file.name, false, localPath = path, size = file.length(), modifiedAt = file.lastModified())), 0)
            ext in StorageItem.CODE_EXTENSIONS -> {
                codeRequest = CodeRequest(file.absolutePath, file.name)
            }
            ext in StorageItem.VIDEO_EXTENSIONS ->
                viewer = ViewerRequest(listOf(MediaEntry(path, file.name, true, localPath = path, size = file.length(), modifiedAt = file.lastModified())), 0)
            ext in StorageItem.AUDIO_EXTENSIONS -> {
                val item = StorageItem(
                    id = "local_${file.absolutePath.hashCode()}",
                    provider = StorageProviderType.LOCAL,
                    name = file.name,
                    path = file.absolutePath,
                    uriString = Uri.fromFile(file).toString(),
                    mimeType = FileActions.mimeOf(file),
                    extension = ext,
                    size = file.length(),
                    modifiedAt = file.lastModified(),
                    isDirectory = false,
                    category = FileCategory.AUDIO
                )
                audioRequest = AudioRequest(listOf(item), item)
            }
            else -> FileActions.open(context, file)
        }
    }

    BackHandler(enabled = utilityOverlay != null || overlay != null || currentRoute != NavRoute.Home.route) {
        when {
            utilityOverlay != null -> utilityOverlay = null
            overlay != null -> overlay = null
            else -> currentRoute = NavRoute.Home.route
        }
    }

    if (!hasPermission && !skippedPermission) {
        Box(Modifier.fillMaxSize()) {
            LiquidAmbientBackground()
            PermissionScreen(onAllow = { requestPermission() }, onSkip = { skippedPermission = true })
        }
        return
    }

    val stateHolder = rememberSaveableStateHolder()
    val backdropState = rememberLiquidBackdropState()
    val scrollController = remember { LiquidScrollController() }
    val navBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomContentInset = navBarBottomPadding + 92.dp
    val showingOverlay = overlay != null || utilityOverlay != null

    LaunchedEffect(currentRoute, showingOverlay) {
        scrollController.expand()
    }

    CompositionLocalProvider(
        LocalLiquidBackdrop provides backdropState,
        LocalLiquidScrollController provides scrollController,
        LocalLiquidBottomInset provides (if (showingOverlay) navBarBottomPadding + 24.dp else bottomContentInset)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Live backdrop source: ambient aurora canvas + full-bleed scrollable screen content
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .liquidBackdropSource(backdropState)
                    .nestedScroll(scrollController.nestedScrollConnection)
            ) {
                // Prevent any descendant (top bars, cards, overlays) from recursively sampling
                // backdropState while it is being recorded. Only sibling chrome outside this Box
                // (e.g. LiquidWaterNavBar) receives backdropState.
                CompositionLocalProvider(LocalLiquidBackdrop provides null) {
                    LiquidAmbientBackground()

                    AnimatedContent(
                    targetState = currentRoute,
                    transitionSpec = {
                        fadeIn(tween(180)) togetherWith fadeOut(tween(110))
                    },
                    label = "tabs",
                    modifier = Modifier.fillMaxSize()
                ) { route ->
                    stateHolder.SaveableStateProvider(route) {
                        when (route) {
                            NavRoute.Home.route -> HomeScreen(
                                viewModel = homeVm,
                                onNavigateCategory = { cat ->
                                    when (cat) {
                                        FileCategory.IMAGES -> openGallery(TAB_PHOTOS)
                                        FileCategory.VIDEOS -> openGallery(TAB_VIDEOS)
                                        FileCategory.CODE -> currentRoute = NavRoute.Projects.route
                                        FileCategory.APK -> openOverlay(OVERLAY_APPS)
                                        else -> openOverlay(OVERLAY_CATEGORY + cat.name)
                                    }
                                },
                                onNavigateFiles = {
                                    filesVm.loadDirectory(filesVm.quickLinks.first().second)
                                    currentRoute = NavRoute.Files.route
                                },
                                onNavigateDrives = { currentRoute = NavRoute.Drives.route },
                                onNavigateProjects = { currentRoute = NavRoute.Projects.route },
                                onNavigateDownloads = {
                                    val dl = FileActions.downloadsDir()
                                    if (dl.isDirectory) filesVm.loadDirectory(dl)
                                    currentRoute = NavRoute.Files.route
                                },
                                onOpenFile = { openPath(it) },
                                onOpenImages = { items, i -> openMedia(items, i) }
                            )

                            NavRoute.Gallery.route -> GalleryScreen(
                                viewModel = galleryVm,
                                request = galleryRequest,
                                onOpenMedia = { items, i -> openMedia(items, i) },
                                onOpenDrives = { currentRoute = NavRoute.Drives.route },
                                onSaveToDrive = { list ->
                                    val candidates = list.mapNotNull { UploadCandidate.fromStorageItem(it) }
                                    if (candidates.isNotEmpty()) uploadRequest = candidates
                                }
                            )

                            NavRoute.Files.route -> FilesScreen(
                                viewModel = filesVm,
                                onOpenFile = { openPath(it) },
                                onOpenMedia = { items, i -> openMedia(items, i) },
                                onOpenAudio = { tracks, initial -> audioRequest = AudioRequest(tracks, initial) },
                                onOpenCode = { path, name -> codeRequest = CodeRequest(path, name) },
                                onOpenApk = { path, name -> apkRequest = ApkRequest(path, name) },
                                onSaveToDrive = { list ->
                                    val candidates = list.mapNotNull { UploadCandidate.fromStorageItem(it) }
                                    if (candidates.isNotEmpty()) uploadRequest = candidates
                                },
                                onOpenTransfers = { utilityOverlay = OVERLAY_TRANSFERS },
                                onOpenTrash = { utilityOverlay = OVERLAY_TRASH }
                            )

                            NavRoute.Drives.route -> DrivesScreen(
                                viewModel = drivesVm,
                                onOpenMedia = { items, i -> openMedia(items, i) },
                                onOpenTransfers = { utilityOverlay = OVERLAY_TRANSFERS },
                                onOpenAudio = { tracks, initial -> audioRequest = AudioRequest(tracks, initial) },
                                onOpenFile = { openPath(it) },
                                onOpenApk = { path, name -> apkRequest = ApkRequest(path, name) }
                            )

                            NavRoute.Projects.route -> {
                                val projectsVm: ProjectsViewModel = viewModel()
                                ProjectsScreen(
                                    viewModel = projectsVm,
                                    onOpenProjectFolder = { folder ->
                                        filesVm.loadDirectory(folder)
                                        currentRoute = NavRoute.Files.route
                                    }
                                )
                            }

                            NavRoute.Settings.route -> {
                                val settingsVm: SettingsViewModel = viewModel()
                                SettingsScreen(
                                    viewModel = settingsVm,
                                    onOpenTransfers = { utilityOverlay = OVERLAY_TRANSFERS },
                                    onOpenTrash = { utilityOverlay = OVERLAY_TRASH }
                                )
                            }
                        }
                    }
                }

                // Category / Apps overlays glide smoothly over the aurora glass canvas
                AnimatedVisibility(
                    visible = overlay != null,
                    enter = slideInHorizontally(tween(280)) { it / 4 } + fadeIn(tween(200)),
                    exit = slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(150))
                ) {
                    val key = overlay ?: lastOverlay
                    Box(Modifier.fillMaxSize()) {
                        LiquidAmbientBackground()
                        when {
                            key == OVERLAY_APPS -> AppsScreen(
                                viewModel = appsVm,
                                onBack = { overlay = null },
                                onOpenApk = { path, name -> apkRequest = ApkRequest(path, name) }
                            )
                            key != null && key.startsWith(OVERLAY_CATEGORY) -> {
                                val cat = runCatching {
                                    FileCategory.valueOf(key.removePrefix(OVERLAY_CATEGORY))
                                }.getOrNull()
                                if (cat != null) {
                                    CategoryScreen(
                                        category = cat,
                                        viewModel = categoryVm,
                                        onBack = { overlay = null },
                                        onOpenMedia = { items, i -> openMedia(items, i) },
                                        onOpenCode = { path, name -> codeRequest = CodeRequest(path, name) },
                                        onOpenApk = { path, name -> apkRequest = ApkRequest(path, name) },
                                        onSaveToDrive = { list ->
                                            val candidates = list.mapNotNull { UploadCandidate.fromStorageItem(it) }
                                            if (candidates.isNotEmpty()) uploadRequest = candidates
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Transfer Center / Trash overlays
                AnimatedVisibility(
                    visible = utilityOverlay != null,
                    enter = slideInHorizontally(tween(280)) { it / 4 } + fadeIn(tween(200)),
                    exit = slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(150))
                ) {
                    Box(Modifier.fillMaxSize()) {
                        LiquidAmbientBackground()
                        when (utilityOverlay) {
                            OVERLAY_TRANSFERS -> TransfersScreen(
                                viewModel = transfersVm,
                                onBack = { utilityOverlay = null }
                            )
                            OVERLAY_TRASH -> TrashScreen(
                                viewModel = trashVm,
                                onBack = { utilityOverlay = null }
                            )
                        }
                    }
                }
                }
            }

            // Floating water-style Liquid Glass navigation dock hovering OVER the live backdrop layer
            AnimatedVisibility(
                visible = !showingOverlay,
                modifier = Modifier.align(Alignment.BottomCenter),
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(120))
            ) {
                LiquidWaterNavBar(
                    currentRoute = currentRoute,
                    minimized = scrollController.isMinimized,
                    onNavigate = { route ->
                        overlay = null
                        scrollController.expand()
                        currentRoute = route
                    }
                )
            }
        }
    }

    viewer?.let { request ->
        MediaViewer(
            items = request.items,
            startIndex = request.index,
            onClose = { viewer = null },
            onDeleted = { entry ->
                galleryVm.removeItems(setOf(entry.id))
                homeVm.loadData()
            },
            onSaveToDrive = { entry ->
                UploadCandidate.fromMediaEntry(context, entry)?.let { uploadRequest = listOf(it) }
            }
        )
    }

    audioRequest?.let { req ->
        AudioPlayerDialog(
            tracks = req.tracks,
            initial = req.initial,
            onDismiss = { audioRequest = null }
        )
    }

    codeRequest?.let { req ->
        CodeViewerScreen(
            pathOrUri = req.pathOrUri,
            displayName = req.name,
            onClose = { codeRequest = null },
            onSaveToDrive = {
                UploadCandidate.fromPathOrUri(context, req.pathOrUri, req.name)?.let {
                    uploadRequest = listOf(it)
                }
            }
        )
    }

    apkRequest?.let { req ->
        ApkInstallerDialog(
            pathOrUri = req.pathOrUri,
            displayName = req.name,
            onDismiss = { apkRequest = null }
        )
    }

    uploadRequest?.let { candidates ->
        SaveToDriveDialog(
            items = candidates,
            onDismiss = { uploadRequest = null },
            onConnectDrive = {
                overlay = null
                utilityOverlay = null
                currentRoute = NavRoute.Drives.route
            }
        )
    }
}

@Composable
private fun PermissionScreen(onAllow: () -> Unit, onSkip: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(32.dp),
            cornerRadius = 32.dp,
            preset = LiquidGlassPreset.Modal,
            useLiveBackdrop = false
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    Modifier
                        .size(88.dp)
                        .liquidGlassCard(shape = CircleShape, accentTinted = true),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.FolderOpen, null, tint = AccentBlue, modifier = Modifier.size(44.dp))
                }
                Spacer(Modifier.height(22.dp))
                Text(
                    "Let Cloud Drive see your files",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    "To show and manage files on this device, Cloud Drive needs storage access. Local browsing stays on your device; uploads only go to the Google Drive account you select.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(26.dp))
                LiquidGlassPillButton(
                    text = "Allow access",
                    onClick = onAllow,
                    primary = true,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 15.dp)
                )
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = onSkip) { Text("Not now", color = TextSecondary) }
            }
        }
    }
}
