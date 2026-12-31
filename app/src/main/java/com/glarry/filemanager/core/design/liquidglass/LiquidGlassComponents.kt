package com.glarry.filemanager.core.design.liquidglass

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glarry.filemanager.R
import com.glarry.filemanager.core.design.LocalGlarryPalette
import com.glarry.filemanager.core.design.bounceClick
import com.glarry.filemanager.core.navigation.BottomNavItem
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Tracks vertical scroll velocity across any tab so the floating water-style
 * Liquid Glass tab bar smoothly minimizes on scroll down and expands on scroll up
 * (mirroring iOS 26 .tabBarMinimizeBehavior(.automatic)).
 */
@Stable
class LiquidScrollController {
    var isMinimized by mutableStateOf(false)
        private set

    private var accumulated = 0f

    val nestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            val dy = available.y
            if (abs(dy) < 1f) return Offset.Zero
            // Scrolling content down (finger moves up -> negative dy) accumulates negative
            if ((dy < 0f && accumulated > 0f) || (dy > 0f && accumulated < 0f)) {
                accumulated = 0f
            }
            accumulated += dy
            if (accumulated < -56f && !isMinimized) {
                isMinimized = true
                accumulated = 0f
            } else if (accumulated > 36f && isMinimized) {
                isMinimized = false
                accumulated = 0f
            }
            return Offset.Zero
        }
    }

    fun expand() {
        isMinimized = false
        accumulated = 0f
    }
}

val LocalLiquidScrollController = compositionLocalOf<LiquidScrollController?> { null }

/**
 * Provides safe bottom padding so scrollable lists can scroll cleanly underneath
 * the floating water-style Liquid Glass navigation dock without the last item getting obscured.
 */
val LocalLiquidBottomInset = compositionLocalOf { 104.dp }

/**
 * Full-bleed atmospheric aurora canvas that gives Liquid Glass surfaces rich color
 * and luminance to blur and refract in Light, Dark, AMOLED, and Material You modes.
 */
@Composable
fun LiquidAmbientBackground(
    modifier: Modifier = Modifier,
    animateOrbs: Boolean = true
) {
    val palette = LocalGlarryPalette.current
    val isDark = palette.isDark
    val isAmoled = palette.isAmoled

    val phase by if (animateOrbs && !isAmoled) {
        val infinite = rememberInfiniteTransition(label = "aurora")
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "auroraPhase"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    Canvas(modifier = modifier.fillMaxSize().background(palette.background)) {
        val w = size.width
        val h = size.height
        val driftX = cos(phase) * w * 0.055f
        val driftY = sin(phase) * h * 0.04f

        // Base atmospheric gradient wash
        drawRect(
            brush = Brush.verticalGradient(
                0.0f to if (isAmoled) Color(0xFF01040B) else if (isDark) Color(0xFF071124) else Color(0xFFEAF3FF),
                0.48f to palette.background,
                1.0f to if (isAmoled) Color(0xFF000205) else if (isDark) Color(0xFF050D1C) else Color(0xFFE6F4F9)
            )
        )

        val orbScale = if (isAmoled) 0.35f else if (isDark) 1.0f else 0.85f

        // Orb 1: Electric Sapphire (top-left)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.orbPrimary.copy(alpha = palette.orbPrimary.alpha * orbScale),
                    Color.Transparent
                ),
                center = Offset(w * 0.14f + driftX, h * 0.12f + driftY),
                radius = w * 0.85f
            ),
            center = Offset(w * 0.14f + driftX, h * 0.12f + driftY),
            radius = w * 0.85f
        )

        // Orb 2: Glacial Arctic Cyan (top-right)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.orbSecondary.copy(alpha = palette.orbSecondary.alpha * orbScale),
                    Color.Transparent
                ),
                center = Offset(w * 0.88f - driftX * 0.8f, h * 0.22f - driftY),
                radius = w * 0.78f
            ),
            center = Offset(w * 0.88f - driftX * 0.8f, h * 0.22f - driftY),
            radius = w * 0.78f
        )

        // Orb 3: Soft Aurora Iris (mid-left)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.orbTertiary.copy(alpha = palette.orbTertiary.alpha * orbScale),
                    Color.Transparent
                ),
                center = Offset(w * 0.18f - driftY * 0.6f, h * 0.62f + driftX * 0.8f),
                radius = w * 0.72f
            ),
            center = Offset(w * 0.18f - driftY * 0.6f, h * 0.62f + driftX * 0.8f),
            radius = w * 0.72f
        )

        // Orb 4: Bioluminescent Seafoam Teal (bottom-right)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.orbAccent.copy(alpha = palette.orbAccent.alpha * orbScale),
                    Color.Transparent
                ),
                center = Offset(w * 0.82f + driftY * 0.5f, h * 0.88f - driftX * 0.6f),
                radius = w * 0.82f
            ),
            center = Offset(w * 0.82f + driftY * 0.5f, h * 0.88f - driftX * 0.6f),
            radius = w * 0.82f
        )
    }
}

/**
 * Water-style floating Liquid Glass navigation dock inspired by iOS 26 TabView + Liquid Glass.
 * Features:
 * - Suspended translucent capsule with live backdrop blur, AGSL refraction, and chromatic rim.
 * - Organic sliding water-droplet lens indicator with spring physics & squash-and-stretch.
 * - Full horizontal drag-to-scrub gesture across all tabs with haptic ticks.
 * - Smooth scroll-to-minimize behavior matching .tabBarMinimizeBehavior(.automatic).
 */
@Composable
fun LiquidWaterNavBar(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    minimized: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlarryPalette.current
    val isDark = palette.isDark
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val items = remember { BottomNavItem.values() }
    val count = items.size
    val selectedIndex = items.indexOfFirst { it.route == currentRoute }.coerceAtLeast(0)

    // Animated scroll-to-minimize morph
    val minProgress by animateFloatAsState(
        targetValue = if (minimized) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
        label = "navMinimize"
    )
    val barHeight by animateDpAsState(
        targetValue = if (minimized) 50.dp else 66.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
        label = "navHeight"
    )
    val horizontalMargin by animateDpAsState(
        targetValue = if (minimized) 28.dp else 12.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 360f),
        label = "navMargin"
    )

    // Fluid water droplet spring state (0f .. count-1)
    val dropletPos = remember { Animatable(selectedIndex.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }
    var dragLastIndex by remember { mutableIntStateOf(selectedIndex) }
    var dragVelocityBoost by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(selectedIndex, isDragging) {
        if (!isDragging) {
            dropletPos.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.66f,
                    stiffness = 340f
                )
            )
        }
    }

    val dragStretch by animateFloatAsState(
        targetValue = when {
            isDragging -> 1.18f + dragVelocityBoost.coerceIn(0f, 0.20f)
            abs(dropletPos.value - selectedIndex.toFloat()) > 0.04f -> 1.14f
            else -> 1.0f
        },
        animationSpec = spring(dampingRatio = 0.60f, stiffness = 420f),
        label = "dropletStretch"
    )
    val dragLift by animateFloatAsState(
        targetValue = if (isDragging) 1.07f else 1.0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 400f),
        label = "dropletLift"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = horizontalMargin)
            .padding(bottom = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .height(barHeight),
            shape = RoundedCornerShape(999.dp),
            cornerRadius = 999.dp,
            preset = LiquidGlassPreset.Dock,
            blurRadius = 26.dp,
            shadowElevation = if (isDark) 20.dp else 16.dp,
            useLiveBackdrop = true
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 5.dp, vertical = 4.dp)
                    .pointerInput(items) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                if (size.width <= 0) return@detectHorizontalDragGestures
                                isDragging = true
                                val tabW = size.width.toFloat() / count
                                val raw = ((offset.x - tabW * 0.5f) / tabW).coerceIn(0f, (count - 1).toFloat())
                                val idx = raw.roundToInt().coerceIn(0, count - 1)
                                dragLastIndex = idx
                                scope.launch { dropletPos.snapTo(raw) }
                            },
                            onDragEnd = {
                                val target = dropletPos.value.roundToInt().coerceIn(0, count - 1)
                                isDragging = false
                                dragVelocityBoost = 0f
                                if (target != selectedIndex) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onNavigate(items[target].route)
                                }
                                scope.launch {
                                    dropletPos.animateTo(
                                        target.toFloat(),
                                        spring(dampingRatio = 0.62f, stiffness = 360f)
                                    )
                                }
                            },
                            onDragCancel = {
                                isDragging = false
                                dragVelocityBoost = 0f
                                scope.launch {
                                    dropletPos.animateTo(
                                        selectedIndex.toFloat(),
                                        spring(dampingRatio = 0.68f, stiffness = 340f)
                                    )
                                }
                            },
                            onHorizontalDrag = { change, dragAmount ->
                                if (size.width <= 0) return@detectHorizontalDragGestures
                                change.consume()
                                val tabW = size.width.toFloat() / count
                                val next = (dropletPos.value + dragAmount / tabW)
                                    .coerceIn(0f, (count - 1).toFloat())
                                dragVelocityBoost = (abs(dragAmount) / 28f).coerceIn(0f, 0.22f)
                                val idx = next.roundToInt().coerceIn(0, count - 1)
                                if (idx != dragLastIndex) {
                                    dragLastIndex = idx
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                scope.launch { dropletPos.snapTo(next) }
                            }
                        )
                    }
            ) {
                val trackWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                val tabWidthDp = (maxWidth / count).coerceAtLeast(1.dp)
                val tabWidthPx = trackWidthPx / count
                val dropletHeight = (maxHeight - 2.dp).coerceAtLeast(1.dp)
                val isCompact = maxWidth < 330.dp

                // Sliding water-droplet glass lens indicator
                val dropletBorderBrush = remember(isDark, palette.accent, palette.accentSecondary) {
                    Brush.linearGradient(
                        colors = if (isDark) listOf(
                            Color.White.copy(alpha = 0.65f),
                            palette.accentSecondary.copy(alpha = 0.55f),
                            palette.accent.copy(alpha = 0.30f),
                            Color.White.copy(alpha = 0.28f)
                        ) else listOf(
                            Color.White.copy(alpha = 0.98f),
                            palette.accentSecondary.copy(alpha = 0.55f),
                            palette.accent.copy(alpha = 0.28f),
                            Color.White.copy(alpha = 0.85f)
                        )
                    )
                }
                val dropletFill = remember(isDark, palette.accent, palette.accentSecondary) {
                    Brush.verticalGradient(
                        colors = if (isDark) listOf(
                            palette.accent.copy(alpha = 0.36f),
                            palette.accentSecondary.copy(alpha = 0.20f)
                        ) else listOf(
                            Color.White.copy(alpha = 0.92f),
                            palette.accentSoft.copy(alpha = 0.88f)
                        )
                    )
                }

                Box(
                    modifier = Modifier
                        .offset {
                            val offsetX = dropletPos.value * tabWidthPx
                            IntOffset(
                                x = if (offsetX.isFinite()) offsetX.roundToInt() else 0,
                                y = 0
                            )
                        }
                        .width(tabWidthDp)
                        .height(dropletHeight)
                        .align(Alignment.CenterStart)
                        .graphicsLayer {
                            scaleX = dragStretch
                            scaleY = dragLift
                        }
                        .shadow(
                            elevation = if (isDragging) 12.dp else 6.dp,
                            shape = RoundedCornerShape(999.dp),
                            ambientColor = palette.accent.copy(alpha = if (isDark) 0.50f else 0.28f),
                            spotColor = palette.accentSecondary.copy(alpha = if (isDark) 0.55f else 0.32f)
                        )
                        .clip(RoundedCornerShape(999.dp))
                        .background(dropletFill)
                        .border(
                            width = if (isDragging) 1.5.dp else 1.1.dp,
                            brush = dropletBorderBrush,
                            shape = RoundedCornerShape(999.dp)
                        )
                ) {
                    // Inner water-lens specular bubble highlight near the top
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .height(dropletHeight * 0.40f)
                            .align(Alignment.TopCenter)
                            .padding(top = 3.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                Brush.verticalGradient(
                                    0f to Color.White.copy(alpha = if (isDark) 0.30f else 0.78f),
                                    1f to Color.Transparent
                                )
                            )
                    )
                }

                // Tab icons & labels sitting razor-sharp over the water droplet
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEachIndexed { index, item ->
                        val distance = abs(dropletPos.value - index.toFloat())
                        val activeFactor = (1f - distance.coerceIn(0f, 1f))
                        val isSelected = index == selectedIndex
                        val tint by animateColorAsState(
                            targetValue = if (activeFactor > 0.45f) palette.accent else palette.textSecondary,
                            animationSpec = tween(140),
                            label = "tabTint"
                        )
                        val iconScale = 1f + activeFactor * (if (isDragging) 0.14f else 0.08f)
                        val interaction = remember { MutableInteractionSource() }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null
                                ) {
                                    if (!isSelected) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onNavigate(item.route)
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.title,
                                tint = tint,
                                modifier = Modifier
                                    .size(if (isCompact) 19.dp else 21.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                            )
                            AnimatedVisibility(
                                visible = !minimized,
                                enter = fadeIn(tween(180)) + expandVertically(tween(180)),
                                exit = fadeOut(tween(120)) + shrinkVertically(tween(140))
                            ) {
                                Text(
                                    text = item.title,
                                    color = tint,
                                    fontSize = if (isCompact) 9.sp else 10.sp,
                                    lineHeight = 12.sp,
                                    letterSpacing = (-0.15).sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 2.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Water-droplet sliding Liquid Glass segmented tab control.
 * Replaces flat Material TabRow across Gallery, Projects, and Trash.
 */
@Composable
fun LiquidGlassSegmentedTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ((index: Int, selected: Boolean) -> ImageVector?)? = null
) {
    val palette = LocalGlarryPalette.current
    val isDark = palette.isDark
    val haptic = LocalHapticFeedback.current
    val count = tabs.size.coerceAtLeast(1)
    val slidePos by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 380f),
        label = "segSlide"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassCard(shape = RoundedCornerShape(999.dp), borderWidth = 1.dp)
            .padding(4.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
        ) {
            val density = LocalDensity.current
            val trackPx = with(density) { maxWidth.toPx() }
            val segW = (maxWidth / count).coerceAtLeast(1.dp)
            val segPx = trackPx / count

            // Active water pill
            Box(
                modifier = Modifier
                    .offset {
                        val x = slidePos * segPx
                        IntOffset(if (x.isFinite()) x.roundToInt() else 0, 0)
                    }
                    .width(segW)
                    .fillMaxHeight()
                    .shadow(
                        elevation = 4.dp,
                        shape = RoundedCornerShape(999.dp),
                        ambientColor = palette.accent.copy(alpha = 0.25f),
                        spotColor = palette.accentSecondary.copy(alpha = 0.28f)
                    )
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        Brush.verticalGradient(
                            if (isDark) listOf(
                                palette.accent.copy(alpha = 0.34f),
                                palette.accentSecondary.copy(alpha = 0.22f)
                            ) else listOf(
                                Color.White.copy(alpha = 0.96f),
                                palette.accentSoft.copy(alpha = 0.92f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            if (isDark) listOf(
                                Color.White.copy(alpha = 0.45f),
                                palette.accentSecondary.copy(alpha = 0.35f)
                            ) else listOf(
                                Color.White,
                                palette.accent.copy(alpha = 0.28f)
                            )
                        ),
                        shape = RoundedCornerShape(999.dp)
                    )
            )

            Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                tabs.forEachIndexed { idx, label ->
                    val selected = idx == selectedIndex
                    val fg by animateColorAsState(
                        targetValue = if (selected) palette.accent else palette.textSecondary,
                        animationSpec = tween(140),
                        label = "segFg"
                    )
                    val icon = leadingIcon?.invoke(idx, selected)
                    val interaction = remember { MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(interactionSource = interaction, indication = null) {
                                if (!selected) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(idx)
                            },
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (icon != null) {
                            Icon(icon, null, tint = fg, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = label,
                            color = fg,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Floating iOS 26-style Liquid Glass top header with circular glass icon buttons.
 */
@Composable
fun LiquidGlassTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomContent: (@Composable () -> Unit)? = null
) {
    val palette = LocalGlarryPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        LiquidGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            cornerRadius = 28.dp,
            preset = LiquidGlassPreset.Chrome,
            blurRadius = 20.dp,
            shadowElevation = if (palette.isDark) 10.dp else 6.dp,
            useLiveBackdrop = false
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onBack != null) {
                        LiquidGlassIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            onClick = onBack,
                            size = 38.dp
                        )
                        Spacer(Modifier.width(10.dp))
                    } else if (leading != null) {
                        leading()
                        Spacer(Modifier.width(10.dp))
                    } else {
                        Spacer(Modifier.width(6.dp))
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        content = actions
                    )
                }

                if (bottomContent != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                    ) {
                        bottomContent()
                    }
                }
            }
        }
    }
}

/** Circular frosted glass icon button for top toolbars & floating controls. */
@Composable
fun LiquidGlassIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    tint: Color? = null,
    accented: Boolean = false
) {
    val palette = LocalGlarryPalette.current
    val iconTint = tint ?: if (accented) Color.White else palette.textPrimary
    LiquidGlassSurface(
        modifier = modifier
            .size(size)
            .bounceClick(onClick = onClick, pressedScale = 0.91f),
        shape = CircleShape,
        cornerRadius = size / 2,
        preset = if (accented) LiquidGlassPreset.Accent else LiquidGlassPreset.Pill,
        shadowElevation = if (accented) 8.dp else 2.dp,
        useLiveBackdrop = false,
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(size * 0.52f)
            )
        }
    }
}

/** Glowing liquid-glass capsule button (primary or translucent secondary). */
@Composable
fun LiquidGlassPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = true,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
) {
    val palette = LocalGlarryPalette.current
    val layoutDirection = LocalLayoutDirection.current
    val safeStart = contentPadding.calculateStartPadding(layoutDirection).let { if (it < 12.dp) 20.dp else it }
    val safeEnd = contentPadding.calculateEndPadding(layoutDirection).let { if (it < 12.dp) 20.dp else it }
    val effectivePadding = PaddingValues(
        start = safeStart,
        end = safeEnd,
        top = contentPadding.calculateTopPadding(),
        bottom = contentPadding.calculateBottomPadding()
    )
    val fg = when {
        !enabled -> palette.textTertiary
        primary -> Color.White
        else -> palette.textPrimary
    }
    LiquidGlassSurface(
        modifier = modifier
            .graphicsLayer { alpha = if (enabled) 1f else 0.55f }
            .then(
                if (enabled) Modifier.bounceClick(onClick = onClick, pressedScale = 0.95f)
                else Modifier
            ),
        shape = RoundedCornerShape(999.dp),
        cornerRadius = 999.dp,
        preset = if (primary) LiquidGlassPreset.Accent else LiquidGlassPreset.Pill,
        shadowElevation = if (primary && enabled) 10.dp else 2.dp,
        useLiveBackdrop = false,
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.padding(effectivePadding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(icon, null, tint = fg, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                color = fg,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Frosted capsule chip for filters and quick toggles. */
@Composable
fun LiquidGlassChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null
) {
    val palette = LocalGlarryPalette.current
    val fg by animateColorAsState(
        targetValue = if (selected) palette.accent else palette.textSecondary,
        animationSpec = tween(140),
        label = "chipFg"
    )
    Row(
        modifier = modifier
            .liquidGlassCard(
                shape = RoundedCornerShape(999.dp),
                elevated = selected,
                accentTinted = selected,
                borderWidth = if (selected) 1.2.dp else 1.dp
            )
            .bounceClick(onClick = onClick, pressedScale = 0.95f)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, null, tint = fg, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = label,
            color = fg,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

/** Frosted pill search bar for Files, Apps, Category, and Drives. */
@Composable
fun LiquidGlassSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val palette = LocalGlarryPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassCard(shape = RoundedCornerShape(999.dp), elevated = true)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Rounded.Search,
            contentDescription = null,
            tint = palette.accent,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(
                    color = palette.textPrimary,
                    fontSize = 14.sp
                ),
                cursorBrush = SolidColor(palette.accent),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (query.isNotEmpty()) {
            Spacer(Modifier.width(6.dp))
            Icon(
                Icons.Rounded.Close,
                contentDescription = "Clear",
                tint = palette.textSecondary,
                modifier = Modifier
                    .size(18.dp)
                    .clickable { onQueryChange("") }
            )
        }
    }
}

/** Liquid gradient progress bar with specular top sheen. */
@Composable
fun LiquidGlassProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 10.dp,
    danger: Boolean = false
) {
    val palette = LocalGlarryPalette.current
    val clamped = progress.coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = clamped,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 240f),
        label = "liquidProg"
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (palette.isDark) Color.White.copy(alpha = 0.10f)
                else Color(0xFF0A3A7A).copy(alpha = 0.10f)
            )
            .border(
                width = 0.8.dp,
                color = if (palette.isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.72f),
                shape = RoundedCornerShape(999.dp)
            )
    ) {
        if (animated > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animated)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        if (danger) Brush.horizontalGradient(listOf(palette.danger, Color(0xFFFB7185)))
                        else Brush.horizontalGradient(listOf(palette.accent, palette.accentSecondary, Color(0xFF2DD4BF)))
                    )
            ) {
                // Top liquid specular highlight ribbon
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(height * 0.42f)
                        .background(Color.White.copy(alpha = 0.36f))
                )
            }
        }
    }
}

/** Renders the bespoke Liquid Glass Cloud + Folder app logo artwork. */
@Composable
fun LiquidGlassBrandMark(
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    cornerRadius: Dp = size * 0.28f
) {
    val palette = LocalGlarryPalette.current
    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = if (size >= 64.dp) 18.dp else 8.dp,
                shape = RoundedCornerShape(cornerRadius),
                ambientColor = palette.accent.copy(alpha = 0.45f),
                spotColor = palette.accentSecondary.copy(alpha = 0.45f)
            )
            .clip(RoundedCornerShape(cornerRadius))
            .border(
                width = if (size >= 64.dp) 1.5.dp else 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.82f),
                        palette.accentSecondary.copy(alpha = 0.55f),
                        Color.White.copy(alpha = 0.25f)
                    )
                ),
                shape = RoundedCornerShape(cornerRadius)
            )
    ) {
        Image(
            painter = painterResource(id = R.drawable.app_logo_art),
            contentDescription = "Cloud Drive logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
    }
}
