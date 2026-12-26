package com.zterouter.manager.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object AppColors {
    val Background = Color(0xFF0B1220)
    val Surface = Color(0xFF111A2E)
    val SurfaceVariant = Color(0xFF18243E)
    val SurfaceElevated = Color(0xFF1E2D4D)
    val Border = Color(0xFF253659)

    val Emerald = Color(0xFF10B981)
    val EmeraldSoft = Color(0xFF12352C)
    val Cyan = Color(0xFF38BDF8)
    val CyanSoft = Color(0xFF102B42)
    val Amber = Color(0xFFF59E0B)
    val AmberSoft = Color(0xFF3A2910)
    val Danger = Color(0xFFEF4444)
    val DangerSoft = Color(0xFF3B151B)

    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
}

private val DarkColors = darkColorScheme(
    primary = AppColors.Emerald,
    onPrimary = Color(0xFF042F22),
    primaryContainer = AppColors.EmeraldSoft,
    onPrimaryContainer = AppColors.Emerald,
    secondary = AppColors.Cyan,
    onSecondary = Color(0xFF06253A),
    secondaryContainer = AppColors.CyanSoft,
    onSecondaryContainer = AppColors.Cyan,
    tertiary = AppColors.Amber,
    onTertiary = Color(0xFF311E00),
    background = AppColors.Background,
    onBackground = AppColors.TextPrimary,
    surface = AppColors.Surface,
    onSurface = AppColors.TextPrimary,
    surfaceVariant = AppColors.SurfaceVariant,
    onSurfaceVariant = AppColors.TextSecondary,
    error = AppColors.Danger,
    onError = Color.White,
    errorContainer = AppColors.DangerSoft,
    onErrorContainer = Color(0xFFFCA5A5),
    outline = AppColors.Border
)

@Composable
fun ZteRouterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        content = content
    )
}
