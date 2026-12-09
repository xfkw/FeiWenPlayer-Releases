package com.lumen.player.ui.island

import android.graphics.Rect
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.statusBars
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

/**
 * 由系统 DisplayCutout 的真实矩形推导出的屏幕顶部几何信息。
 * 不写死任何机型/分辨率/挖孔尺寸，居中挖孔、侧边挖孔、药丸、无挖孔、横屏均可自适应。
 */
@Immutable
data class CutoutIslandSpec(
    val alignment: CutoutAlignment,
    val cutoutWidthDp: Dp,
    val cutoutHeightDp: Dp,
    val topInsetDp: Dp,
    val maxCompactWidthDp: Dp,
    val centerOffsetDp: Dp,
    val screenWidthDp: Dp,
    val hasTopCutout: Boolean = false,
    val cutoutLeftDp: Dp = 0.dp,
    val cutoutRightDp: Dp = 0.dp,
    val cutoutTopDp: Dp = 0.dp,
    val cutoutBottomDp: Dp = 0.dp,
    val statusBarTopDp: Dp = 0.dp,
    val statusBarVisible: Boolean = false
) {
    /** 与挖孔（或状态栏）同一水平带的起点，紧贴屏幕顶缘 */
    val headerBandTopDp: Dp
        get() = when {
            hasTopCutout -> (cutoutTopDp - 2.dp).coerceAtLeast(0.dp)
            statusBarVisible -> (statusBarTopDp + 2.dp).coerceAtLeast(6.dp)
            else -> 6.dp
        }

    /** 与挖孔等高的标题带；无挖孔时用常规 44dp 标题栏高度 */
    val headerBandHeightDp: Dp
        get() = if (hasTopCutout) (cutoutHeightDp + 4.dp).coerceAtLeast(30.dp) else 44.dp

    /** 安全内容顶部 = 挖孔底部 + 2dp（无挖孔时 = 6dp + 44dp），取代旧版强制 44dp 下限 */
    val headerTotalTopDp: Dp
        get() = headerBandTopDp + headerBandHeightDp

    val safeTopDp: Dp
        get() = headerTotalTopDp

    /** 挖孔横向避让区间（左右各留 8dp 呼吸间距） */
    val avoidStartDp: Dp
        get() = (cutoutLeftDp - 8.dp).coerceAtLeast(0.dp)

    val avoidEndDp: Dp
        get() = (cutoutRightDp + 8.dp).coerceAtMost(screenWidthDp)

    /** 挖孔左侧/右侧可用宽度（扣除 16dp 屏幕边距） */
    val leftAvailableDp: Dp
        get() = (avoidStartDp - 16.dp).coerceAtLeast(0.dp)

    val rightAvailableDp: Dp
        get() = (screenWidthDp - avoidEndDp - 16.dp).coerceAtLeast(0.dp)
}

@Composable
fun rememberCutoutIslandSpec(statusBarVisible: Boolean = false): CutoutIslandSpec {
    val view = LocalView.current
    val density = LocalDensity.current
    val config = LocalConfiguration.current
    val screenWidthDp = config.screenWidthDp.dp
    val screenWidthPx = with(density) { screenWidthDp.toPx() }
    val screenHeightPx = with(density) { config.screenHeightDp.dp.toPx() }
    val cutoutTopInsetPx = WindowInsets.displayCutout.getTop(density)
    val statusBarTopPx = WindowInsets.statusBars.getTop(density)

    return remember(
        cutoutTopInsetPx,
        statusBarTopPx,
        view.rootWindowInsets,
        config.screenWidthDp,
        config.screenHeightDp,
        config.orientation,
        statusBarVisible
    ) {
        val cutout = view.rootWindowInsets?.displayCutout
        val rects: List<Rect> = cutout?.boundingRects.orEmpty()
        // 只认「顶部挖孔」：横屏侧边挖孔、底部挖孔等一律退化为常规状态栏带
        val topRect = rects.filter { r ->
            r.top < screenHeightPx * 0.12f &&
                r.bottom <= screenHeightPx * 0.32f &&
                r.left < screenWidthPx &&
                r.right > 0
        }.maxByOrNull { r -> r.width().toLong() * r.height() }

        val statusBarTopDp = with(density) { statusBarTopPx.toDp() }

        if (topRect == null) {
            CutoutIslandSpec(
                alignment = CutoutAlignment.NONE,
                cutoutWidthDp = 0.dp,
                cutoutHeightDp = 28.dp,
                topInsetDp = 8.dp,
                maxCompactWidthDp = (screenWidthDp * 0.46f).coerceAtMost(210.dp),
                centerOffsetDp = 0.dp,
                screenWidthDp = screenWidthDp,
                hasTopCutout = false,
                statusBarTopDp = statusBarTopDp,
                statusBarVisible = statusBarVisible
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

            val leftDp = with(density) { topRect.left.toDp() }.coerceAtLeast(0.dp)
            val rightDp = with(density) { topRect.right.toDp() }.coerceAtMost(screenWidthDp)
            val topDp = with(density) { topRect.top.toDp() }.coerceAtLeast(0.dp)
            val bottomDp = with(density) { topRect.bottom.toDp() }
            val heightDp = (bottomDp - topDp).coerceAtLeast(24.dp)
            val resolvedTopInset = if (topDp < 4.dp) 8.dp else (topDp - 2.dp).coerceAtLeast(6.dp)

            CutoutIslandSpec(
                alignment = align,
                cutoutWidthDp = (rightDp - leftDp).coerceAtLeast(0.dp),
                cutoutHeightDp = heightDp,
                topInsetDp = resolvedTopInset,
                maxCompactWidthDp = (screenWidthDp * 0.46f).coerceAtMost(216.dp),
                centerOffsetDp = if (isCentered) with(density) { offsetPx.toDp() } else 0.dp,
                screenWidthDp = screenWidthDp,
                hasTopCutout = true,
                cutoutLeftDp = leftDp,
                cutoutRightDp = rightDp,
                cutoutTopDp = topDp,
                cutoutBottomDp = topDp + heightDp,
                statusBarTopDp = statusBarTopDp,
                statusBarVisible = statusBarVisible
            )
        }
    }
}
