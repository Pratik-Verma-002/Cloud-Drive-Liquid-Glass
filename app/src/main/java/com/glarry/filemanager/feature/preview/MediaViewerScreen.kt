package com.glarry.filemanager.feature.preview

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.net.Uri
import android.view.ViewGroup
import android.view.WindowManager
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.glarry.filemanager.GlarryApp
import com.glarry.filemanager.core.common.FileActions
import com.glarry.filemanager.core.common.Formatters
import com.glarry.filemanager.core.common.PathFormatters
import com.glarry.filemanager.core.design.AccentBlue
import com.glarry.filemanager.core.design.DetailLine
import com.glarry.filemanager.core.design.ItemActionsSheet
import com.glarry.filemanager.core.design.SheetAction
import com.glarry.filemanager.core.design.glarryDangerButtonColors
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassIconButton
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassPillButton
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassPreset
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassSurface
import com.glarry.filemanager.data.drive.GoogleDriveProvider
import com.glarry.filemanager.domain.model.MediaEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private val SPEED_STEPS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

private enum class ResizeOption(val label: String, val mode: Int) {
    FIT("Fit", AspectRatioFrameLayout.RESIZE_MODE_FIT),
    CROP("Crop", AspectRatioFrameLayout.RESIZE_MODE_ZOOM),
    FILL("Fill", AspectRatioFrameLayout.RESIZE_MODE_FILL)
}

private fun formatDurationMs(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0L) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/**
 * Full-screen Liquid Glass viewer for photos and videos (local + Google Drive).
 * - Swipe left / right between items (images AND videos)
 * - Photos: pinch, pan and double-tap zoom
 * - Built-in Video Player: custom Liquid Glass controls, auto-hide, ±10s double-tap seek,
 *   vertical swipe brightness/volume HUD, playback speed (0.5x–2x), aspect ratio (Fit/Crop/Fill),
 *   loop, mute, touch lock, landscape rotate toggle, buffering & error recovery
 */
@OptIn(UnstableApi::class)
@Composable
fun MediaViewer(
    items: List<MediaEntry>,
    startIndex: Int,
    onClose: () -> Unit,
    onDeleted: (MediaEntry) -> Unit = {},
    onSaveToDrive: ((MediaEntry) -> Unit)? = null
) {
    if (items.isEmpty()) {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    val context = LocalContext.current
    val activity = remember(context) { context as? Activity }
    val scope = rememberCoroutineScope()
    val container = remember { (context.applicationContext as GlarryApp).container }
    val repository = container.repository

    var list by remember { mutableStateOf(items) }
    val pagerState = rememberPagerState(initialPage = startIndex.coerceIn(0, items.lastIndex)) { list.size }
    var chromeVisible by remember { mutableStateOf(true) }
    var controlsLocked by remember { mutableStateOf(false) }
    var showOptions by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showDetails by remember { mutableStateOf(false) }
    var driveToken by remember { mutableStateOf<String?>(null) }

    // Video player shared state
    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(false) }
    var playerError by remember { mutableStateOf<String?>(null) }
    var currentPositionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var bufferedMs by remember { mutableLongStateOf(0L) }
    var isScrubbing by remember { mutableStateOf(false) }
    var speedIndex by remember { mutableIntStateOf(2) } // 1.0x
    var resizeIndex by remember { mutableIntStateOf(0) } // Fit
    var loopEnabled by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }
    var isLandscape by remember { mutableStateOf(false) }
    var retryNonce by remember { mutableIntStateOf(0) }

    val current: MediaEntry? = list.getOrNull(pagerState.currentPage)
    val settled: MediaEntry? = list.getOrNull(pagerState.settledPage)
    val isCurrentVideo = current?.isVideo == true

    // Restore original orientation cleanly when viewer closes
    val originalOrientation = remember(activity) {
        activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
    DisposableEffect(activity) {
        onDispose {
            activity?.requestedOrientation = originalOrientation
        }
    }

    // Drive items need a bearer token for thumbnails, full images and video streaming.
    LaunchedEffect(current?.driveAccount) {
        val email = current?.driveAccount
        driveToken = if (email != null) repository.driveProvider.accessToken(email) else null
    }

    // One ExoPlayer for the whole viewer; follows whichever video page is active.
    val httpFactory = remember { DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true) }
    val player = remember {
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(context)
                    .setDataSourceFactory(DefaultDataSource.Factory(context, httpFactory))
            )
            .setAudioAttributes(audioAttrs, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply { repeatMode = Player.REPEAT_MODE_OFF }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY || state == Player.STATE_ENDED) {
                    durationMs = player.duration.coerceAtLeast(0L)
                }
                if (state == Player.STATE_ENDED) {
                    chromeVisible = true
                }
            }
            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playerError = error.localizedMessage ?: "Cannot play this video format"
                chromeVisible = true
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        player.pause()
    }

    LaunchedEffect(speedIndex, player) {
        player.setPlaybackSpeed(SPEED_STEPS[speedIndex])
    }
    LaunchedEffect(loopEnabled, player) {
        player.repeatMode = if (loopEnabled) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }
    LaunchedEffect(muted, player) {
        player.volume = if (muted) 0f else 1f
    }

    LaunchedEffect(settled?.id, driveToken, retryNonce) {
        val entry = settled
        playerError = null
        currentPositionMs = 0L
        durationMs = 0L
        bufferedMs = 0L
        if (entry == null || !entry.isVideo) {
            player.stop()
            player.clearMediaItems()
            controlsLocked = false
        } else {
            val uri: Uri? = when {
                entry.localUri != null -> Uri.parse(entry.localUri)
                entry.localPath != null -> Uri.fromFile(File(entry.localPath))
                entry.driveFileId != null && driveToken != null -> {
                    httpFactory.setDefaultRequestProperties(mapOf("Authorization" to "Bearer $driveToken"))
                    Uri.parse(GoogleDriveProvider.mediaUrl(entry.driveFileId))
                }
                else -> null
            }
            if (uri != null) {
                player.setMediaItem(MediaItem.fromUri(uri))
                player.prepare()
                player.playWhenReady = true
                chromeVisible = true
            }
        }
    }

    // Poll playback position smoothly while video is active
    LaunchedEffect(isCurrentVideo, isPlaying, isScrubbing) {
        while (isCurrentVideo) {
            if (!isScrubbing) {
                currentPositionMs = player.currentPosition.coerceAtLeast(0L)
                durationMs = player.duration.coerceAtLeast(0L)
                bufferedMs = player.bufferedPosition.coerceAtLeast(0L)
            }
            delay(if (isPlaying) 250L else 500L)
        }
    }

    // Auto-hide chrome cleanly after 3.5s while playing video
    LaunchedEffect(chromeVisible, isPlaying, isCurrentVideo, isScrubbing, controlsLocked, showOptions, showDetails, confirmDelete) {
        if (isCurrentVideo && chromeVisible && isPlaying && !isScrubbing && !controlsLocked &&
            !showOptions && !showDetails && !confirmDelete && playerError == null
        ) {
            delay(3500L)
            chromeVisible = false
        }
    }

    fun deleteCurrent() {
        val entry = current ?: return
        scope.launch {
            var permanentlyDeleted = false
            val ok = withContext(Dispatchers.IO) {
                if (entry.localPath != null) {
                    container.trashManager.trash(File(entry.localPath)).isSuccess
                } else if (entry.localUri != null) {
                    val uri = Uri.parse(entry.localUri)
                    if (container.trashManager.trashMediaUri(uri, name = entry.name).isSuccess) {
                        true
                    } else {
                        val deleted = container.repository.safProvider.delete(uri).getOrDefault(false)
                        if (deleted) permanentlyDeleted = true
                        deleted
                    }
                } else if (entry.driveFileId != null && entry.driveAccount != null) {
                    repository.driveProvider.trash(entry.driveAccount, entry.driveFileId).isSuccess
                } else false
            }
            if (ok) {
                onDeleted(entry)
                val remaining = list.filterNot { it.id == entry.id }
                if (remaining.isEmpty()) onClose() else list = remaining
                FileActions.toast(context, when {
                    entry.isDrive -> "Moved to Drive trash"
                    permanentlyDeleted -> "Deleted permanently"
                    else -> "Moved to Trash"
                })
            } else {
                FileActions.toast(context, "Couldn't delete. Check storage permission.")
            }
        }
    }

    fun downloadCurrent() {
        val entry = current ?: return
        val email = entry.driveAccount ?: return
        val id = entry.driveFileId ?: return
        val mime = if (entry.isVideo) "video/*" else "image/*"
        container.transferManager.enqueueDownload(email, id, entry.name, entry.size, mime)
        FileActions.toast(context, "Download queued – see Transfer Center")
    }

    fun shareCurrent() {
        val entry = current ?: return
        when {
            entry.localUri != null -> {
                val uri = Uri.parse(entry.localUri)
                FileActions.shareUris(context, listOf(uri), listOf(context.contentResolver.getType(uri) ?: "*/*"))
            }
            entry.localPath != null -> FileActions.share(context, listOf(File(entry.localPath)))
        }
    }

    fun openExternalCurrent() {
        val entry = current ?: return
        when {
            entry.localUri != null -> {
                val uri = Uri.parse(entry.localUri)
                FileActions.openUri(context, uri, context.contentResolver.getType(uri) ?: "*/*", entry.name)
            }
            entry.localPath != null -> FileActions.open(context, File(entry.localPath))
        }
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = false
        )
    ) {
        val view = LocalView.current
        SideEffect {
            val window = (view.parent as? DialogWindowProvider)?.window
            if (window != null) {
                window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                if (isCurrentVideo && isPlaying) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                WindowCompat.setDecorFitsSystemWindows(window, false)
                @Suppress("DEPRECATION")
                window.statusBarColor = AndroidColor.TRANSPARENT
                @Suppress("DEPRECATION")
                window.navigationBarColor = AndroidColor.TRANSPARENT
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }

        Box(Modifier.fillMaxSize().background(Color.Black)) {
            AnimatedVisibility(
                visibleState = remember { MutableTransitionState(false).apply { targetState = true } },
                enter = fadeIn(tween(220)) + scaleIn(tween(280), initialScale = 0.92f)
            ) {
                Box(Modifier.fillMaxSize()) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        userScrollEnabled = !controlsLocked,
                        beyondViewportPageCount = 1,
                        pageSpacing = 16.dp,
                        key = { index -> list.getOrNull(index)?.id ?: index }
                    ) { page ->
                        val entry = list.getOrNull(page)
                        if (entry != null) {
                            if (entry.isVideo) {
                                VideoPage(
                                    entry = entry,
                                    active = pagerState.settledPage == page,
                                    player = player,
                                    driveToken = driveToken,
                                    resizeMode = ResizeOption.values()[resizeIndex].mode,
                                    controlsLocked = controlsLocked,
                                    isPlaying = isPlaying,
                                    isBuffering = isBuffering,
                                    playerError = playerError,
                                    controlsVisible = chromeVisible,
                                    onToggleControls = { chromeVisible = !chromeVisible },
                                    onTogglePlay = {
                                        if (player.playbackState == Player.STATE_ENDED) {
                                            player.seekTo(0)
                                        }
                                        if (player.isPlaying) player.pause() else player.play()
                                        chromeVisible = true
                                    },
                                    onSeekBy = { deltaMs ->
                                        val next = (player.currentPosition + deltaMs).coerceIn(0L, player.duration.coerceAtLeast(0L))
                                        player.seekTo(next)
                                        currentPositionMs = next
                                    },
                                    onRetry = { retryNonce++ },
                                    onOpenExternal = { openExternalCurrent() },
                                    onUnlock = { controlsLocked = false; chromeVisible = true }
                                )
                            } else {
                                ImagePage(
                                    entry = entry,
                                    driveToken = driveToken,
                                    onTap = { chromeVisible = !chromeVisible },
                                    onLongPress = { showOptions = true }
                                )
                            }
                        }
                    }

                    // Top bar (hides automatically during video playback or when locked)
                    AnimatedVisibility(
                        visible = chromeVisible && !controlsLocked,
                        modifier = Modifier.align(Alignment.TopCenter),
                        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { -it / 2 },
                        exit = fadeOut(tween(150)) + slideOutVertically(tween(180)) { -it / 2 }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.78f), Color.Transparent)))
                                .statusBarsPadding()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            LiquidGlassIconButton(
                                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White,
                                size = 38.dp,
                                onClick = onClose
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    current?.name ?: "",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    buildString {
                                        append("${pagerState.currentPage + 1} of ${list.size}")
                                        if (isCurrentVideo) {
                                            append(" • Video")
                                            if (current?.size ?: 0L > 0L) append(" • ${Formatters.formatFileSize(current?.size ?: 0L)}")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                            }
                            if (isCurrentVideo) {
                                LiquidGlassIconButton(
                                    icon = Icons.Rounded.ScreenRotation,
                                    contentDescription = "Rotate screen",
                                    tint = Color.White,
                                    size = 38.dp,
                                    onClick = {
                                        isLandscape = !isLandscape
                                        activity?.requestedOrientation = if (isLandscape) {
                                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                        } else {
                                            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                        }
                                    }
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            LiquidGlassIconButton(
                                icon = Icons.Rounded.MoreVert,
                                contentDescription = "Options",
                                tint = Color.White,
                                size = 38.dp,
                                onClick = { showOptions = true }
                            )
                        }
                    }

                    // Bottom bar: Liquid Glass Video Controls for video, action bar for photos
                    AnimatedVisibility(
                        visible = chromeVisible && !controlsLocked,
                        modifier = Modifier.align(Alignment.BottomCenter),
                        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 2 },
                        exit = fadeOut(tween(150)) + slideOutVertically(tween(180)) { it / 2 }
                    ) {
                        if (isCurrentVideo) {
                            LiquidGlassSurface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                shape = RoundedCornerShape(26.dp),
                                cornerRadius = 26.dp,
                                preset = LiquidGlassPreset.Modal,
                                tintOverride = Color(0xFF0A1426).copy(alpha = 0.76f),
                                useLiveBackdrop = false
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp)
                                ) {
                                    // Position, seek bar, duration
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            formatDurationMs(currentPositionMs),
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(horizontal = 8.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            val maxDur = durationMs.coerceAtLeast(1L).toFloat()
                                            val bufferedFraction = (bufferedMs.toFloat() / maxDur).coerceIn(0f, 1f)
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(4.dp)
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(Color.White.copy(alpha = 0.22f))
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(bufferedFraction)
                                                        .fillMaxHeight()
                                                        .background(Color(0xFF67E8F9).copy(alpha = 0.45f))
                                                )
                                            }
                                            Slider(
                                                value = currentPositionMs.toFloat().coerceIn(0f, maxDur),
                                                onValueChange = {
                                                    isScrubbing = true
                                                    currentPositionMs = it.toLong()
                                                },
                                                onValueChangeFinished = {
                                                    player.seekTo(currentPositionMs)
                                                    isScrubbing = false
                                                },
                                                valueRange = 0f..maxDur,
                                                colors = SliderDefaults.colors(
                                                    thumbColor = Color.White,
                                                    activeTrackColor = Color(0xFF38BDF8),
                                                    inactiveTrackColor = Color.Transparent
                                                ),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                        Text(
                                            formatDurationMs(durationMs),
                                            color = Color.White.copy(alpha = 0.78f),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }

                                    Spacer(Modifier.height(6.dp))

                                    // Compact Liquid Glass player controls row
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        contentPadding = PaddingValues(horizontal = 2.dp)
                                    ) {
                                        item {
                                            PlayerControlPill(
                                                icon = Icons.Rounded.Speed,
                                                label = "${SPEED_STEPS[speedIndex]}x",
                                                active = speedIndex != 2,
                                                onClick = { speedIndex = (speedIndex + 1) % SPEED_STEPS.size }
                                            )
                                        }
                                        item {
                                            PlayerControlPill(
                                                icon = Icons.Rounded.AspectRatio,
                                                label = ResizeOption.values()[resizeIndex].label,
                                                active = resizeIndex != 0,
                                                onClick = { resizeIndex = (resizeIndex + 1) % ResizeOption.values().size }
                                            )
                                        }
                                        item {
                                            PlayerControlPill(
                                                icon = if (loopEnabled) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                                label = "Loop",
                                                active = loopEnabled,
                                                onClick = { loopEnabled = !loopEnabled }
                                            )
                                        }
                                        item {
                                            PlayerControlPill(
                                                icon = if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                                label = if (muted) "Muted" else "Sound",
                                                active = muted,
                                                onClick = { muted = !muted }
                                            )
                                        }
                                        item {
                                            PlayerControlPill(
                                                icon = Icons.Rounded.Lock,
                                                label = "Lock",
                                                active = false,
                                                onClick = { controlsLocked = true; chromeVisible = false }
                                            )
                                        }
                                        if (current?.isDrive == true) {
                                            item {
                                                PlayerControlPill(
                                                    icon = Icons.Rounded.Download,
                                                    label = "Save",
                                                    active = false,
                                                    onClick = { downloadCurrent() }
                                                )
                                            }
                                        } else {
                                            if (onSaveToDrive != null && current != null) {
                                                item {
                                                    PlayerControlPill(
                                                        icon = Icons.Rounded.CloudUpload,
                                                        label = "Drive",
                                                        active = false,
                                                        onClick = { onSaveToDrive(current) }
                                                    )
                                                }
                                            }
                                            item {
                                                PlayerControlPill(
                                                    icon = Icons.Rounded.Share,
                                                    label = "Share",
                                                    active = false,
                                                    onClick = { shareCurrent() }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            val isDrive = current?.isDrive == true
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))))
                                    .navigationBarsPadding()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                if (isDrive) {
                                    ViewerAction(Icons.Rounded.Download, "Download") { downloadCurrent() }
                                } else {
                                    if (onSaveToDrive != null && current != null) {
                                        ViewerAction(Icons.Rounded.CloudUpload, "Drive") { onSaveToDrive(current) }
                                    }
                                    ViewerAction(Icons.Rounded.Share, "Share") { shareCurrent() }
                                }
                                ViewerAction(Icons.Rounded.Info, "Details") { showDetails = true }
                                ViewerAction(Icons.Rounded.Delete, if (isDrive) "Trash" else "Delete", tint = Color(0xFFFF8A80)) {
                                    confirmDelete = true
                                }
                            }
                        }
                    }
                }
            }
        }

        if (showOptions && current != null) {
            val entry = current
            val actions = buildList {
                if (entry.isDrive) {
                    add(SheetAction("Download to phone", Icons.Rounded.Download) { downloadCurrent() })
                } else {
                    if (onSaveToDrive != null) {
                        add(SheetAction("Save to Google Drive", Icons.Rounded.CloudUpload) { onSaveToDrive(entry) })
                    }
                    add(SheetAction("Share", Icons.Rounded.Share) { shareCurrent() })
                    add(SheetAction("Open with…", Icons.AutoMirrored.Rounded.OpenInNew) { openExternalCurrent() })
                }
                add(SheetAction("Details", Icons.Rounded.Info) { showDetails = true })
                add(SheetAction(if (entry.isDrive) "Move to Drive trash" else "Delete", Icons.Rounded.Delete, destructive = true) {
                    confirmDelete = true
                })
            }
            ItemActionsSheet(
                title = entry.name,
                subtitle = Formatters.formatFileSize(entry.size),
                actions = actions,
                onDismiss = { showOptions = false }
            )
        }

        if (confirmDelete && current != null) {
            val isDrive = current.isDrive
            AlertDialog(
                onDismissRequest = { confirmDelete = false },
                containerColor = Color(0xFF0C1628).copy(alpha = 0.94f),
                titleContentColor = Color.White,
                textContentColor = Color(0xFFCBD5E1),
                shape = RoundedCornerShape(28.dp),
                title = { Text(if (isDrive) "Move to Drive trash?" else "Move to Trash?") },
                text = {
                    Text(
                        if (isDrive) "\"${current.name}\" will be moved to your Google Drive trash."
                        else "\"${current.name}\" will be moved to Trash so you can restore it within 30 days."
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { confirmDelete = false; deleteCurrent() },
                        shape = RoundedCornerShape(999.dp),
                        colors = glarryDangerButtonColors()
                    ) { Text("Move to trash") }
                },
                dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = Color(0xFF94A3B8)) } }
            )
        }

        if (showDetails && current != null) {
            AlertDialog(
                onDismissRequest = { showDetails = false },
                containerColor = Color(0xFF0C1628).copy(alpha = 0.94f),
                titleContentColor = Color.White,
                textContentColor = Color(0xFFCBD5E1),
                shape = RoundedCornerShape(28.dp),
                title = { Text("Details") },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DetailLine("Name", current.name)
                        DetailLine(
                            "Location",
                            PathFormatters.compactPath(
                                current.localPath ?: "Google Drive (${current.driveAccount})",
                                maxSegments = 4
                            )
                        )
                        if (current.size > 0) DetailLine("Size", Formatters.formatFileSize(current.size))
                        if (current.modifiedAt > 0) DetailLine("Modified", Formatters.formatDate(current.modifiedAt))
                        if (current.isVideo && durationMs > 0) DetailLine("Duration", formatDurationMs(durationMs))
                        DetailLine("Type", if (current.isVideo) "Video" else "Photo")
                    }
                },
                confirmButton = { TextButton(onClick = { showDetails = false }) { Text("Close", color = AccentBlue) } }
            )
        }
    }
}

@Composable
private fun PlayerControlPill(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (active) Color(0xFF38BDF8).copy(alpha = 0.34f)
                else Color.White.copy(alpha = 0.14f)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(icon, null, tint = if (active) Color(0xFF7DD3FC) else Color.White, modifier = Modifier.size(16.dp))
        Text(
            label,
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun ViewerAction(
    icon: ImageVector,
    label: String,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ImagePage(
    entry: MediaEntry,
    driveToken: String?,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val context = LocalContext.current

    ZoomableBox(onTap = onTap, onLongPress = onLongPress) {
        if (entry.isDrive && entry.thumbnailUrl != null && driveToken != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(entry.thumbnailUrl)
                    .addHeader("Authorization", "Bearer $driveToken")
                    .diskCachePolicy(CachePolicy.DISABLED)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }

        val request = remember(entry.id, driveToken) {
            when {
                entry.localPath != null -> ImageRequest.Builder(context)
                    .data(File(entry.localPath))
                    .size(3072)
                    .crossfade(true)
                    .build()
                entry.localUri != null -> ImageRequest.Builder(context)
                    .data(Uri.parse(entry.localUri))
                    .size(3072)
                    .crossfade(true)
                    .build()
                entry.driveFileId != null && driveToken != null -> ImageRequest.Builder(context)
                    .data(GoogleDriveProvider.mediaUrl(entry.driveFileId))
                    .addHeader("Authorization", "Bearer $driveToken")
                    .memoryCacheKey("drive_full_${entry.driveFileId}")
                    .diskCachePolicy(CachePolicy.DISABLED)
                    .size(3072)
                    .crossfade(true)
                    .build()
                else -> null
            }
        }
        if (request != null) {
            AsyncImage(
                model = request,
                contentDescription = entry.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoPage(
    entry: MediaEntry,
    active: Boolean,
    player: ExoPlayer,
    driveToken: String?,
    resizeMode: Int,
    controlsLocked: Boolean,
    isPlaying: Boolean,
    isBuffering: Boolean,
    playerError: String?,
    controlsVisible: Boolean,
    onToggleControls: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onRetry: () -> Unit,
    onOpenExternal: () -> Unit,
    onUnlock: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val maxVolume = remember(audioManager) { audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15 }

    var seekIndicator by remember { mutableStateOf<String?>(null) }
    var hudLabel by remember { mutableStateOf<String?>(null) }
    var hudIcon by remember { mutableStateOf<ImageVector>(Icons.AutoMirrored.Rounded.VolumeUp) }
    var hudFraction by remember { mutableFloatStateOf(0f) }
    var brightnessLevel by remember { mutableFloatStateOf(-1f) }
    var volumeLevel by remember { mutableFloatStateOf(-1f) }
    var unlockButtonVisible by remember { mutableStateOf(false) }

    LaunchedEffect(seekIndicator) {
        if (seekIndicator != null) {
            delay(750L)
            seekIndicator = null
        }
    }
    LaunchedEffect(unlockButtonVisible, controlsLocked) {
        if (controlsLocked && unlockButtonVisible) {
            delay(3000L)
            unlockButtonVisible = false
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        val poster = remember(entry.id, driveToken) {
            when {
                entry.localPath != null -> ImageRequest.Builder(context).data(File(entry.localPath)).build()
                entry.localUri != null -> ImageRequest.Builder(context).data(Uri.parse(entry.localUri)).build()
                entry.thumbnailUrl != null && driveToken != null -> ImageRequest.Builder(context)
                    .data(entry.thumbnailUrl)
                    .addHeader("Authorization", "Bearer $driveToken")
                    .diskCachePolicy(CachePolicy.DISABLED)
                    .build()
                else -> null
            }
        }
        if (poster != null && (!active || !isPlaying)) {
            AsyncImage(
                model = poster,
                contentDescription = entry.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (active) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        this.player = player
                        useController = false
                        this.resizeMode = resizeMode
                        setBackgroundColor(AndroidColor.TRANSPARENT)
                    }
                },
                update = { pv ->
                    pv.player = player
                    pv.resizeMode = resizeMode
                },
                onRelease = { it.player = null },
                modifier = Modifier.fillMaxSize()
            )

            // Gesture overlay: tap toggles controls, double-tap left/right seeks ±10s,
            // vertical drag on left/right adjusts brightness/volume smoothly.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(controlsLocked) {
                        detectTapGestures(
                            onTap = {
                                if (controlsLocked) unlockButtonVisible = !unlockButtonVisible
                                else onToggleControls()
                            },
                            onDoubleTap = { offset ->
                                if (controlsLocked) return@detectTapGestures
                                if (offset.x < size.width * 0.5f) {
                                    onSeekBy(-10_000L)
                                    seekIndicator = "-10s"
                                } else {
                                    onSeekBy(10_000L)
                                    seekIndicator = "+10s"
                                }
                            }
                        )
                    }
                    .pointerInput(controlsLocked, view) {
                        if (controlsLocked) return@pointerInput
                        detectVerticalDragGestures(
                            onDragStart = { startOffset ->
                                val isLeft = startOffset.x < size.width * 0.5f
                                if (isLeft) {
                                    val w = (view.parent as? DialogWindowProvider)?.window
                                    val current = w?.attributes?.screenBrightness ?: -1f
                                    brightnessLevel = if (current in 0f..1f) current else 0.5f
                                } else {
                                    val curVol = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
                                    volumeLevel = curVol.toFloat() / maxVolume.coerceAtLeast(1)
                                }
                            },
                            onDragEnd = { hudLabel = null },
                            onDragCancel = { hudLabel = null },
                            onVerticalDrag = { change, dragAmount ->
                                val h = size.height.coerceAtLeast(1).toFloat()
                                val delta = -dragAmount / (h * 0.7f)
                                val isLeft = change.position.x < size.width * 0.5f
                                if (isLeft) {
                                    val w = (view.parent as? DialogWindowProvider)?.window
                                    val next = (brightnessLevel + delta).coerceIn(0.05f, 1.0f)
                                    brightnessLevel = next
                                    if (w != null) {
                                        val lp = w.attributes
                                        lp.screenBrightness = next
                                        w.attributes = lp
                                    }
                                    hudIcon = Icons.Rounded.BrightnessMedium
                                    hudFraction = next
                                    hudLabel = "${(next * 100).roundToInt()}%"
                                } else {
                                    val next = (volumeLevel + delta).coerceIn(0f, 1f)
                                    volumeLevel = next
                                    val step = (next * maxVolume).roundToInt().coerceIn(0, maxVolume)
                                    audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, step, 0)
                                    hudIcon = if (step == 0) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp
                                    hudFraction = next
                                    hudLabel = "${(next * 100).roundToInt()}%"
                                }
                            }
                        )
                    }
            )

            // Center Play/Pause + ±10s glass controls
            AnimatedVisibility(
                visible = controlsVisible && !controlsLocked && playerError == null,
                enter = fadeIn(tween(160)),
                exit = fadeOut(tween(160))
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(26.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.Replay10,
                        contentDescription = "Back 10 seconds",
                        tint = Color.White,
                        size = 52.dp,
                        onClick = { onSeekBy(-10_000L) }
                    )
                    LiquidGlassIconButton(
                        icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPlaying) "Pause" else "Play",
                        accented = true,
                        size = 68.dp,
                        onClick = onTogglePlay
                    )
                    LiquidGlassIconButton(
                        icon = Icons.Rounded.Forward10,
                        contentDescription = "Forward 10 seconds",
                        tint = Color.White,
                        size = 52.dp,
                        onClick = { onSeekBy(10_000L) }
                    )
                }
            }

            // Buffering indicator
            if (isBuffering && playerError == null) {
                CircularProgressIndicator(
                    color = Color(0xFF38BDF8),
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(44.dp)
                )
            }

            // Seek double-tap feedback pill
            seekIndicator?.let { label ->
                LiquidGlassSurface(
                    shape = RoundedCornerShape(999.dp),
                    cornerRadius = 999.dp,
                    preset = LiquidGlassPreset.Modal,
                    tintOverride = Color.Black.copy(alpha = 0.65f),
                    useLiveBackdrop = false,
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(if (label.startsWith("-")) Alignment.CenterStart else Alignment.CenterEnd)
                        .padding(horizontal = 42.dp)
                ) {
                    Text(
                        label,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                    )
                }
            }

            // Brightness / Volume vertical drag HUD
            hudLabel?.let { pct ->
                LiquidGlassSurface(
                    shape = RoundedCornerShape(22.dp),
                    cornerRadius = 22.dp,
                    preset = LiquidGlassPreset.Modal,
                    tintOverride = Color(0xFF0A1426).copy(alpha = 0.78f),
                    useLiveBackdrop = false,
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 68.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(hudIcon, null, tint = Color(0xFF38BDF8), modifier = Modifier.size(20.dp))
                        Box(
                            modifier = Modifier
                                .width(100.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.White.copy(alpha = 0.22f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(hudFraction.coerceIn(0f, 1f))
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color(0xFF38BDF8))
                            )
                        }
                        Text(pct, color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Unlock button when screen is locked
            if (controlsLocked && unlockButtonVisible) {
                LiquidGlassPillButton(
                    text = "Unlock controls",
                    icon = Icons.Rounded.LockOpen,
                    primary = false,
                    onClick = onUnlock,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 24.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)
                )
            }

            // Playback error recovery card
            if (playerError != null) {
                LiquidGlassSurface(
                    shape = RoundedCornerShape(26.dp),
                    cornerRadius = 26.dp,
                    preset = LiquidGlassPreset.Modal,
                    tintOverride = Color(0xFF0E1A30).copy(alpha = 0.90f),
                    useLiveBackdrop = false,
                    modifier = Modifier.padding(horizontal = 28.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, null, tint = Color(0xFFFF8A80), modifier = Modifier.size(40.dp))
                        Spacer(Modifier.height(10.dp))
                        Text("Couldn't play video", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            playerError,
                            color = Color(0xFFCBD5E1),
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            LiquidGlassPillButton(
                                text = "Retry",
                                primary = true,
                                onClick = onRetry,
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
                            )
                            LiquidGlassPillButton(
                                text = "External",
                                primary = false,
                                onClick = onOpenExternal,
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        } else {
            Box(
                Modifier
                    .size(68.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Video", tint = Color.White, modifier = Modifier.size(40.dp))
            }
        }
    }
}
