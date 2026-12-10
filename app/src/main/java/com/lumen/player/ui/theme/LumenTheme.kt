package com.lumen.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.lumen.player.domain.model.AppThemeStyle

/**
 * 全局语义化设计 Token。
 *
 * 所有页面文字/图标/分割线/填充都应从这里取色，禁止再写死 Color.White，
 * 这样才能保证浅色主题下不会出现「白字白底」。
 */
@Immutable
data class LumenThemeTokens(
    val style: AppThemeStyle,
    /** 是否为浅色主题 */
    val isLight: Boolean,
    val background: Color,
    val surfaceCard: Color,
    val surfaceElevated: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSecondary: Color,
    // ---- 语义色（新增）----
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val divider: Color,
    /** 未选中图标 / 次要图标的默认色 */
    val iconTint: Color,
    /** 图标按钮的浅色填充背景（替代 White.copy(0.08f)） */
    val subtleFill: Color,
    /** 稍强的填充背景 */
    val strongFill: Color,
    /** 表面上的主文字（等价于 textPrimary，便于语义表达） */
    val onSurface: Color,
    /** Banner 图片上的遮罩，保证白字可读（浅色下也需要） */
    val bannerScrim: Color,
    /** 品牌点缀色：Logo / 当前播放 / 选中导航 */
    val brandTint: Color,
    // ---- 兼容旧字段 ----
    val cardBorderTop: Color,
    val cardBorder: Color,
    val cardCornerRadius: Dp,
    val useSquigglyProgress: Boolean,
    val useFluentAccentRail: Boolean,
    val useHaloRing: Boolean
)

val LocalLumenTokens = staticCompositionLocalOf {
    tokensForStyle(AppThemeStyle.LUXURY_LIGHT)
}

fun tokensForStyle(style: AppThemeStyle): LumenThemeTokens = when (style) {
    AppThemeStyle.LUXURY_LIGHT -> LumenThemeTokens(
        style = style,
        isLight = true,
        background = Color(0xFFF5F4F1),       // 暖雾白
        surfaceCard = Color(0xFFFFFFFF),      // 纯净白
        surfaceElevated = Color(0xFFF0EDF2),  // 雾灰紫白
        accent = Color(0xFFA49AAE),           // 灰调薰衣草
        onAccent = Color(0xFFFFFFFF),
        accentSecondary = Color(0xFFB8AAA0),  // 香槟灰棕
        textPrimary = Color(0xFF29282B),      // 柔黑灰
        textSecondary = Color(0xFF89878D),    // 中性灰
        textTertiary = Color(0xFFAAA8AE),     // 浅灰
        divider = Color(0xFFEAE8E4),          // 淡灰
        iconTint = Color(0xFF89878D),
        subtleFill = Color(0xFFF0EDF2),
        strongFill = Color(0xFFE7E3EA),
        onSurface = Color(0xFF29282B),
        bannerScrim = Color(0x66000000),
        brandTint = Color(0xFF9A8FA6),
        cardBorderTop = Color(0xFFEAE8E4),
        cardBorder = Color(0xFFEAE8E4),
        cardCornerRadius = 20.dp,
        useSquigglyProgress = false,
        useFluentAccentRail = false,
        useHaloRing = false
    )

    AppThemeStyle.LUXURY_DARK -> LumenThemeTokens(
        style = style,
        isLight = false,
        background = Color(0xFF1D1D21),       // 石墨黑灰
        surfaceCard = Color(0xFF28282E),      // 深灰
        surfaceElevated = Color(0xFF33333B),
        accent = Color(0xFFB2A7BC),           // 柔雾紫
        onAccent = Color(0xFF1D1D21),
        accentSecondary = Color(0xFFA99B91),  // 灰棕
        textPrimary = Color(0xFFF0EFF1),      // 柔和白
        textSecondary = Color(0xFFAAA8AF),    // 银灰
        textTertiary = Color(0xFF85828A),     // 深银灰
        divider = Color(0xFF39383F),          // 深灰
        iconTint = Color(0xFFAAA8AF),
        subtleFill = Color.White.copy(alpha = 0.08f),
        strongFill = Color.White.copy(alpha = 0.14f),
        onSurface = Color(0xFFF0EFF1),
        bannerScrim = Color(0x99000000),
        brandTint = Color(0xFFB2A7BC),
        cardBorderTop = Color(0xFF39383F),
        cardBorder = Color(0xFF39383F),
        cardCornerRadius = 20.dp,
        useSquigglyProgress = false,
        useFluentAccentRail = false,
        useHaloRing = false
    )

    AppThemeStyle.IPOD_MINIMAL -> LumenThemeTokens(
        style = style,
        isLight = false,
        background = Color(0xFF000000),
        surfaceCard = Color(0xFF111216),
        surfaceElevated = Color(0xFF1A1B21),
        accent = Color(0xFFFA243C),
        onAccent = Color.White,
        accentSecondary = Color(0xFFF5A65B),
        textPrimary = Color.White,
        textSecondary = Color.White.copy(alpha = 0.62f),
        textTertiary = Color.White.copy(alpha = 0.42f),
        divider = Color.White.copy(alpha = 0.08f),
        iconTint = Color.White.copy(alpha = 0.5f),
        subtleFill = Color.White.copy(alpha = 0.09f),
        strongFill = Color.White.copy(alpha = 0.16f),
        onSurface = Color.White,
        bannerScrim = Color(0x99000000),
        brandTint = Color(0xFFFA243C),
        cardBorderTop = Color.White.copy(alpha = 0.14f),
        cardBorder = Color.White.copy(alpha = 0.08f),
        cardCornerRadius = 14.dp,
        useSquigglyProgress = false,
        useFluentAccentRail = false,
        useHaloRing = false
    )

    AppThemeStyle.APPLE_LIQUID_GLASS -> LumenThemeTokens(
        style = style,
        isLight = false,
        background = Color(0xFF070910),
        surfaceCard = Color(0x28FFFFFF),
        surfaceElevated = Color(0x36FFFFFF),
        accent = Color(0xFFFFFFFF),
        onAccent = Color(0xFF0A0C12),
        accentSecondary = Color(0xFFF5A65B),
        textPrimary = Color.White,
        textSecondary = Color.White.copy(alpha = 0.62f),
        textTertiary = Color.White.copy(alpha = 0.42f),
        divider = Color.White.copy(alpha = 0.16f),
        iconTint = Color.White.copy(alpha = 0.55f),
        subtleFill = Color.White.copy(alpha = 0.16f),
        strongFill = Color.White.copy(alpha = 0.28f),
        onSurface = Color.White,
        bannerScrim = Color(0x99000000),
        brandTint = Color.White,
        cardBorderTop = Color.White.copy(alpha = 0.34f),
        cardBorder = Color.White.copy(alpha = 0.16f),
        cardCornerRadius = 22.dp,
        useSquigglyProgress = false,
        useFluentAccentRail = false,
        useHaloRing = false
    )

    AppThemeStyle.GOOGLE_M3 -> LumenThemeTokens(
        style = style,
        isLight = false,
        background = Color(0xFF171311),
        surfaceCard = Color(0xFF26201D),
        surfaceElevated = Color(0xFF332A25),
        accent = Color(0xFFF6B686),
        onAccent = Color(0xFF1D130E),
        accentSecondary = Color(0xFF8DB4F7),
        textPrimary = Color.White,
        textSecondary = Color.White.copy(alpha = 0.62f),
        textTertiary = Color.White.copy(alpha = 0.42f),
        divider = Color.White.copy(alpha = 0.06f),
        iconTint = Color.White.copy(alpha = 0.5f),
        subtleFill = Color.White.copy(alpha = 0.07f),
        strongFill = Color.White.copy(alpha = 0.14f),
        onSurface = Color.White,
        bannerScrim = Color(0x99000000),
        brandTint = Color(0xFFF6B686),
        cardBorderTop = Color.White.copy(alpha = 0.08f),
        cardBorder = Color.White.copy(alpha = 0.05f),
        cardCornerRadius = 24.dp,
        useSquigglyProgress = true,
        useFluentAccentRail = false,
        useHaloRing = false
    )

    AppThemeStyle.MICROSOFT_FLUENT -> LumenThemeTokens(
        style = style,
        isLight = false,
        background = Color(0xFF131820),
        surfaceCard = Color(0xB8242B36),
        surfaceElevated = Color(0xCC303845),
        accent = Color(0xFFF5A65B),
        onAccent = Color(0xFF121720),
        accentSecondary = Color(0xFF6EA8FE),
        textPrimary = Color.White,
        textSecondary = Color.White.copy(alpha = 0.62f),
        textTertiary = Color.White.copy(alpha = 0.42f),
        divider = Color.White.copy(alpha = 0.1f),
        iconTint = Color.White.copy(alpha = 0.5f),
        subtleFill = Color.White.copy(alpha = 0.1f),
        strongFill = Color.White.copy(alpha = 0.18f),
        onSurface = Color.White,
        bannerScrim = Color(0x99000000),
        brandTint = Color(0xFFF5A65B),
        cardBorderTop = Color.White.copy(alpha = 0.24f),
        cardBorder = Color.White.copy(alpha = 0.10f),
        cardCornerRadius = 10.dp,
        useSquigglyProgress = false,
        useFluentAccentRail = true,
        useHaloRing = false
    )

    AppThemeStyle.BYTEDANCE_SODA -> LumenThemeTokens(
        style = style,
        isLight = false,
        background = Color(0xFF000000),
        surfaceCard = Color(0xFF121417),
        surfaceElevated = Color(0xFF1A1E24),
        accent = Color(0xFF19E6FF),
        onAccent = Color(0xFF04070B),
        accentSecondary = Color(0xFFFF6E5E),
        textPrimary = Color.White,
        textSecondary = Color.White.copy(alpha = 0.62f),
        textTertiary = Color.White.copy(alpha = 0.42f),
        divider = Color.White.copy(alpha = 0.08f),
        iconTint = Color.White.copy(alpha = 0.5f),
        subtleFill = Color.White.copy(alpha = 0.08f),
        strongFill = Color.White.copy(alpha = 0.16f),
        onSurface = Color.White,
        bannerScrim = Color(0x99000000),
        brandTint = Color(0xFF19E6FF),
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
    val colorScheme = if (tokens.isLight) {
        lightColorScheme(
            primary = tokens.accent,
            secondary = tokens.accentSecondary,
            tertiary = tokens.brandTint,
            background = tokens.background,
            surface = tokens.surfaceCard,
            surfaceVariant = tokens.surfaceElevated,
            onPrimary = tokens.onAccent,
            onBackground = tokens.textPrimary,
            onSurface = tokens.onSurface,
            onSurfaceVariant = tokens.textSecondary,
            outline = tokens.divider,
            outlineVariant = tokens.divider,
            surfaceContainerHighest = tokens.surfaceElevated
        )
    } else {
        darkColorScheme(
            primary = tokens.accent,
            secondary = tokens.accentSecondary,
            tertiary = tokens.brandTint,
            background = tokens.background,
            surface = if (themeStyle == AppThemeStyle.APPLE_LIQUID_GLASS) Color(0xFF161A24) else tokens.surfaceCard,
            surfaceVariant = tokens.surfaceElevated,
            onPrimary = tokens.onAccent,
            onBackground = tokens.textPrimary,
            onSurface = tokens.onSurface,
            onSurfaceVariant = tokens.textSecondary,
            outline = tokens.divider,
            outlineVariant = tokens.divider,
            surfaceContainerHighest = tokens.surfaceElevated
        )
    }

    CompositionLocalProvider(LocalLumenTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
