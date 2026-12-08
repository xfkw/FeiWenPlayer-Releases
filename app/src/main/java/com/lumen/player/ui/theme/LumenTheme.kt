package com.lumen.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lumen.player.domain.model.AppThemeStyle

@Immutable
data class LumenThemeTokens(
    val style: AppThemeStyle,
    val background: Color,
    val surfaceCard: Color,
    val surfaceElevated: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSecondary: Color,
    val cardBorderTop: Color,
    val cardBorder: Color,
    val cardCornerRadius: Dp,
    val useSquigglyProgress: Boolean,
    val useFluentAccentRail: Boolean,
    val useHaloRing: Boolean
)

val LocalLumenTokens = staticCompositionLocalOf {
    tokensForStyle(AppThemeStyle.IPOD_MINIMAL)
}

fun tokensForStyle(style: AppThemeStyle): LumenThemeTokens = when (style) {
    AppThemeStyle.IPOD_MINIMAL -> LumenThemeTokens(
        style = style,
        background = Color(0xFF000000),
        surfaceCard = Color(0xFF111216),
        surfaceElevated = Color(0xFF1A1B21),
        accent = Color(0xFFFA243C),
        onAccent = Color.White,
        accentSecondary = Color(0xFFF5A65B),
        cardBorderTop = Color.White.copy(alpha = 0.14f),
        cardBorder = Color.White.copy(alpha = 0.08f),
        cardCornerRadius = 14.dp,
        useSquigglyProgress = false,
        useFluentAccentRail = false,
        useHaloRing = false
    )
    AppThemeStyle.APPLE_LIQUID_GLASS -> LumenThemeTokens(
        style = style,
        background = Color(0xFF070910),
        surfaceCard = Color(0x28FFFFFF),
        surfaceElevated = Color(0x36FFFFFF),
        accent = Color(0xFFFFFFFF),
        onAccent = Color(0xFF0A0C12),
        accentSecondary = Color(0xFFF5A65B),
        cardBorderTop = Color.White.copy(alpha = 0.34f),
        cardBorder = Color.White.copy(alpha = 0.16f),
        cardCornerRadius = 22.dp,
        useSquigglyProgress = false,
        useFluentAccentRail = false,
        useHaloRing = false
    )
    AppThemeStyle.GOOGLE_M3 -> LumenThemeTokens(
        style = style,
        background = Color(0xFF171311),
        surfaceCard = Color(0xFF26201D),
        surfaceElevated = Color(0xFF332A25),
        accent = Color(0xFFF6B686),
        onAccent = Color(0xFF1D130E),
        accentSecondary = Color(0xFF8DB4F7),
        cardBorderTop = Color.White.copy(alpha = 0.08f),
        cardBorder = Color.White.copy(alpha = 0.05f),
        cardCornerRadius = 24.dp,
        useSquigglyProgress = true,
        useFluentAccentRail = false,
        useHaloRing = false
    )
    AppThemeStyle.MICROSOFT_FLUENT -> LumenThemeTokens(
        style = style,
        background = Color(0xFF131820),
        surfaceCard = Color(0xB8242B36),
        surfaceElevated = Color(0xCC303845),
        accent = Color(0xFFF5A65B),
        onAccent = Color(0xFF121720),
        accentSecondary = Color(0xFF6EA8FE),
        cardBorderTop = Color.White.copy(alpha = 0.24f),
        cardBorder = Color.White.copy(alpha = 0.10f),
        cardCornerRadius = 10.dp,
        useSquigglyProgress = false,
        useFluentAccentRail = true,
        useHaloRing = false
    )
    AppThemeStyle.BYTEDANCE_SODA -> LumenThemeTokens(
        style = style,
        background = Color(0xFF000000),
        surfaceCard = Color(0xFF121417),
        surfaceElevated = Color(0xFF1A1E24),
        accent = Color(0xFF19E6FF),
        onAccent = Color(0xFF04070B),
        accentSecondary = Color(0xFFFF6E5E),
        cardBorderTop = Color(0xFF19E6FF).copy(alpha = 0.26f),
        cardBorder = Color.White.copy(alpha = 0.08f),
        cardCornerRadius = 16.dp,
        useSquigglyProgress = false,
        useFluentAccentRail = false,
        useHaloRing = true
    )
}

@Composable
fun LumenTheme(
    themeStyle: AppThemeStyle,
    content: @Composable () -> Unit
) {
    val tokens = tokensForStyle(themeStyle)
    val colorScheme = darkColorScheme(
        primary = tokens.accent,
        secondary = tokens.accentSecondary,
        background = tokens.background,
        surface = if (themeStyle == AppThemeStyle.APPLE_LIQUID_GLASS) Color(0xFF161A24) else tokens.surfaceCard,
        surfaceVariant = tokens.surfaceElevated,
        onBackground = Color.White,
        onSurface = Color.White,
        onPrimary = tokens.onAccent
    )

    CompositionLocalProvider(LocalLumenTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
