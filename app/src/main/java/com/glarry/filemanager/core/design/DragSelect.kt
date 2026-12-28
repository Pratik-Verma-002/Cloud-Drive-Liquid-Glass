package com.glarry.filemanager.core.design

import android.os.SystemClock
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Where the drag gesture should scroll while the finger sits near an edge.
 * Only the lazy layouts we use in GLARRY are supported.
 */
sealed interface DragScrollTarget {
    class Grid(val state: LazyGridState) : DragScrollTarget
    class List(val state: LazyListState) : DragScrollTarget
}

/** Mutable non-Compose box so onGloballyPositioned never causes recomposition. */
private class CoordRef(var value: LayoutCoordinates? = null)

/**
 * Shared drag-to-select controller. A long press starts the gesture, every item the
 * finger passes over is added to the selection, and the list auto-scrolls when the
 * finger gets close to the top or bottom edge.
 *
 * Also guards against the classic Compose race where lifting the finger right after a
 * long-press fires the child clickable/combinedClickable onClick and immediately
 * unselects the item the user just held.
 */
@Stable
class DragSelectState internal constructor() {

    internal var scope: CoroutineScope? = null
    internal var scrollTarget: DragScrollTarget? = null
    internal var viewport: () -> Rect? = { null }
    internal var hitTest: (Offset) -> String? = { null }
    internal var onItemHit: (String) -> Unit = {}

    private var pointer = Offset.Zero
    private var hasMoved = false
    private var autoScrollJob: Job? = null

    @Volatile
    var isDragging: Boolean = false
        private set

    private var suppressedKey: String? = null
    private var suppressedUntilMs: Long = 0L

    /**
     * Call at the top of an item's onClick handler. Returns true (and consumes the guard)
     * when the tap is actually the release of the long-press that just selected this item.
     */
    fun shouldSuppressClick(key: String): Boolean {
        if (isDragging) return true
        val now = SystemClock.uptimeMillis()
        if (suppressedKey == key && now <= suppressedUntilMs) {
            suppressedKey = null
            suppressedUntilMs = 0L
            return true
        }
        return false
    }

    internal fun start(windowPosition: Offset, fallbackKey: String) {
        if (isDragging) return
        isDragging = true
        hasMoved = false
        suppressedKey = fallbackKey
        suppressedUntilMs = SystemClock.uptimeMillis() + 900L
        pointer = windowPosition
        onItemHit(fallbackKey)
        hitTest(windowPosition)?.let { hit ->
            if (hit != fallbackKey) onItemHit(hit)
        }
        val coroutineScope = scope ?: return
        autoScrollJob?.cancel()
        autoScrollJob = coroutineScope.launch {
            while (isActive) {
                delay(16L)
                if (hasMoved) {
                    autoScroll()
                    hitTest(pointer)?.let(onItemHit)
                }
            }
        }
    }

    internal fun move(windowPosition: Offset) {
        if (!isDragging) return
        pointer = windowPosition
        hasMoved = true
        hitTest(windowPosition)?.let(onItemHit)
    }

    internal fun stop() {
        if (!isDragging) return
        isDragging = false
        // Extend click-suppression briefly after finger-up so any trailing click event is ignored.
        suppressedUntilMs = SystemClock.uptimeMillis() + 450L
        autoScrollJob?.cancel()
        autoScrollJob = null
    }

    private suspend fun autoScroll() {
        val bounds = viewport() ?: return
        val edge = 120f
        val maxStep = 24f
        when {
            pointer.y < bounds.top + edge -> {
                val t = ((bounds.top + edge - pointer.y) / edge).coerceIn(0f, 1f)
                scrollBy(-maxStep * t)
            }
            pointer.y > bounds.bottom - edge -> {
                val t = ((pointer.y - (bounds.bottom - edge)) / edge).coerceIn(0f, 1f)
                scrollBy(maxStep * t)
            }
        }
    }

    private suspend fun scrollBy(delta: Float) {
        when (val target = scrollTarget) {
            is DragScrollTarget.Grid -> if ((delta < 0f && target.state.canScrollBackward) ||
                (delta > 0f && target.state.canScrollForward)
            ) {
                target.state.scrollBy(delta)
            }
            is DragScrollTarget.List -> if ((delta < 0f && target.state.canScrollBackward) ||
                (delta > 0f && target.state.canScrollForward)
            ) {
                target.state.scrollBy(delta)
            }
            null -> Unit
        }
    }
}

/** Creates the drag-select controller for a screen. */
@Composable
fun rememberDragSelectState(
    scrollTarget: DragScrollTarget,
    viewport: () -> Rect?,
    hitTest: (Offset) -> String?,
    onItemHit: (String) -> Unit
): DragSelectState {
    val scope = rememberCoroutineScope()
    val currentViewport by rememberUpdatedState(viewport)
    val currentHitTest by rememberUpdatedState(hitTest)
    val currentOnItemHit by rememberUpdatedState(onItemHit)
    val state = remember { DragSelectState() }
    state.scope = scope
    state.scrollTarget = scrollTarget
    state.viewport = { currentViewport() }
    state.hitTest = { currentHitTest(it) }
    state.onItemHit = { currentOnItemHit(it) }
    return state
}

/**
 * Adds zero-recomposition long-press + drag selection to one item.
 * Use `onLongClick = null` on the child clickable when this modifier is attached
 * so long-press is owned by a single gesture detector.
 */
fun Modifier.dragSelectItem(
    key: String,
    state: DragSelectState,
    enabled: Boolean = true
): Modifier = composed {
    val haptic = LocalHapticFeedback.current
    val coordRef = remember(key) { CoordRef() }
    this
        .onGloballyPositioned { coordRef.value = it }
        .pointerInput(key, enabled) {
            if (!enabled) return@pointerInput
            detectDragGesturesAfterLongPress(
                onDragStart = { offset ->
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    val coords = coordRef.value
                    val window = if (coords != null && coords.isAttached) {
                        coords.localToWindow(offset)
                    } else offset
                    state.start(window, key)
                },
                onDrag = { change, _ ->
                    change.consume()
                    val coords = coordRef.value
                    val window = if (coords != null && coords.isAttached) {
                        coords.localToWindow(change.position)
                    } else change.position
                    state.move(window)
                },
                onDragEnd = { state.stop() },
                onDragCancel = { state.stop() }
            )
        }
}
