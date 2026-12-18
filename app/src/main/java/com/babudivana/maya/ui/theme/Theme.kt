package com.babudivana.maya.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.babudivana.maya.settings.ThemeVariant

data class MayaExtendedColors(
    val glowPrimary: Color = NeonPurple,
    val glowSecondary: Color = NeonPink,
    val accentCyan: Color = NeonCyan,
    val success: Color = SuccessMint,
    val warning: Color = WarningAmber,
    val errorSoft: Color = ErrorRose,
    val cardBorder: Color = ObsidianOutline,
    val cardBorderSubtle: Color = ObsidianOutlineSubtle,
    val surfaceElevated: Color = ObsidianSurfaceHigh,
    val isDark: Boolean = true
)

val LocalMayaColors = staticCompositionLocalOf { MayaExtendedColors() }

private val NeonRoyalScheme = darkColorScheme(
    primary = NeonPurple,
    onPrimary = Color(0xFF140024),
    primaryContainer = NeonPurpleDeep,
    onPrimaryContainer = Color(0xFFF3E8FF),
    secondary = NeonPink,
    onSecondary = Color(0xFF2B0018),
    secondaryContainer = Color(0xFF701A4D),
    onSecondaryContainer = Color(0xFFFCE7F3),
    tertiary = NeonCyan,
    onTertiary = Color(0xFF001F2E),
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = ObsidianSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineSubtle,
    error = ErrorRose,
    onError = Color(0xFF2E000A)
)

private val MidnightRoseScheme = darkColorScheme(
    primary = RosePrimary,
    onPrimary = Color(0xFF280012),
    primaryContainer = Color(0xFF831843),
    onPrimaryContainer = Color(0xFFFCE7F3),
    secondary = RoseSecondary,
    onSecondary = Color(0xFF1E0536),
    secondaryContainer = Color(0xFF581C87),
    onSecondaryContainer = Color(0xFFF3E8FF),
    tertiary = NeonCyan,
    background = RoseBg,
    onBackground = TextPrimaryDark,
    surface = RoseSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = RoseSurfaceVariant,
    onSurfaceVariant = Color(0xFFCBB0C9),
    outline = Color(0xFF5B2552),
    outlineVariant = Color(0xFF391636),
    error = ErrorRose
)

private val CyberVioletScheme = darkColorScheme(
    primary = CyberPrimary,
    onPrimary = Color(0xFF120530),
    primaryContainer = Color(0xFF4C1D95),
    onPrimaryContainer = Color(0xFFEDE9FE),
    secondary = CyberSecondary,
    onSecondary = Color(0xFF00242A),
    secondaryContainer = Color(0xFF164E63),
    onSecondaryContainer = Color(0xFFCFFAFE),
    tertiary = NeonPink,
    background = CyberBg,
    onBackground = TextPrimaryDark,
    surface = CyberSurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = CyberSurfaceVariant,
    onSurfaceVariant = Color(0xFFAFAEE0),
    outline = Color(0xFF35327A),
    outlineVariant = Color(0xFF211F52),
    error = ErrorRose
)

private val CleanLightScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF2E1065),
    secondary = LightSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFCE7F3),
    onSecondaryContainer = Color(0xFF500724),
    tertiary = Color(0xFF0284C7),
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextSecondary,
    outline = LightOutline,
    outlineVariant = Color(0xFFE5DAF8),
    error = Color(0xFFDC2626)
)

private val MayaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun MayaTheme(
    variant: ThemeVariant = ThemeVariant.NEON_ROYAL,
    content: @Composable () -> Unit
) {
    val colorScheme = when (variant) {
        ThemeVariant.NEON_ROYAL -> NeonRoyalScheme
        ThemeVariant.MIDNIGHT_ROSE -> MidnightRoseScheme
        ThemeVariant.CYBER_VIOLET -> CyberVioletScheme
        ThemeVariant.CLEAN_LIGHT -> CleanLightScheme
    }
    val extended = when (variant) {
        ThemeVariant.NEON_ROYAL -> MayaExtendedColors(
            glowPrimary = NeonPurple,
            glowSecondary = NeonPink,
            cardBorder = ObsidianOutline,
            cardBorderSubtle = ObsidianOutlineSubtle,
            surfaceElevated = ObsidianSurfaceHigh,
            isDark = true
        )
        ThemeVariant.MIDNIGHT_ROSE -> MayaExtendedColors(
            glowPrimary = RosePrimary,
            glowSecondary = RoseSecondary,
            cardBorder = Color(0xFF5B2552),
            cardBorderSubtle = Color(0xFF391636),
            surfaceElevated = Color(0xFF381637),
            isDark = true
        )
        ThemeVariant.CYBER_VIOLET -> MayaExtendedColors(
            glowPrimary = CyberPrimary,
            glowSecondary = CyberSecondary,
            cardBorder = Color(0xFF35327A),
            cardBorderSubtle = Color(0xFF211F52),
            surfaceElevated = Color(0xFF231F59),
            isDark = true
        )
        ThemeVariant.CLEAN_LIGHT -> MayaExtendedColors(
            glowPrimary = LightPrimary,
            glowSecondary = LightSecondary,
            success = Color(0xFF059669),
            warning = Color(0xFFD97706),
            errorSoft = Color(0xFFDC2626),
            cardBorder = LightOutline,
            cardBorderSubtle = Color(0xFFE5DAF8),
            surfaceElevated = Color(0xFFF3ECFF),
            isDark = false
        )
    }

    CompositionLocalProvider(LocalMayaColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MayaTypography,
            shapes = MayaShapes,
            content = content
        )
    }
}
