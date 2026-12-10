package com.lumen.player.ui.player

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumen.player.domain.model.LyricsDocument
import com.lumen.player.domain.model.LyricsLine
import kotlinx.coroutines.delay
import kotlin.math.abs
import com.lumen.player.ui.i18n.t
import com.lumen.player.ui.theme.LocalLumenTokens

@Composable
fun SyncedLyricsView(
    lyricsDoc: LyricsDocument?,
    activeIndex: Int,
    positionMs: Long,
    isLoading: Boolean,
    showTranslation: Boolean,
    fontScale: Float,
    accentColor: Color,
    onLineClick: (Long) -> Unit,
    onOpenManualSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (isLoading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                text = t("正在同步在线歌词..."),
                color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.68f),
                fontSize = 15.sp
            )
        }
        return
    }

    if (lyricsDoc == null || lyricsDoc.lines.isEmpty()) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = t("暂无匹配歌词"),
                color = LocalLumenTokens.current.textPrimary.copy(alpha = 0.84f),
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = t("点击手动搜索多源歌词（LRCLIB / 网易云）"),
                color = accentColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.clickable(onClick = onOpenManualSearch)
            )
        }
        return
    }

    val listState = rememberLazyListState()
    var lastManualScrollTime by remember { mutableLongStateOf(0L) }

    LaunchedEffect(listState.isScrollInProgress) {
        if (listState.isScrollInProgress) {
            lastManualScrollTime = System.currentTimeMillis()
        }
    }

    LaunchedEffect(activeIndex, lyricsDoc.mediaId) {
        if (activeIndex < 0 || activeIndex >= lyricsDoc.lines.size) return@LaunchedEffect
        val sinceScroll = System.currentTimeMillis() - lastManualScrollTime
        if (lastManualScrollTime > 0L && sinceScroll < 3000L) {
            delay(3000L - sinceScroll)
        }
        if (!listState.isScrollInProgress) {
            listState.animateScrollToItem(
                index = activeIndex,
                scrollOffset = -220
            )
        }
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(top = 110.dp, bottom = 140.dp, start = 26.dp, end = 26.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = modifier.fillMaxSize()
    ) {
        itemsIndexed(
            items = lyricsDoc.lines,
            key = { idx, line -> "${idx}_${line.startTimeMs}" }
        ) { idx, line ->
            val distance = if (activeIndex >= 0) abs(idx - activeIndex) else 0
            val isActive = idx == activeIndex || !lyricsDoc.isSynced

            val scale by animateFloatAsState(
                targetValue = if (isActive && lyricsDoc.isSynced) 1.04f else 0.96f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
                label = "lyricScale"
            )
            val targetAlpha = when {
                !lyricsDoc.isSynced -> 0.88f
                isActive -> 1.0f
                distance == 1 -> 0.56f
                distance == 2 -> 0.36f
                else -> 0.22f
            }
            val alpha by animateFloatAsState(
                targetValue = targetAlpha,
                animationSpec = tween(320),
                label = "lyricAlpha"
            )
            val blurRadius by animateDpAsState(
                targetValue = when {
                    !lyricsDoc.isSynced || isActive -> 0.dp
                    distance == 1 -> 0.8.dp
                    distance == 2 -> 1.8.dp
                    else -> 2.8.dp
                },
                animationSpec = tween(320),
                label = "lyricBlur"
            )

            LyricRowItem(
                line = line,
                isActive = isActive && lyricsDoc.isSynced,
                adjustedPosMs = positionMs - lyricsDoc.offsetMs,
                showTranslation = showTranslation,
                fontScale = fontScale,
                scale = scale,
                alpha = alpha,
                blurDp = blurRadius,
                onClick = {
                    if (lyricsDoc.isSynced) {
                        onLineClick((line.startTimeMs + lyricsDoc.offsetMs).coerceAtLeast(0L))
                    }
                }
            )
        }
    }
}

@Composable
private fun LyricRowItem(
    line: LyricsLine,
    isActive: Boolean,
    adjustedPosMs: Long,
    showTranslation: Boolean,
    fontScale: Float,
    scale: Float,
    alpha: Float,
    blurDp: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    val baseColor by animateColorAsState(
        targetValue = if (isActive) LocalLumenTokens.current.textPrimary else LocalLumenTokens.current.textPrimary.copy(alpha = 0.82f),
        animationSpec = tween(250),
        label = "lyricColor"
    )

    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurDp > 0.dp) {
        Modifier.blur(blurDp)
    } else {
        Modifier
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(blurModifier)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0.5f)
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        val mainSize = (23f * fontScale).sp
        val lineHeight = (31f * fontScale).sp

        if (isActive && line.wordTokens.isNotEmpty()) {
            val annotated = buildAnnotatedString {
                line.wordTokens.forEach { token ->
                    val reached = adjustedPosMs >= token.startTimeMs
                    withStyle(
                        SpanStyle(
                            color = if (reached) LocalLumenTokens.current.textPrimary else LocalLumenTokens.current.textPrimary.copy(alpha = 0.45f)
                        )
                    ) {
                        append(token.text)
                    }
                }
            }
            Text(
                text = annotated,
                fontSize = mainSize,
                lineHeight = lineHeight,
                fontWeight = FontWeight.Bold
            )
        } else {
            Text(
                text = line.text,
                color = baseColor,
                fontSize = mainSize,
                lineHeight = lineHeight,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold
            )
        }

        if (showTranslation && !line.translation.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = line.translation,
                color = LocalLumenTokens.current.textPrimary.copy(alpha = if (isActive) 0.82f else 0.65f),
                fontSize = (14.5f * fontScale).sp,
                lineHeight = (20f * fontScale).sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
