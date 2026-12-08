package com.lumen.player.ui.island

import android.graphics.Rect
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.abs

enum class CutoutAlignment {
    CENTERED,
    CORNER_LEFT,
    CORNER_RIGHT,
    NONE
}

@Immutable
data class CutoutIslandSpec(
    val alignment: CutoutAlignment,
    val cutoutWidthDp: Dp,
    val cutoutHeightDp: Dp,
    val topInsetDp: Dp,
    val maxCompactWidthDp: Dp,
    val centerOffsetDp: Dp,
    val screenWidthDp: Dp
) {
    val safeTopDp: Dp
        get() = (topInsetDp + cutoutHeightDp).coerceAtLeast(44.dp)
}

@Composable
fun rememberCutoutIslandSpec(): CutoutIslandSpec {
    val view = LocalView.current
    val density = LocalDensity.current
    val config = LocalConfiguration.current
    val screenWidthPx = with(density) { config.screenWidthDp.dp.toPx() }
    val screenWidthDp = config.screenWidthDp.dp
    val cutoutTopInsetPx = WindowInsets.displayCutout.getTop(density)

    return remember(cutoutTopInsetPx, view.rootWindowInsets, config.screenWidthDp, config.screenHeightDp, config.orientation) {
        val cutout = view.rootWindowInsets?.displayCutout
        val rects: List<Rect> = cutout?.boundingRects.orEmpty()
        val topRect = rects.firstOrNull { it.top <= 40 }

        if (topRect == null) {
            CutoutIslandSpec(
                alignment = CutoutAlignment.NONE,
                cutoutWidthDp = 0.dp,
                cutoutHeightDp = 28.dp,
                topInsetDp = 8.dp,
                maxCompactWidthDp = (screenWidthDp * 0.46f).coerceAtMost(210.dp),
                centerOffsetDp = 0.dp,
                screenWidthDp = screenWidthDp
            )
        } else {
            val rectCenterPx = (topRect.left + topRect.right) / 2f
            val screenCenterPx = screenWidthPx / 2f
            val offsetPx = rectCenterPx - screenCenterPx
            val isCentered = abs(offsetPx) < screenWidthPx * 0.14f

            val align = when {
                isCentered -> CutoutAlignment.CENTERED
                rectCenterPx < screenCenterPx -> CutoutAlignment.CORNER_LEFT
                else -> CutoutAlignment.CORNER_RIGHT
            }

            val widthDp = with(density) { topRect.width().toDp() }
            val heightDp = with(density) { topRect.height().toDp() }.coerceAtLeast(24.dp)
            val topDp = with(density) { topRect.top.toDp() }
            val offsetDp = if (isCentered) with(density) { offsetPx.toDp() } else 0.dp
            val resolvedTopInset = if (topDp < 4.dp) 8.dp else (topDp - 2.dp).coerceAtLeast(6.dp)

            CutoutIslandSpec(
                alignment = align,
                cutoutWidthDp = widthDp,
                cutoutHeightDp = heightDp,
                topInsetDp = resolvedTopInset,
                maxCompactWidthDp = (screenWidthDp * 0.46f).coerceAtMost(216.dp),
                centerOffsetDp = offsetDp,
                screenWidthDp = screenWidthDp
            )
        }
    }
}
