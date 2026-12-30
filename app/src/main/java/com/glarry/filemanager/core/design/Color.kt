package com.glarry.filemanager.core.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Complete Liquid Glass color & atmospheric token palette.
 * Cohesive "Arctic Sapphire & Glacial Aurora" identity matching the new crystal cloud logo.
 *
 * Tokens remain @Composable getters so switching Light / Dark / AMOLED / Material You
 * updates every screen instantaneously without rewriting call sites.
 */
data class GlarryPalette(
    val surface: Color,
    val background: Color,
    val surfaceVariant: Color,
    val divider: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val accentHover: Color,
    val accentSoft: Color,
    val accentSecondary: Color,
    val success: Color,
    val successSoft: Color,
    val warning: Color,
    val warningSoft: Color,
    val danger: Color,
    val dangerSoft: Color,
    val glassSurface: Color,
    val glassSurfaceElevated: Color,
    val orbPrimary: Color,
    val orbSecondary: Color,
    val orbTertiary: Color,
    val orbAccent: Color,
    val isDark: Boolean,
    val isAmoled: Boolean = false
)

/** Glacial Pearl & Electric Sapphire (Light Mode) */
val LightPalette = GlarryPalette(
    surface = Color(0xFFF2F6FC),
    background = Color(0xFFECF3FC),
    surfaceVariant = Color(0xFFDDEAF9).copy(alpha = 0.72f),
    divider = Color(0xFFBDD3EE).copy(alpha = 0.55f),
    border = Color(0xFFFFFFFF).copy(alpha = 0.80f),
    textPrimary = Color(0xFF0B1324),
    textSecondary = Color(0xFF3E4E68),
    textTertiary = Color(0xFF6B7E9B),
    accent = Color(0xFF0066FF),
    accentHover = Color(0xFF004FCC),
    accentSoft = Color(0xFFD7ECFF).copy(alpha = 0.88f),
    accentSecondary = Color(0xFF06B6D4),
    success = Color(0xFF059669),
    successSoft = Color(0xFFD1FAE5).copy(alpha = 0.85f),
    warning = Color(0xFFD97706),
    warningSoft = Color(0xFFFEF3C7).copy(alpha = 0.85f),
    danger = Color(0xFFE11D48),
    dangerSoft = Color(0xFFFFE4E6).copy(alpha = 0.88f),
    glassSurface = Color(0xFFFFFFFF).copy(alpha = 0.62f),
    glassSurfaceElevated = Color(0xFFFFFFFF).copy(alpha = 0.78f),
    orbPrimary = Color(0xFF3B82F6).copy(alpha = 0.24f),
    orbSecondary = Color(0xFF06B6D4).copy(alpha = 0.22f),
    orbTertiary = Color(0xFF6366F1).copy(alpha = 0.14f),
    orbAccent = Color(0xFF2DD4BF).copy(alpha = 0.22f),
    isDark = false,
    isAmoled = false
)

/** Midnight Abyss & Bioluminescent Aurora (Dark Mode) */
val DarkPalette = GlarryPalette(
    surface = Color(0xFF081020),
    background = Color(0xFF060B16),
    surfaceVariant = Color(0xFF13223A).copy(alpha = 0.68f),
    divider = Color(0xFFFFFFFF).copy(alpha = 0.10f),
    border = Color(0xFFFFFFFF).copy(alpha = 0.18f),
    textPrimary = Color(0xFFF1F5F9),
    textSecondary = Color(0xFF9AB0CC),
    textTertiary = Color(0xFF647A96),
    accent = Color(0xFF38BDF8),
    accentHover = Color(0xFF7DD3FC),
    accentSoft = Color(0xFF0E2C4D).copy(alpha = 0.82f),
    accentSecondary = Color(0xFF2DD4BF),
    success = Color(0xFF34D399),
    successSoft = Color(0xFF0D2E25).copy(alpha = 0.82f),
    warning = Color(0xFFFBBF24),
    warningSoft = Color(0xFF36280E).copy(alpha = 0.82f),
    danger = Color(0xFFFB7185),
    dangerSoft = Color(0xFF3B1522).copy(alpha = 0.85f),
    glassSurface = Color(0xFF0F1C32).copy(alpha = 0.56f),
    glassSurfaceElevated = Color(0xFF162846).copy(alpha = 0.68f),
    orbPrimary = Color(0xFF1D4ED8).copy(alpha = 0.42f),
    orbSecondary = Color(0xFF06B6D4).copy(alpha = 0.30f),
    orbTertiary = Color(0xFF4F46E5).copy(alpha = 0.24f),
    orbAccent = Color(0xFF0D9488).copy(alpha = 0.28f),
    isDark = true,
    isAmoled = false
)

/** True OLED Void & Crystal Edge Glass (AMOLED Mode) */
val AmoledPalette = DarkPalette.copy(
    surface = Color(0xFF000000),
    background = Color(0xFF000000),
    surfaceVariant = Color(0xFF0B1220).copy(alpha = 0.78f),
    divider = Color(0xFFFFFFFF).copy(alpha = 0.08f),
    border = Color(0xFFFFFFFF).copy(alpha = 0.16f),
    glassSurface = Color(0xFF090F1A).copy(alpha = 0.72f),
    glassSurfaceElevated = Color(0xFF111C2E).copy(alpha = 0.82f),
    orbPrimary = Color(0xFF1D4ED8).copy(alpha = 0.24f),
    orbSecondary = Color(0xFF06B6D4).copy(alpha = 0.18f),
    orbTertiary = Color(0xFF4338CA).copy(alpha = 0.12f),
    orbAccent = Color(0xFF0D9488).copy(alpha = 0.16f),
    isDark = true,
    isAmoled = true
)

val LocalGlarryPalette = staticCompositionLocalOf { LightPalette }

private val palette: GlarryPalette
    @Composable
    @ReadOnlyComposable
    get() = LocalGlarryPalette.current

// Surfaces -------------------------------------------------------------------------------------
val PureWhite: Color
    @Composable @ReadOnlyComposable get() = palette.surface

val OffWhite: Color
    @Composable @ReadOnlyComposable get() = palette.background

val SurfaceVariant: Color
    @Composable @ReadOnlyComposable get() = palette.surfaceVariant

val CardBackground: Color
    @Composable @ReadOnlyComposable get() = palette.glassSurface

val DividerColor: Color
    @Composable @ReadOnlyComposable get() = palette.divider

val BorderSubtle: Color
    @Composable @ReadOnlyComposable get() = palette.border

// Typography -----------------------------------------------------------------------------------
val TextPrimary: Color
    @Composable @ReadOnlyComposable get() = palette.textPrimary

val TextSecondary: Color
    @Composable @ReadOnlyComposable get() = palette.textSecondary

val TextTertiary: Color
    @Composable @ReadOnlyComposable get() = palette.textTertiary

// Accent ---------------------------------------------------------------------------------------
val AccentBlue: Color
    @Composable @ReadOnlyComposable get() = palette.accent

val AccentBlueHover: Color
    @Composable @ReadOnlyComposable get() = palette.accentHover

val AccentBlueSoft: Color
    @Composable @ReadOnlyComposable get() = palette.accentSoft

val AccentCyan: Color
    @Composable @ReadOnlyComposable get() = palette.accentSecondary

// Semantic -------------------------------------------------------------------------------------
val SuccessGreen: Color
    @Composable @ReadOnlyComposable get() = palette.success

val SuccessGreenSoft: Color
    @Composable @ReadOnlyComposable get() = palette.successSoft

val WarningOrange: Color
    @Composable @ReadOnlyComposable get() = palette.warning

val WarningOrangeSoft: Color
    @Composable @ReadOnlyComposable get() = palette.warningSoft

val DangerRed: Color
    @Composable @ReadOnlyComposable get() = palette.danger

val DangerRedSoft: Color
    @Composable @ReadOnlyComposable get() = palette.dangerSoft

// File type jewel badge colours (harmonized with Liquid Glass) --------------------------------
val FolderYellow = Color(0xFFF59E0B)
val ImagePurple = Color(0xFF8B5CF6)
val VideoRed = Color(0xFFF43F5E)
val AudioGreen = Color(0xFF10B981)
val DocumentBlue = Color(0xFF0284C7)
val ArchiveOrange = Color(0xFFF97316)
val CodeCyan = Color(0xFF06B6D4)
val ApkTeal = Color(0xFF14B8A6)
