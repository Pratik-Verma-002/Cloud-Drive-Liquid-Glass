package com.glarry.filemanager.core.design.liquidglass

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.glarry.filemanager.core.design.LocalGlarryPalette
import kotlin.math.roundToInt

/**
 * Holds a live GPU-recorded backdrop layer so floating Liquid Glass chrome
 * outside [liquidBackdropSource] (such as the water-style navigation dock)
 * can sample, blur, and refract the real scrolling content behind it.
 *
 * Uses plain (non-snapshot) fields so recording inside drawWithContent never
 * triggers snapshot mutations or recomposition loops during the draw phase.
 */
@Stable
class LiquidBackdropState internal constructor(
    val graphicsLayer: GraphicsLayer
) {
    var rootOffset: Offset = Offset.Zero
        internal set
    var isRecorded: Boolean = false
        internal set
    var isRecording: Boolean = false
        internal set
    var recordedWidth: Int = 0
        internal set
    var recordedHeight: Int = 0
        internal set
    var disabled: Boolean = false
        internal set
}

private class OffsetHolder(var value: Offset = Offset.Zero)

@Composable
fun rememberLiquidBackdropState(): LiquidBackdropState {
    val layer = rememberGraphicsLayer()
    return remember(layer) { LiquidBackdropState(layer) }
}

/** Provides the active scrolling-content backdrop to floating glass chrome. */
val LocalLiquidBackdrop = compositionLocalOf<LiquidBackdropState?> { null }

/**
 * Marks a container as the live sampling source for floating Liquid Glass elements.
 * Never place a glass element that samples [state] as a descendant of this modifier;
 * callers should also provide `LocalLiquidBackdrop provides null` for descendants.
 */
fun Modifier.liquidBackdropSource(state: LiquidBackdropState): Modifier = this
    .onGloballyPositioned { coords ->
        if (coords.isAttached) {
            state.rootOffset = coords.positionInRoot()
        }
    }
    .drawWithContent {
        val hwAccel = runCatching { drawContext.canvas.nativeCanvas.isHardwareAccelerated }.getOrDefault(false)
        if (!hwAccel || state.disabled || state.isRecording || size.width < 2f || size.height < 2f) {
            drawContent()
            return@drawWithContent
        }

        state.isRecording = true
        val recordedOk = try {
            state.graphicsLayer.record {
                this@drawWithContent.drawContent()
            }
            state.recordedWidth = size.width.toInt()
            state.recordedHeight = size.height.toInt()
            state.isRecorded = true
            true
        } catch (_: Throwable) {
            state.disabled = true
            state.isRecorded = false
            false
        } finally {
            state.isRecording = false
        }

        if (!recordedOk) {
            drawContent()
            return@drawWithContent
        }

        try {
            drawLayer(state.graphicsLayer)
        } catch (_: Throwable) {
            state.disabled = true
            state.isRecorded = false
            drawContent()
        }
    }

/**
 * AGSL spherical-refraction + subtle chromatic-dispersion + Fresnel rim shader (API 33+).
 * Runs directly on the blurred backdrop patch inside each floating glass lens.
 */
private const val LIQUID_LENS_AGSL = """
uniform shader content;
uniform float2 resolution;
uniform float cornerRadius;
uniform float refractionStrength;
uniform float chromaticAmount;
uniform float rimHighlight;

float sdRoundedBox(float2 p, float2 b, float r) {
    float2 q = abs(p) - b + float2(r);
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

half4 main(float2 fragCoord) {
    float2 safeRes = max(resolution, float2(4.0));
    float2 maxUv = max(safeRes - float2(1.0), float2(1.0));
    float2 halfSize = safeRes * 0.5;
    float safeR = min(cornerRadius, min(halfSize.x, halfSize.y));
    float2 p = fragCoord - halfSize;

    float d = sdRoundedBox(p, halfSize, safeR);
    // Normalized depth inside the glass edge (0 at boundary, 1 deep inside)
    float edgeBand = clamp(max(min(halfSize.x, halfSize.y) * 0.55, 18.0), 18.0, 56.0);
    float inner = clamp(-d / edgeBand, 0.0, 1.0);
    float bezel = pow(max(1.0 - inner, 0.0001), 2.4);

    // Analytic outward normal direction for curved glass lens distortion
    float2 eps = float2(1.5, 0.0);
    float nx = sdRoundedBox(p + eps.xy, halfSize, safeR) - sdRoundedBox(p - eps.xy, halfSize, safeR);
    float ny = sdRoundedBox(p + eps.yx, halfSize, safeR) - sdRoundedBox(p - eps.yx, halfSize, safeR);
    float2 normal = normalize(float2(nx, ny) + float2(0.0001));

    // Bend sampled UV gently along the curved bezel (Snell-inspired liquid magnification)
    float2 refractOffset = -normal * (bezel * refractionStrength);
    float2 baseUv = clamp(fragCoord + refractOffset, float2(1.0), maxUv);

    // Subtle prism chromatic dispersion right on the curved edge
    float2 disp = normal * (bezel * chromaticAmount);
    half4 cR = content.eval(clamp(baseUv + disp, float2(1.0), maxUv));
    half4 cG = content.eval(baseUv);
    half4 cB = content.eval(clamp(baseUv - disp, float2(1.0), maxUv));
    half4 color = half4(cR.r, cG.g, cB.b, cG.a);

    // Diagonal directional specular glint along upper-left & subtle lower-right catchlight
    float2 lightDir = normalize(float2(-0.68, -0.73));
    float specTop = pow(max(clamp(dot(normal, lightDir), 0.0, 1.0), 0.0001), 2.5);
    float specBottom = pow(max(clamp(dot(normal, -lightDir), 0.0, 1.0), 0.0001), 3.0) * 0.55;
    float edgeMask = smoothstep(2.0, -3.5, d) * smoothstep(-10.0, -1.0, d);
    float fresnel = (specTop + specBottom) * bezel * rimHighlight + edgeMask * 0.22 * rimHighlight;

    // Slight cool liquid aqua glint on bottom catchlight
    half3 specularTint = mix(half3(1.0, 1.0, 1.0), half3(0.55, 0.90, 1.0), specBottom);
    color.rgb = clamp(color.rgb + specularTint * fresnel * 0.35, half3(0.0), half3(1.0));
    return color;
}
"""

enum class LiquidGlassPreset {
    /** Dense frosted card/panel used inside scrollable content. */
    Card,
    /** Translucent pill/chip/button with crisp rim catchlight. */
    Pill,
    /** Floating live-sampling navigation dock / water-style tab bar. */
    Dock,
    /** Subtle top navigation bar capsule / circular action buttons. */
    Chrome,
    /** Translucent modal / bottom sheet / dialog container. */
    Modal,
    /** Luminous tinted accent glass (primary CTAs, selected droplet indicator). */
    Accent
}

/**
 * Draws an authentic Liquid Glass surface:
 * - On API 33+: live backdrop sampling (when provided) blurred & refracted via AGSL RuntimeShader
 *   with Snell bevel distortion, chromatic prism fringe, and Fresnel rim lighting.
 * - On API 31-32: live RenderEffect Gaussian blur + multi-stop specular border & sheen.
 * - On API 26-30: layered crystal translucency + specular highlights + ambient colored shadow.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    cornerRadius: Dp = 24.dp,
    preset: LiquidGlassPreset = LiquidGlassPreset.Card,
    blurRadius: Dp = when (preset) {
        LiquidGlassPreset.Dock -> 26.dp
        LiquidGlassPreset.Modal -> 28.dp
        LiquidGlassPreset.Chrome -> 20.dp
        LiquidGlassPreset.Card -> 16.dp
        LiquidGlassPreset.Pill -> 14.dp
        LiquidGlassPreset.Accent -> 14.dp
    },
    tintOverride: Color? = null,
    borderWidth: Dp = when (preset) {
        LiquidGlassPreset.Dock -> 1.25.dp
        LiquidGlassPreset.Modal -> 1.2.dp
        LiquidGlassPreset.Chrome -> 1.dp
        LiquidGlassPreset.Accent -> 1.15.dp
        else -> 1.dp
    },
    shadowElevation: Dp = when (preset) {
        LiquidGlassPreset.Dock -> 16.dp
        LiquidGlassPreset.Modal -> 22.dp
        LiquidGlassPreset.Chrome -> 8.dp
        LiquidGlassPreset.Card -> 4.dp
        LiquidGlassPreset.Pill -> 2.dp
        LiquidGlassPreset.Accent -> 10.dp
    },
    useLiveBackdrop: Boolean = preset == LiquidGlassPreset.Dock,
    contentAlignment: Alignment = Alignment.TopStart,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalGlarryPalette.current
    val isDark = palette.isDark
    val density = LocalDensity.current
    val backdrop = if (useLiveBackdrop) LocalLiquidBackdrop.current else null

    val glassRootOffset = remember { OffsetHolder() }
    var glassSize by remember { mutableStateOf(Size.Zero) }

    val baseTint = tintOverride ?: when (preset) {
        LiquidGlassPreset.Dock -> if (isDark) Color(0xFF0E1A30).copy(alpha = 0.62f) else Color(0xFFFFFFFF).copy(alpha = 0.66f)
        LiquidGlassPreset.Chrome -> if (isDark) Color(0xFF101D34).copy(alpha = 0.72f) else Color(0xFFFFFFFF).copy(alpha = 0.78f)
        LiquidGlassPreset.Modal -> if (isDark) Color(0xFF0C1628).copy(alpha = 0.88f) else Color(0xFFF6FAFF).copy(alpha = 0.90f)
        LiquidGlassPreset.Card -> palette.glassSurface
        LiquidGlassPreset.Pill -> palette.glassSurfaceElevated
        LiquidGlassPreset.Accent -> palette.accent.copy(alpha = if (isDark) 0.85f else 0.90f)
    }

    val topGloss = when (preset) {
        LiquidGlassPreset.Accent -> Color.White.copy(alpha = 0.34f)
        LiquidGlassPreset.Dock -> if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.68f)
        LiquidGlassPreset.Chrome -> if (isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.62f)
        else -> if (isDark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.55f)
    }
    val bottomTint = when (preset) {
        LiquidGlassPreset.Accent -> palette.accentSecondary.copy(alpha = if (isDark) 0.72f else 0.82f)
        LiquidGlassPreset.Dock -> if (isDark) palette.accentSecondary.copy(alpha = 0.10f) else Color(0xFFD9EEFF).copy(alpha = 0.40f)
        else -> if (isDark) Color(0xFF071020).copy(alpha = 0.24f) else Color(0xFFDDEEFF).copy(alpha = 0.22f)
    }

    // Diagonal multi-stop specular rim (evokes our liquid crystal prism app logo)
    val rimBrush = remember(isDark, preset, palette.accent, palette.accentSecondary) {
        when (preset) {
            LiquidGlassPreset.Accent -> Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.72f),
                    Color(0xFF99F6FF).copy(alpha = 0.42f),
                    Color.White.copy(alpha = 0.22f),
                    palette.accentSecondary.copy(alpha = 0.65f)
                )
            )
            LiquidGlassPreset.Dock -> Brush.linearGradient(
                colors = if (isDark) listOf(
                    Color.White.copy(alpha = 0.44f),
                    palette.accentSecondary.copy(alpha = 0.28f),
                    Color.White.copy(alpha = 0.08f),
                    palette.accent.copy(alpha = 0.30f)
                ) else listOf(
                    Color.White.copy(alpha = 0.96f),
                    Color(0xFFA5F3FC).copy(alpha = 0.56f),
                    Color.White.copy(alpha = 0.42f),
                    Color(0xFF93C5FD).copy(alpha = 0.62f)
                )
            )
            else -> Brush.linearGradient(
                colors = if (isDark) listOf(
                    Color.White.copy(alpha = 0.28f),
                    palette.accentSecondary.copy(alpha = 0.14f),
                    Color.White.copy(alpha = 0.05f),
                    Color.White.copy(alpha = 0.14f)
                ) else listOf(
                    Color.White.copy(alpha = 0.92f),
                    Color(0xFFCFFAFE).copy(alpha = 0.42f),
                    Color.White.copy(alpha = 0.34f),
                    Color(0xFFBFDBFE).copy(alpha = 0.48f)
                )
            )
        }
    }

    val ambientShadow = if (isDark) {
        if (preset == LiquidGlassPreset.Accent) palette.accent.copy(alpha = 0.45f)
        else Color.Black.copy(alpha = 0.55f)
    } else {
        if (preset == LiquidGlassPreset.Accent) palette.accent.copy(alpha = 0.32f)
        else Color(0xFF0A3A7A).copy(alpha = 0.14f)
    }

    val spotShadow = if (isDark) Color.Black.copy(alpha = 0.65f) else Color(0xFF0055CC).copy(alpha = 0.16f)

    // Build GPU RenderEffect safely once per quantized size/radius change
    val blurPx = with(density) { blurRadius.toPx() }.coerceIn(0f, 120f)
    val cornerPx = with(density) { cornerRadius.toPx() }
    val renderEffect = remember(blurPx, cornerPx, glassSize, preset, isDark, useLiveBackdrop) {
        if (!useLiveBackdrop || Build.VERSION.SDK_INT < Build.VERSION_CODES.S || blurPx <= 0.5f) {
            null
        } else {
            runCatching {
                val blur = AndroidRenderEffect.createBlurEffect(blurPx, blurPx, Shader.TileMode.CLAMP)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    glassSize.width >= 16f && glassSize.height >= 16f &&
                    (preset == LiquidGlassPreset.Dock || preset == LiquidGlassPreset.Chrome)
                ) {
                    val shader = RuntimeShader(LIQUID_LENS_AGSL).apply {
                        setFloatUniform("resolution", glassSize.width, glassSize.height)
                        setFloatUniform(
                            "cornerRadius",
                            cornerPx.coerceIn(0f, minOf(glassSize.width, glassSize.height) * 0.5f)
                        )
                        setFloatUniform("refractionStrength", if (preset == LiquidGlassPreset.Dock) 11.5f else 6.5f)
                        setFloatUniform("chromaticAmount", if (preset == LiquidGlassPreset.Dock) 2.2f else 1.1f)
                        setFloatUniform("rimHighlight", if (isDark) 0.95f else 0.72f)
                    }
                    val lens = AndroidRenderEffect.createRuntimeShaderEffect(shader, "content")
                    AndroidRenderEffect.createChainEffect(lens, blur).asComposeRenderEffect()
                } else {
                    blur.asComposeRenderEffect()
                }
            }.getOrNull()
        }
    }

    Box(
        modifier = modifier
            .onGloballyPositioned { coords ->
                if (!coords.isAttached) return@onGloballyPositioned
                glassRootOffset.value = coords.positionInRoot()
                if (useLiveBackdrop) {
                    val qW = ((coords.size.width / 8f).roundToInt() * 8f).coerceAtLeast(0f)
                    val qH = ((coords.size.height / 8f).roundToInt() * 8f).coerceAtLeast(0f)
                    val quantized = Size(qW, qH)
                    if (quantized != glassSize) {
                        glassSize = quantized
                    }
                }
            }
            .then(
                if (shadowElevation > 0.dp) {
                    Modifier.shadow(
                        elevation = shadowElevation,
                        shape = shape,
                        ambientColor = ambientShadow,
                        spotColor = spotShadow,
                        clip = false
                    )
                } else Modifier
            )
            .clip(shape),
        contentAlignment = contentAlignment
    ) {
        // Layer 1: Live refracted & blurred backdrop sampling (only for floating glass outside source)
        if (backdrop != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        if (renderEffect != null) {
                            this.renderEffect = renderEffect
                        }
                        clip = true
                        this.shape = shape
                    }
                    .drawBehind {
                        if (backdrop.disabled ||
                            !backdrop.isRecorded ||
                            backdrop.isRecording ||
                            backdrop.recordedWidth <= 0 ||
                            backdrop.recordedHeight <= 0
                        ) return@drawBehind
                        val hwAccel = runCatching { drawContext.canvas.nativeCanvas.isHardwareAccelerated }.getOrDefault(false)
                        if (!hwAccel) return@drawBehind

                        val relX = backdrop.rootOffset.x - glassRootOffset.value.x
                        val relY = backdrop.rootOffset.y - glassRootOffset.value.y
                        translate(left = relX, top = relY) {
                            try {
                                drawLayer(backdrop.graphicsLayer)
                            } catch (_: Throwable) {
                                backdrop.disabled = true
                                backdrop.isRecorded = false
                            }
                        }
                    }
            )
        }

        // Layer 2: Translucent liquid glass tint + vertical specular light wash
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(baseTint)
                .background(
                    Brush.verticalGradient(
                        0.0f to topGloss,
                        0.42f to Color.Transparent,
                        1.0f to bottomTint
                    )
                )
                .drawBehind {
                    // Subtle top inner liquid meniscus highlight band
                    val bandH = (size.height * 0.24f).coerceIn(2f, 22f)
                    drawRect(
                        brush = Brush.verticalGradient(
                            0f to Color.White.copy(alpha = if (isDark) 0.10f else 0.34f),
                            1f to Color.Transparent,
                            startY = 0f,
                            endY = bandH
                        ),
                        size = Size(size.width, bandH)
                    )
                }
                .border(width = borderWidth, brush = rimBrush, shape = shape)
        )

        // Layer 3: Razor-sharp foreground content
        content()
    }
}

/**
 * Convenience modifier for simple frosted glass cards/containers without nested Box boilerplate
 * (e.g., list containers, inline cards, chips, badges).
 */
@Composable
fun Modifier.liquidGlassCard(
    shape: Shape = RoundedCornerShape(20.dp),
    elevated: Boolean = false,
    accentTinted: Boolean = false,
    borderWidth: Dp = 1.dp
): Modifier {
    val palette = LocalGlarryPalette.current
    val isDark = palette.isDark
    val fill = when {
        accentTinted -> palette.accentSoft.copy(alpha = if (isDark) 0.68f else 0.80f)
        elevated -> palette.glassSurfaceElevated
        else -> palette.glassSurface
    }
    val borderBrush = Brush.linearGradient(
        colors = when {
            accentTinted -> listOf(
                palette.accent.copy(alpha = if (isDark) 0.58f else 0.45f),
                palette.accentSecondary.copy(alpha = if (isDark) 0.38f else 0.28f),
                palette.accent.copy(alpha = if (isDark) 0.22f else 0.18f)
            )
            isDark -> listOf(
                Color.White.copy(alpha = 0.26f),
                palette.accentSecondary.copy(alpha = 0.13f),
                Color.White.copy(alpha = 0.06f),
                Color.White.copy(alpha = 0.14f)
            )
            else -> listOf(
                Color.White.copy(alpha = 0.94f),
                Color(0xFFA5F3FC).copy(alpha = 0.45f),
                Color.White.copy(alpha = 0.38f),
                Color(0xFF93C5FD).copy(alpha = 0.42f)
            )
        }
    )
    val glossBrush = Brush.verticalGradient(
        0.0f to if (isDark) Color.White.copy(alpha = 0.09f) else Color.White.copy(alpha = 0.52f),
        0.45f to Color.Transparent,
        1.0f to if (isDark) palette.accentSecondary.copy(alpha = 0.04f) else Color(0xFFD6EAFF).copy(alpha = 0.18f)
    )
    return this
        .clip(shape)
        .background(fill)
        .background(glossBrush)
        .border(borderWidth, borderBrush, shape)
}
