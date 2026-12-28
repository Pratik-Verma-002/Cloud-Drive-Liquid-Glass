package com.glarry.filemanager.feature.preview

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val MIN_SCALE = 1f
private const val MAX_SCALE = 6f
private const val DOUBLE_TAP_SCALE = 2.6f

/**
 * Pinch / pan / double-tap container with hard bounds.
 *
 *  - At 1x a single finger is NOT consumed, so the surrounding pager can swipe to the next item.
 *  - Scale can never drop below 1x and the offset is clamped to the zoomed size, so the picture
 *    can no longer drift around when you zoom out (the bug in the previous viewer).
 *  - When zoomed in and you reach the picture's edge, a further horizontal swipe is handed back
 *    to the pager so you can move to the next photo.
 */
@Composable
fun ZoomableBox(
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnLongPress by rememberUpdatedState(onLongPress)

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var box by remember { mutableStateOf(IntSize.Zero) }

    fun clampOffset(o: Offset, s: Float): Offset {
        val maxX = box.width * (s - 1f) / 2f
        val maxY = box.height * (s - 1f) / 2f
        return Offset(o.x.coerceIn(-maxX, maxX), o.y.coerceIn(-maxY, maxY))
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { box = it }
            .clipToBounds()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { currentOnTap() },
                    onLongPress = { currentOnLongPress() },
                    onDoubleTap = { tap ->
                        scope.launch {
                            val startScale = scale
                            val startOffset = offset
                            val target = if (startScale > 1.05f) MIN_SCALE else DOUBLE_TAP_SCALE
                            val centre = Offset(box.width / 2f, box.height / 2f)
                            val z = target / startScale
                            val endOffset = if (target == MIN_SCALE) {
                                Offset.Zero
                            } else {
                                clampOffset(startOffset * z + (tap - centre) * (1f - z), target)
                            }
                            Animatable(0f).animateTo(1f, tween(280)) {
                                scale = lerp(startScale, target, value)
                                offset = androidx.compose.ui.geometry.lerp(startOffset, endOffset, value)
                            }
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pressedCount = event.changes.count { it.pressed }
                        val alreadyConsumed = event.changes.any { it.isConsumed }

                        if (!alreadyConsumed && (pressedCount >= 2 || scale > 1.001f)) {
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            val centroid = event.calculateCentroid(useCurrent = false)

                            val newScale = (scale * zoom).coerceIn(MIN_SCALE, MAX_SCALE)
                            val effectiveZoom = if (scale > 0f) newScale / scale else 1f
                            val centreShift = if (centroid.isSpecified) {
                                centroid - Offset(box.width / 2f, box.height / 2f)
                            } else {
                                Offset.Zero
                            }
                            val raw = offset * effectiveZoom + centreShift * (1f - effectiveZoom) + pan
                            val clamped = if (newScale <= 1.001f) Offset.Zero else clampOffset(raw, newScale)

                            // One finger pushing against the picture's edge -> let the pager take over.
                            val blockedAtEdge = pressedCount == 1 &&
                                abs(pan.x) > abs(pan.y) &&
                                clamped.x == offset.x

                            scale = newScale
                            offset = clamped
                            if (!blockedAtEdge) {
                                event.changes.forEach { if (it.positionChanged()) it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })

                    if (scale < 1.03f) {
                        scale = 1f
                        offset = Offset.Zero
                    }
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                }
        ) {
            content()
        }
    }
}
