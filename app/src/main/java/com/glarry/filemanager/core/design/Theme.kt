package com.glarry.filemanager.core.design

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private fun lightScheme(palette: GlarryPalette) = lightColorScheme(
    primary = palette.accent,
    onPrimary = Color.White,
    primaryContainer = palette.accentSoft,
    onPrimaryContainer = palette.accentHover,
    secondary = palette.accentSecondary,
    onSecondary = Color.White,
    secondaryContainer = palette.surfaceVariant,
    onSecondaryContainer = palette.textPrimary,
    tertiary = Color(0xFF6366F1),
    onTertiary = Color.White,
    background = palette.background,
    onBackground = palette.textPrimary,
    surface = palette.surface,
    onSurface = palette.textPrimary,
    surfaceVariant = palette.surfaceVariant,
    onSurfaceVariant = palette.textSecondary,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F9FF),
    surfaceContainer = Color(0xFFECF3FC),
    surfaceContainerHigh = Color(0xFFE2ECF9),
    surfaceContainerHighest = Color(0xFFD7E4F5),
    outline = Color(0xFF7B93B2),
    outlineVariant = palette.divider,
    error = palette.danger,
    onError = Color.White,
    errorContainer = palette.dangerSoft,
    onErrorContainer = palette.danger,
    surfaceTint = Color.Transparent,
    inverseSurface = palette.textPrimary,
    inverseOnSurface = Color.White
)

private fun darkScheme(palette: GlarryPalette): ColorScheme {
    val amoled = palette.isAmoled
    return darkColorScheme(
        primary = palette.accent,
        onPrimary = Color(0xFF041427),
        primaryContainer = palette.accentSoft,
        onPrimaryContainer = palette.accentHover,
        secondary = palette.accentSecondary,
        onSecondary = Color(0xFF041D1B),
        secondaryContainer = palette.surfaceVariant,
        onSecondaryContainer = palette.textPrimary,
        tertiary = Color(0xFF818CF8),
        onTertiary = Color(0xFF101342),
        background = palette.background,
        onBackground = palette.textPrimary,
        surface = palette.surface,
        onSurface = palette.textPrimary,
        surfaceVariant = palette.surfaceVariant,
        onSurfaceVariant = palette.textSecondary,
        surfaceContainerLowest = if (amoled) Color(0xFF000000) else Color(0xFF050A14),
        surfaceContainerLow = if (amoled) Color(0xFF070C15) else Color(0xFF0B1426),
        surfaceContainer = if (amoled) Color(0xFF0D1422) else Color(0xFF101C32),
        surfaceContainerHigh = if (amoled) Color(0xFF141E30) else Color(0xFF162846),
        surfaceContainerHighest = if (amoled) Color(0xFF1B273D) else Color(0xFF1E3459),
        outline = if (amoled) Color(0xFF4B5E78) else Color(0xFF566E8F),
        outlineVariant = palette.divider,
        error = palette.danger,
        onError = Color(0xFF3E0815),
        errorContainer = palette.dangerSoft,
        onErrorContainer = palette.danger,
        surfaceTint = Color.Transparent,
        inverseSurface = palette.textPrimary,
        inverseOnSurface = Color(0xFF071020)
    )
}

/** Adapts Material You wallpaper colors harmoniously into the Liquid Glass aurora tokens. */
private fun ColorScheme.toGlarryPalette(dark: Boolean): GlarryPalette {
    val base = if (dark) DarkPalette else LightPalette
    return base.copy(
        surface = background,
        background = background,
        surfaceVariant = surfaceVariant.copy(alpha = if (dark) 0.65f else 0.72f),
        divider = outlineVariant.copy(alpha = 0.45f),
        border = if (dark) Color.White.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.80f),
        textPrimary = onSurface,
        textSecondary = onSurfaceVariant,
        textTertiary = onSurfaceVariant.copy(alpha = 0.70f),
        accent = primary,
        accentHover = onPrimaryContainer,
        accentSoft = primaryContainer.copy(alpha = if (dark) 0.78f else 0.84f),
        accentSecondary = tertiary,
        orbPrimary = primary.copy(alpha = if (dark) 0.36f else 0.24f),
        orbSecondary = tertiary.copy(alpha = if (dark) 0.26f else 0.20f),
        orbTertiary = secondary.copy(alpha = if (dark) 0.22f else 0.16f),
        orbAccent = primary.copy(alpha = if (dark) 0.22f else 0.16f),
        glassSurface = if (dark) surfaceContainer.copy(alpha = 0.56f) else Color.White.copy(alpha = 0.62f),
        glassSurfaceElevated = if (dark) surfaceContainerHigh.copy(alpha = 0.68f) else Color.White.copy(alpha = 0.78f),
        isDark = dark,
        isAmoled = false
    )
}

@Composable
fun GlarryTheme(
    content: @Composable () -> Unit
) {
    val mode by ThemePreferences.mode.collectAsState()
    val dynamicEnabled by ThemePreferences.dynamicColor.collectAsState()
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val context = LocalContext.current
    val dynamicScheme = if (
        dynamicEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && mode != ThemeMode.AMOLED
    ) {
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        null
    }
    val palette = when {
        dynamicScheme != null -> dynamicScheme.toGlarryPalette(dark)
        mode == ThemeMode.AMOLED -> AmoledPalette
        dark -> DarkPalette
        else -> LightPalette
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.setDecorFitsSystemWindows(window, false)
            @Suppress("DEPRECATION")
            window.statusBarColor = android.graphics.Color.TRANSPARENT
            @Suppress("DEPRECATION")
            window.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = false
            }
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    CompositionLocalProvider(LocalGlarryPalette provides palette) {
        MaterialTheme(
            colorScheme = dynamicScheme ?: if (dark) darkScheme(palette) else lightScheme(palette),
            typography = GlarryTypography,
            content = content
        )
    }
}
