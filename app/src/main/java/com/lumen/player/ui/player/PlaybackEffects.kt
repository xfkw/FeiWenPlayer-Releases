package com.lumen.player.ui.player

import android.Manifest
import android.content.pm.PackageManager
import android.media.audiofx.Visualizer
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.lumen.player.data.local.VinylRhythmStyle
import com.lumen.player.player.PlaybackSessionBridge
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.sin

/**
 * Unified icon-only control button with 300ms debounce, 1.0->1.15->1.0 spring feedback,
 * dynamic contentDescription, haptic confirmation, and non-stacking 2s Snackbar.
 */
@Composable
fun ControlButton(
    icon: ImageVector,
    active: Boolean,
    contentDescriptionText: String,
    snackbarHostState: SnackbarHostState,
    feedbackMessage: String?,
    activeTint: Color,
    inactiveTint: Color = Color.White.copy(alpha = 0.68f),
    hapticEnabled: Boolean = true,
    onClick: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var lastClickMs by remember { mutableLongStateOf(0L) }
    val scale = remember { Animatable(1f) }
    val tint by animateColorAsState(if (active) activeTint else inactiveTint, tween(160), label = "ctlTint")

    IconButton(
        onClick = {
            val now = System.currentTimeMillis()
            if (now - lastClickMs < 300L) return@IconButton
            lastClickMs = now
            if (hapticEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            scope.launch {
                scale.animateTo(1.15f, tween(60))
                scale.animateTo(1.0f, tween(60))
            }
            onClick()
            if (!feedbackMessage.isNullOrBlank()) {
                scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val job = launch {
                        snackbarHostState.showSnackbar(
                            message = feedbackMessage,
                            duration = SnackbarDuration.Indefinite
                        )
                    }
                    delay(2000L)
                    snackbarHostState.currentSnackbarData?.dismiss()
                    job.cancel()
                }
            }
        },
        modifier = Modifier
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .semantics { this.contentDescription = contentDescriptionText }
    ) {
        Icon(icon, contentDescription = null, tint = tint)
    }
}

@Composable
fun FavoriteHeartButton(
    isFavorite: Boolean,
    snackbarHostState: SnackbarHostState,
    hapticEnabled: Boolean,
    addedText: String,
    removedText: String,
    onToggle: () -> Unit
) {
    val burstAlpha = remember { Animatable(0f) }
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    Box(contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(44.dp)) {
            if (burstAlpha.value > 0.01f) {
                val r = size.minDimension * (0.35f + (1f - burstAlpha.value) * 0.45f)
                for (i in 0 until 6) {
                    val rad = Math.toRadians(i * 60.0)
                    drawCircle(
                        color = Color(0xFFFF4D6D).copy(alpha = burstAlpha.value * 0.85f),
                        radius = 2.8.dp.toPx(),
                        center = Offset(
                            center.x + (cos(rad) * r).toFloat(),
                            center.y + (sin(rad) * r).toFloat()
                        )
                    )
                }
            }
        }
        ControlButton(
            icon = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            active = isFavorite,
            activeTint = Color(0xFFFF4D6D),
            contentDescriptionText = if (isFavorite) addedText else removedText,
            snackbarHostState = snackbarHostState,
            feedbackMessage = if (!isFavorite) addedText else removedText,
            hapticEnabled = hapticEnabled,
            onClick = {
                if (!isFavorite) {
                    scope.launch {
                        scale.animateTo(1.3f, tween(90))
                        launch {
                            burstAlpha.snapTo(1f)
                            burstAlpha.animateTo(0f, tween(340))
                        }
                        scale.animateTo(1.0f, spring(dampingRatio = 0.55f))
                    }
                }
                onToggle()
            }
        )
    }
}

data class AudioRhythmSnapshot(
    val bass: Float = 0f,
    val mid: Float = 0f,
    val high: Float = 0f,
    val visualizerActive: Boolean = false
)

/**
 * Extracts normalized multi-band (bass / mid / high) energy from Media3 audio session via Visualizer
 * when RECORD_AUDIO is granted, and seamlessly falls back to a lively beat-envelope generator
 * when permission is absent or ROM blocks Visualizer so perimeter effects always stay responsive.
 */
@Composable
fun rememberAudioRhythm(
    isPlaying: Boolean,
    enabled: Boolean,
    reduceMotion: Boolean
): AudioRhythmSnapshot {
    val context = LocalContext.current
    val audioSessionId by PlaybackSessionBridge.audioSessionId.collectAsState()
    val hasPerm = remember {
        ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
    }
    var fftBass by remember { mutableFloatStateOf(0f) }
    var fftMid by remember { mutableFloatStateOf(0f) }
    var fftHigh by remember { mutableFloatStateOf(0f) }
    var vizActive by remember { mutableStateOf(false) }

    DisposableEffect(audioSessionId, isPlaying, enabled, reduceMotion, hasPerm) {
        var viz: Visualizer? = null
        if (enabled && !reduceMotion && isPlaying && hasPerm && audioSessionId > 0) {
            runCatching {
                val instance = Visualizer(audioSessionId)
                val range = Visualizer.getCaptureSizeRange()
                instance.captureSize = 1024.coerceIn(range[0], range[1])
                instance.setDataCaptureListener(
                    object : Visualizer.OnDataCaptureListener {
                        override fun onWaveFormDataCapture(v: Visualizer?, w: ByteArray?, sr: Int) = Unit
                        override fun onFftDataCapture(v: Visualizer?, fft: ByteArray?, samplingRate: Int) {
                            if (fft == null || fft.size < 32) return
                            fun bandEnergy(startBin: Int, endBin: Int): Float {
                                var sum = 0f
                                val s = startBin.coerceAtLeast(1)
                                val e = endBin.coerceAtMost(fft.size / 2 - 1)
                                if (e <= s) return 0f
                                for (k in s until e) {
                                    val re = fft[2 * k].toFloat()
                                    val im = if (2 * k + 1 < fft.size) fft[2 * k + 1].toFloat() else 0f
                                    sum += ln(1f + hypot(re, im)) / 4.2f
                                }
                                return (sum / (e - s).coerceAtLeast(1)).coerceIn(0f, 1f)
                            }
                            fftBass = bandEnergy(2, (fft.size / 14).coerceIn(5, 16))
                            fftMid = bandEnergy((fft.size / 14).coerceIn(5, 16), (fft.size / 5).coerceIn(18, 64))
                            fftHigh = bandEnergy((fft.size / 5).coerceIn(18, 64), (fft.size / 3).coerceIn(66, 128))
                        }
                    },
                    Visualizer.getMaxCaptureRate() / 2,
                    false,
                    true
                )
                instance.enabled = true
                viz = instance
                vizActive = true
            }.onFailure {
                vizActive = false
            }
        } else {
            vizActive = false
            fftBass = 0f
            fftMid = 0f
            fftHigh = 0f
        }
        onDispose {
            vizActive = false
            runCatching {
                viz?.enabled = false
                viz?.release()
            }
        }
    }

    var simBass by remember { mutableFloatStateOf(0f) }
    var simMid by remember { mutableFloatStateOf(0f) }
    var simHigh by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying, enabled, reduceMotion, vizActive) {
        if (!enabled || reduceMotion || !isPlaying || vizActive) {
            if (!isPlaying || !enabled || reduceMotion) {
                simBass = 0f
                simMid = 0f
                simHigh = 0f
            }
            return@LaunchedEffect
        }
        var simTime = 0f
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceAtMost(0.05f)
                    simTime += dt
                    val beatPos = (simTime * 118f / 60f) % 1f
                    val kick = exp(-beatPos * 6.5f)
                    val swell = 0.72f + 0.28f * sin(simTime * 1.9f)
                    simBass = (0.18f + 0.80f * kick * swell).coerceIn(0f, 1f)
                    simMid = (0.24f + 0.44f * abs(sin(simTime * 4.8f)) + 0.30f * kick).coerceIn(0f, 1f)
                    simHigh = (0.18f + 0.52f * abs(cos(simTime * 8.9f))).coerceIn(0f, 1f)
                }
                lastNs = ns
            }
        }
    }

    return if (vizActive) {
        AudioRhythmSnapshot(bass = fftBass, mid = fftMid, high = fftHigh, visualizerActive = true)
    } else {
        AudioRhythmSnapshot(bass = simBass, mid = simMid, high = simHigh, visualizerActive = false)
    }
}

private data class RhythmRipple(var radiusOffsetPx: Float, var alpha: Float)
private data class RhythmStardust(
    var x: Float,
    var y: Float,
    var vx: Float,
    var vy: Float,
    var sizePx: Float,
    var alpha: Float,
    val color: Color
)

/**
 * Outer rhythm visualization anchored around the vinyl disc center with 4 selectable styles.
 */
@Composable
fun VinylOuterRhythmHalo(
    rhythm: AudioRhythmSnapshot,
    rhythmStyle: VinylRhythmStyle,
    isPlaying: Boolean,
    isVeteranTrack: Boolean,
    baseColor: Color,
    veteranColor: Color,
    reduceMotion: Boolean,
    vinylDiameterDp: Dp,
    modifier: Modifier = Modifier
) {
    var smoothedBass by remember { mutableFloatStateOf(0f) }
    var smoothedMid by remember { mutableFloatStateOf(0f) }
    var smoothedHigh by remember { mutableFloatStateOf(0f) }
    var animTime by remember { mutableFloatStateOf(0f) }
    var prevBassForBeat by remember { mutableFloatStateOf(0f) }
    var lastBeatTime by remember { mutableFloatStateOf(-10f) }

    val ripples = remember { mutableListOf<RhythmRipple>() }
    val stardust = remember { mutableListOf<RhythmStardust>() }

    LaunchedEffect(isPlaying, reduceMotion, rhythmStyle) {
        if (reduceMotion) return@LaunchedEffect
        var lastNs = 0L
        while (true) {
            withFrameNanos { ns ->
                if (lastNs != 0L) {
                    val dt = ((ns - lastNs) / 1_000_000_000f).coerceAtMost(0.05f)
                    if (isPlaying) animTime += dt

                    val targetBass = if (isPlaying) rhythm.bass else 0f
                    val targetMid = if (isPlaying) rhythm.mid else 0f
                    val targetHigh = if (isPlaying) rhythm.high else 0f

                    val attack = 0.42f
                    val decay = 1f - exp(-dt * 7.5f)
                    smoothedBass += (targetBass - smoothedBass) * if (targetBass > smoothedBass) attack else decay
                    smoothedMid += (targetMid - smoothedMid) * if (targetMid > smoothedMid) attack else decay
                    smoothedHigh += (targetHigh - smoothedHigh) * if (targetHigh > smoothedHigh) attack else decay

                    // Beat peak detection for ripples & stardust
                    val isPeak = isPlaying &&
                        targetBass > 0.56f &&
                        (targetBass - prevBassForBeat) > 0.14f &&
                        (animTime - lastBeatTime) > 0.34f
                    if (isPeak) {
                        lastBeatTime = animTime
                        if (rhythmStyle == VinylRhythmStyle.PULSE_AURA) {
                            ripples.add(RhythmRipple(radiusOffsetPx = 12f, alpha = 0.85f))
                        } else if (rhythmStyle == VinylRhythmStyle.BEAT_STARDUST) {
                            repeat(14) { idx ->
                                val ang = (2f * PI.toFloat() * idx / 14f) + (kotlin.random.Random.nextFloat() - 0.5f) * 0.25f
                                val spd = 90f + kotlin.random.Random.nextFloat() * 110f
                                stardust.add(
                                    RhythmStardust(
                                        x = cos(ang),
                                        y = sin(ang),
                                        vx = cos(ang) * spd,
                                        vy = sin(ang) * spd,
                                        sizePx = 4f + kotlin.random.Random.nextFloat() * 5f,
                                        alpha = 0.95f,
                                        color = if (idx % 2 == 0) baseColor else Color(0xFFFFD166)
                                    )
                                )
                            }
                        }
                    }
                    prevBassForBeat = targetBass

                    for (i in ripples.indices.reversed()) {
                        val rp = ripples[i]
                        rp.radiusOffsetPx += dt * (95f + smoothedBass * 55f)
                        rp.alpha -= dt * 1.15f
                        if (rp.alpha <= 0f) ripples.removeAt(i)
                    }
                    for (i in stardust.indices.reversed()) {
                        val p = stardust[i]
                        p.x += p.vx * dt
                        p.y += p.vy * dt
                        p.vx *= 0.95f
                        p.vy *= 0.95f
                        p.alpha -= dt * 1.15f
                        if (p.alpha <= 0f) stardust.removeAt(i)
                    }
                }
                lastNs = ns
            }
        }
    }

    Canvas(modifier = modifier) {
        val innerR = vinylDiameterDp.toPx() / 2f

        if (isVeteranTrack) {
            drawCircle(
                color = veteranColor.copy(alpha = 0.36f),
                radius = innerR + 7.dp.toPx(),
                style = Stroke(width = 2.4.dp.toPx())
            )
        }

        if (reduceMotion) {
            drawCircle(
                color = baseColor.copy(alpha = 0.26f),
                radius = innerR + 12.dp.toPx(),
                style = Stroke(width = 2.dp.toPx())
            )
            return@Canvas
        }

        val secondaryColor = Color(0xFFFF6B9D)

        when (rhythmStyle) {
            VinylRhythmStyle.PULSE_AURA -> {
                val expand = smoothedBass * 18.dp.toPx()
                val glowRadius = innerR + 30.dp.toPx() + expand
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.Transparent,
                            baseColor.copy(alpha = (0.24f + smoothedBass * 0.42f).coerceAtMost(0.70f)),
                            secondaryColor.copy(alpha = (0.12f + smoothedBass * 0.22f).coerceAtMost(0.40f)),
                            Color.Transparent
                        ),
                        center = center,
                        radius = glowRadius
                    ),
                    radius = glowRadius
                )
                drawCircle(
                    color = baseColor.copy(alpha = (0.42f + smoothedBass * 0.50f).coerceAtMost(0.95f)),
                    radius = innerR + 8.dp.toPx() + expand * 0.48f,
                    style = Stroke(width = (3.dp + (smoothedBass * 4f).dp).toPx())
                )
                ripples.forEach { rp ->
                    drawCircle(
                        color = baseColor.copy(alpha = rp.alpha * 0.72f),
                        radius = innerR + 6.dp.toPx() + rp.radiusOffsetPx,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }

            VinylRhythmStyle.RADIAL_BARS -> {
                val bars = 64
                val barStartR = innerR + 8.dp.toPx()
                val maxBarLen = 30.dp.toPx()
                val barStroke = 2.8.dp.toPx()
                for (i in 0 until bars) {
                    val ang = (i.toFloat() / bars) * 2f * PI.toFloat() - PI.toFloat() / 2f + animTime * 0.28f
                    val wave1 = 0.5f + 0.5f * sin(i * 0.45f + animTime * 7.5f)
                    val wave2 = 0.5f + 0.5f * cos(i * 0.80f - animTime * 10.5f)
                    val amp = (0.12f + 0.54f * smoothedBass * wave1 + 0.34f * smoothedMid * wave2).coerceIn(0.08f, 1.15f)
                    val len = 4.dp.toPx() + amp * maxBarLen
                    val cosA = cos(ang)
                    val sinA = sin(ang)
                    val start = Offset(center.x + cosA * barStartR, center.y + sinA * barStartR)
                    val end = Offset(center.x + cosA * (barStartR + len), center.y + sinA * (barStartR + len))
                    drawLine(
                        brush = Brush.linearGradient(
                            colors = listOf(baseColor.copy(alpha = 0.92f), secondaryColor.copy(alpha = 0.88f)),
                            start = start,
                            end = end
                        ),
                        start = start,
                        end = end,
                        strokeWidth = barStroke,
                        cap = StrokeCap.Round
                    )
                }
            }

            VinylRhythmStyle.LIQUID_RIBBON -> {
                val pts = 110
                val layers = listOf(
                    Triple(innerR + 14.dp.toPx(), 6, 3.2f),
                    Triple(innerR + 19.dp.toPx(), 4, -2.5f)
                )
                layers.forEachIndexed { idx, (baseR, freq, spd) ->
                    val path = Path()
                    val strokeColor = if (idx == 0) baseColor else secondaryColor
                    for (i in 0..pts) {
                        val a = (i.toFloat() / pts) * 2f * PI.toFloat()
                        val offset = sin(a * freq + animTime * spd) * (3.5.dp.toPx() + smoothedBass * 13.dp.toPx()) +
                            cos(a * (freq + 3) - animTime * 4.2f) * (2.dp.toPx() + smoothedMid * 6.dp.toPx())
                        val r = baseR + smoothedBass * 7.dp.toPx() + offset
                        val x = center.x + cos(a) * r
                        val y = center.y + sin(a) * r
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    path.close()
                    drawPath(path, color = strokeColor.copy(alpha = 0.10f + smoothedBass * 0.12f))
                    drawPath(
                        path = path,
                        color = strokeColor.copy(alpha = (0.55f + smoothedBass * 0.38f).coerceAtMost(0.95f)),
                        style = Stroke(width = 2.4.dp.toPx())
                    )
                }
            }

            VinylRhythmStyle.BEAT_STARDUST -> {
                val ringR = innerR + 9.dp.toPx() + smoothedBass * 8.dp.toPx()
                drawCircle(
                    color = baseColor.copy(alpha = (0.45f + smoothedBass * 0.50f).coerceAtMost(0.95f)),
                    radius = ringR,
                    style = Stroke(width = (2.4f + smoothedBass * 2.5f).dp.toPx())
                )
                stardust.forEach { p ->
                    val px = center.x + p.x * (innerR + 10.dp.toPx())
                    val py = center.y + p.y * (innerR + 10.dp.toPx())
                    drawCircle(
                        color = p.color.copy(alpha = p.alpha.coerceIn(0f, 1f)),
                        radius = p.sizePx,
                        center = Offset(px, py)
                    )
                }
            }
        }
    }
}

/**
 * State machine separating single-tap pause/resume from 5-tap LOVE easter egg without toggle jitter.
 */
class VinylInteractionController(
    private val tapWindowMs: Long = 300L,
    private val cooldownMs: Long = 30_000L
) {
    private var count = 0
    private var lastTapMs = 0L
    private var lastTriggerMs = 0L

    fun onDiscTap(
        nowMs: Long = System.currentTimeMillis(),
        loveEggEnabled: Boolean,
        isCurrentlyPlaying: Boolean,
        onTogglePlayPause: () -> Unit,
        onResumePlaying: () -> Unit,
        onTriggerFeiYueLove: () -> Unit
    ) {
        if (nowMs - lastTapMs > tapWindowMs) count = 0
        lastTapMs = nowMs
        count += 1

        when {
            count == 1 -> onTogglePlayPause()
            count >= 5 -> {
                count = 0
                if (loveEggEnabled && nowMs - lastTriggerMs >= cooldownMs) {
                    lastTriggerMs = nowMs
                    if (!isCurrentlyPlaying) onResumePlaying()
                    onTriggerFeiYueLove()
                }
            }
        }
    }
}

@Composable
fun FeiYueXunMinWordBanner(
    visible: Boolean,
    text: String = "飞月寻敏",
    charIntervalMs: Long = 100L,
    glowColor: Color = Color(0xFFFFB4C8),
    modifier: Modifier = Modifier
) {
    var exiting by remember(visible) { mutableStateOf(false) }

    LaunchedEffect(visible) {
        if (!visible) return@LaunchedEffect
        exiting = false
        delay(1800L)
        exiting = true
    }

    val exitAlpha by animateFloatAsState(
        targetValue = if (visible && !exiting) 1f else 0f,
        animationSpec = tween(400, easing = FastOutSlowInEasing),
        label = "bannerExitAlpha"
    )
    val exitOffsetY by animateDpAsState(
        targetValue = if (exiting) (-14).dp else 0.dp,
        animationSpec = tween(400, easing = FastOutSlowInEasing),
        label = "bannerExitY"
    )

    if (!visible && exitAlpha <= 0.01f) return

    Row(
        modifier = modifier
            .offset(y = exitOffsetY)
            .graphicsLayer { alpha = exitAlpha },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        text.forEachIndexed { index, ch ->
            var charShown by remember(visible, text) { mutableStateOf(false) }
            LaunchedEffect(visible, text) {
                if (!visible) return@LaunchedEffect
                delay(index * charIntervalMs)
                charShown = true
            }
            val cAlpha by animateFloatAsState(
                targetValue = if (charShown) 1f else 0f,
                animationSpec = tween(260),
                label = "cAlpha$index"
            )
            val cOffsetY by animateDpAsState(
                targetValue = if (charShown) 0.dp else 8.dp,
                animationSpec = tween(260),
                label = "cY$index"
            )
            val cScale by animateFloatAsState(
                targetValue = if (charShown) 1f else 0.9f,
                animationSpec = spring(dampingRatio = 0.68f, stiffness = 420f),
                label = "cScale$index"
            )

            Text(
                text = ch.toString(),
                color = Color.White,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(
                    shadow = Shadow(
                        color = glowColor.copy(alpha = 0.9f),
                        offset = Offset.Zero,
                        blurRadius = 22f
                    )
                ),
                modifier = Modifier
                    .offset(y = cOffsetY)
                    .graphicsLayer {
                        alpha = cAlpha
                        scaleX = cScale
                        scaleY = cScale
                    }
            )
        }
    }
}

private data class LoveStarParticle(
    val angleRad: Float,
    val speedFactor: Float,
    val sizeDp: Float,
    val liftFactor: Float,
    val initRot: Float,
    val rotSpeed: Float,
    val hueColor: Color
)

@Composable
fun LoveFullScreenOverlay(
    triggerNonce: Long,
    discCenter: Offset,
    discRadiusPx: Float,
    reduceMotion: Boolean,
    maxParticles: Int = 60,
    glowColor: Color = Color(0xFFFF7AA2),
    whisperText: String = "被你发现啦。",
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (triggerNonce <= 0L) return
    val density = LocalDensity.current
    val particleCount = if (reduceMotion) (maxParticles / 2).coerceAtMost(24) else maxParticles.coerceAtMost(60)
    var elapsedMs by remember(triggerNonce) { mutableLongStateOf(0L) }

    val particles = remember(triggerNonce, particleCount) {
        val rng = java.util.Random(triggerNonce)
        List(particleCount) { i ->
            val baseAngle = (i.toFloat() / particleCount) * 2f * Math.PI.toFloat()
            LoveStarParticle(
                angleRad = baseAngle + (rng.nextFloat() - 0.5f) * 0.30f,
                speedFactor = 0.70f + rng.nextFloat() * 0.85f,
                sizeDp = 8f + rng.nextFloat() * 12f,
                liftFactor = 0.35f + rng.nextFloat() * 0.85f,
                initRot = rng.nextFloat() * 2f * Math.PI.toFloat(),
                rotSpeed = (rng.nextFloat() - 0.5f) * 9f,
                hueColor = when (i % 3) {
                    0 -> Color(0xFFFFE599)
                    1 -> Color(0xFFFFFFFF)
                    else -> Color(0xFFFFB3D1)
                }
            )
        }
    }

    LaunchedEffect(triggerNonce) {
        val startNs = System.nanoTime()
        while (elapsedMs < 4000L) {
            withFrameNanos { ns ->
                elapsedMs = (ns - startNs) / 1_000_000L
            }
        }
        onFinished()
    }

    val vignetteAlpha = when {
        elapsedMs < 1800L -> 0f
        elapsedMs < 2600L -> ((elapsedMs - 1800L) / 800f) * 0.36f
        elapsedMs < 3200L -> 0.36f
        else -> (1f - (elapsedMs - 3200L) / 800f).coerceIn(0f, 1f) * 0.36f
    }
    val vignetteScale = ((elapsedMs - 1800L).coerceAtLeast(0L) / 800f).coerceIn(0.15f, 1f)
    val loveTextAlpha = when {
        elapsedMs < 2200L -> 0f
        elapsedMs < 2650L -> (elapsedMs - 2200L) / 450f
        elapsedMs < 3200L -> 1f
        else -> (1f - (elapsedMs - 3200L) / 800f).coerceIn(0f, 1f)
    }

    Box(modifier = modifier.fillMaxSize()) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (vignetteAlpha > 0.005f) {
                val maxR = hypot(size.width, size.height) * vignetteScale
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, glowColor.copy(alpha = vignetteAlpha), glowColor.copy(alpha = vignetteAlpha * 0.4f)),
                        center = discCenter,
                        radius = maxR.coerceAtLeast(1f)
                    ),
                    center = discCenter,
                    radius = maxR
                )
            }

            if (elapsedMs >= 2150L) {
                val p = ((elapsedMs - 2150L) / 1850f).coerceIn(0f, 1f)
                val eased = 1f - (1f - p) * (1f - p) * (1f - p)
                val fadeOut = if (p > 0.6f) (1f - (p - 0.6f) / 0.4f).coerceIn(0f, 1f) else 1f
                val maxFlyPx = size.minDimension * 0.56f

                particles.forEach { pt ->
                    val r = discRadiusPx * 0.88f + eased * maxFlyPx * pt.speedFactor
                    val cx = discCenter.x + cos(pt.angleRad) * r
                    val cy = discCenter.y + sin(pt.angleRad) * r - eased * 72.dp.toPx() * pt.liftFactor +
                        (p * p * 48.dp.toPx())
                    val outerR = with(density) { pt.sizeDp.dp.toPx() }
                    val innerR = outerR * 0.44f
                    val rot = pt.initRot + pt.rotSpeed * p
                    val starPath = Path().apply {
                        for (v in 0 until 10) {
                            val rad = if (v % 2 == 0) outerR else innerR
                            val a = rot + (v * Math.PI.toFloat() / 5f) - Math.PI.toFloat() / 2f
                            val vx = cx + cos(a) * rad
                            val vy = cy + sin(a) * rad
                            if (v == 0) moveTo(vx, vy) else lineTo(vx, vy)
                        }
                        close()
                    }
                    // 透明小五角星：柔和半透明填充 + 清晰星芒描边
                    drawPath(starPath, color = Color.White.copy(alpha = fadeOut * 0.22f))
                    drawPath(
                        path = starPath,
                        color = pt.hueColor.copy(alpha = fadeOut * 0.90f),
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }
            }
        }

        FeiYueXunMinWordBanner(
            visible = elapsedMs in 0L..2250L,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (-168).dp)
        )

        if (loveTextAlpha > 0.01f) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = 186.dp)
                    .graphicsLayer { alpha = loveTextAlpha },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "LOVE",
                    color = Color.White,
                    fontSize = 38.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 6.sp,
                    style = TextStyle(
                        shadow = Shadow(color = glowColor.copy(alpha = 0.95f), offset = Offset.Zero, blurRadius = 28f)
                    )
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = whisperText,
                    color = Color.White.copy(alpha = 0.86f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

fun resolveCompanionWhisper(
    mediaId: String,
    playCount: Int,
    announcedKeys: Set<String>
): Pair<String, String?>? {
    val milestoneMap = mapOf(
        1 to "第一次听这首歌，我记住你了。",
        3 to "又来了，看来这首对你有点特别。",
        5 to "第五次相遇，旋律已经开始熟悉。",
        10 to "第十次了。有些歌，是会被听出感情的。",
        20 to "第二十次。你按下播放的样子，我都快熟悉了。",
        50 to "五十次。这首歌大概已经住进你的日常里了。",
        100 to "一百次。谢谢你，一直没把它关掉。"
    )

    milestoneMap[playCount]?.let { line ->
        val key = "${mediaId}_m_$playCount"
        if (key !in announcedKeys) return line to key
    }

    if (playCount > 10 && playCount % 10 == 0) {
        val key = "${mediaId}_v_$playCount"
        if (key !in announcedKeys) return "又是你，第 $playCount 次了。" to key
    }

    // 8% chance random whisper when no milestone triggered
    if (playCount > 0 && kotlin.random.Random.nextFloat() < 0.08f) {
        val eggs = listOf(
            "嘘——这次是悄悄话。",
            "你发现了吗？我一直在。",
            "这首歌的某个音符，其实是留给你的。"
        )
        return eggs.random() to null
    }
    return null
}
