package com.lumen.player.ui.island

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.dp

/**
 * 自适应顶部标题栏。
 *
 * - 居中挖孔、且挖孔左右两侧都有足够空间时：标题与按钮分列挖孔两侧，
 *   垂直方向与挖孔处于同一水平带（与挖孔横向对齐），内容从屏幕顶缘开始。
 * - 侧边挖孔、宽药丸/系统灵动岛、无挖孔、窄屏、横屏等：自动退化为
 *   「紧贴挖孔/状态栏下方」的常规标题行，保证任何机型都不被遮挡。
 */
@Composable
fun AdaptiveTopHeader(
    spec: CutoutIslandSpec,
    leading: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
    needsWideTrailing: Boolean = true,
    modifier: Modifier = Modifier
) {
    // 仅当状态栏隐藏时才把标题分列挖孔两侧；状态栏显示时，状态栏图标占据挖孔两侧，
    // 标题必须退到状态栏下方，避免与时间/信号/电量重叠。
    val canAlign = !spec.statusBarVisible &&
        spec.hasTopCutout &&
        spec.alignment == CutoutAlignment.CENTERED &&
        spec.leftAvailableDp >= 100.dp &&
        (!needsWideTrailing || spec.rightAvailableDp >= 132.dp)

    if (canAlign) {
        CutoutAlignedHeaderRow(
            spec = spec,
            leading = leading,
            trailing = trailing,
            modifier = modifier
        )
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(top = spec.headerTotalTopDp)
                .height(44.dp)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            leading()
            trailing()
        }
    }
}

@Composable
private fun CutoutAlignedHeaderRow(
    spec: CutoutIslandSpec,
    leading: @Composable () -> Unit,
    trailing: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    Layout(
        modifier = modifier
            .fillMaxWidth()
            .height(spec.headerTotalTopDp),
        content = {
            Row(verticalAlignment = Alignment.CenterVertically) { leading() }
            Row(verticalAlignment = Alignment.CenterVertically) { trailing() }
        }
    ) { measurables, constraints ->
        val totalHeightPx = spec.headerTotalTopDp.roundToPx()
        val bandTopPx = spec.headerBandTopDp.roundToPx()
        val bandHeightPx = spec.headerBandHeightDp.roundToPx()
        val sidePaddingPx = 16.dp.roundToPx()
        val leftWidthPx = spec.leftAvailableDp.roundToPx().coerceAtLeast(1)
        val rightWidthPx = spec.rightAvailableDp.roundToPx().coerceAtLeast(1)

        val leadingPlaceable = measurables[0].measure(
            constraints.copy(minWidth = 0, maxWidth = leftWidthPx)
        )
        val trailingPlaceable = measurables[1].measure(
            constraints.copy(minWidth = 0, maxWidth = rightWidthPx)
        )

        layout(constraints.maxWidth, totalHeightPx) {
            val leadingY = bandTopPx + ((bandHeightPx - leadingPlaceable.height) / 2).coerceAtLeast(0)
            leadingPlaceable.placeRelative(sidePaddingPx, leadingY)

            val trailingY = bandTopPx + ((bandHeightPx - trailingPlaceable.height) / 2).coerceAtLeast(0)
            trailingPlaceable.placeRelative(
                constraints.maxWidth - sidePaddingPx - trailingPlaceable.width,
                trailingY
            )
        }
    }
}
