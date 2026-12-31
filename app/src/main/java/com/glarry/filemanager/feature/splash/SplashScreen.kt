package com.glarry.filemanager.feature.splash

import android.app.Activity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.glarry.filemanager.core.design.ThemeMode
import com.glarry.filemanager.core.design.ThemePreferences
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassBrandMark
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassPreset
import com.glarry.filemanager.core.design.liquidglass.LiquidGlassSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val AuroraDeep = Color(0xFF061536)
private val AuroraSapphire = Color(0xFF0066FF)
private val AuroraCyan = Color(0xFF06B6D4)
private val AuroraTeal = Color(0xFF2DD4BF)
private val SmoothEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * Liquid Glass splash screen showcasing the new crystal cloud+folder logo,
 * sapphire-to-aqua aurora backdrop, and a floating glass launch pill.
 */
@Composable
fun GlarrySplashScreen(onFinished: () -> Unit) {
    val mode by ThemePreferences.mode.collectAsState()
    val systemDark = isSystemInDarkTheme()
    val dark = when (mode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }

    val view = LocalView.current
    DisposableEffect(view, dark) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val prevLightStatus = controller?.isAppearanceLightStatusBars ?: !dark
        if (controller != null) {
            controller.isAppearanceLightStatusBars = false
        }
        onDispose {
            if (controller != null) {
                controller.isAppearanceLightStatusBars = prevLightStatus
            }
        }
    }

    val scope = rememberCoroutineScope()
    val logoScale = remember { Animatable(0.72f) }
    val logoAlpha = remember { Animatable(0f) }
    val lockupLift = remember { Animatable(0f) }
    val lowerAlpha = remember { Animatable(0f) }
    val lowerShift = remember { Animatable(24f) }
    val barProgress = remember { Animatable(0f) }
    val exitAlpha = remember { Animatable(1f) }
    val finishing = remember { booleanArrayOf(false) }

    suspend fun playExit() {
        if (finishing[0]) return
        finishing[0] = true
        exitAlpha.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
        onFinished()
    }

    LaunchedEffect(Unit) {
        launch {
            logoAlpha.animateTo(1f, tween(520, easing = SmoothEase))
        }
        launch {
            logoScale.animateTo(1f, tween(680, easing = SmoothEase))
        }
        launch {
            delay(520)
            lockupLift.animateTo(-64f, tween(620, easing = SmoothEase))
        }
        launch {
            delay(620)
            launch { lowerAlpha.animateTo(1f, tween(480, easing = FastOutSlowInEasing)) }
            lowerShift.animateTo(0f, tween(540, easing = SmoothEase))
        }
        launch {
            delay(760)
            barProgress.animateTo(1f, tween(1350, easing = FastOutSlowInEasing))
        }
        delay(2250)
        playExit()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = exitAlpha.value }
            .background(AuroraDeep)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                scope.launch { playExit() }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(AuroraDeep, Color(0xFF0A2E7A), Color(0xFF0369A1), Color(0xFF0D9488)),
                    start = Offset(0f, h),
                    end = Offset(w, 0f)
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(AuroraSapphire.copy(alpha = 0.65f), Color.Transparent),
                    center = Offset(w * 0.14f, h * 0.22f),
                    radius = w * 0.92f
                ),
                center = Offset(w * 0.14f, h * 0.22f),
                radius = w * 0.92f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(AuroraTeal.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(w * 0.90f, h * 0.12f),
                    radius = w * 0.85f
                ),
                center = Offset(w * 0.90f, h * 0.12f),
                radius = w * 0.85f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(AuroraCyan.copy(alpha = 0.36f), Color.Transparent),
                    center = Offset(w * 0.50f, h * 0.72f),
                    radius = w * 0.85f
                ),
                center = Offset(w * 0.50f, h * 0.72f),
                radius = w * 0.85f
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    alpha = logoAlpha.value
                    scaleX = logoScale.value
                    scaleY = logoScale.value
                    translationY = lockupLift.value * density
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LiquidGlassBrandMark(size = 112.dp, cornerRadius = 32.dp)
            Spacer(Modifier.height(18.dp))
            Text(
                text = "Cloud Drive",
                color = Color.White,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.SansSerif,
                letterSpacing = 1.sp
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "LIQUID GLASS DRIVE",
                color = Color(0xFFBDF4FF),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 2.8.sp
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 34.dp)
                .graphicsLayer {
                    alpha = lowerAlpha.value
                    translationY = lowerShift.value * density
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(30.dp),
                cornerRadius = 30.dp,
                preset = LiquidGlassPreset.Card,
                tintOverride = Color.White.copy(alpha = 0.14f),
                useLiveBackdrop = false
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Files, Gallery & Drive\nin fluid liquid glass",
                        color = Color.White,
                        fontSize = 20.sp,
                        lineHeight = 26.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Private on-device browsing with seamless multi-account Google Drive sync.",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.20f))
                            .clickable { scope.launch { playExit() } }
                            .padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Open Cloud Drive",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.width(12.dp))
                        Box(
                            modifier = Modifier
                                .width(48.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color.White.copy(alpha = 0.26f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(barProgress.value)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Brush.horizontalGradient(listOf(Color.White, AuroraTeal)))
                            )
                        }
                    }
                }
            }
        }
    }
}
