package com.lumen.player.ui.theme

import android.graphics.RuntimeShader
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import com.lumen.player.domain.model.FluidPalette
import kotlin.math.cos
import kotlin.math.sin

private const val FLUID_AGSL_SHADER = """
uniform float2 uResolution;
uniform float uTime;
uniform float3 uColor1;
uniform float3 uColor2;
uniform float3 uColor3;
uniform float3 uDeep;

float hash(float2 p) {
    p = fract(p * float2(123.34, 456.21));
    p += dot(p, p + 45.32);
    return fract(p.x * p.y);
}

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / max(uResolution, float2(1.0, 1.0));
    float2 aspect = float2(uResolution.x / max(uResolution.y, 1.0), 1.0);
    float2 p = uv * aspect;

    float2 c1 = float2(0.32 + 0.16 * sin(uTime * 0.42), 0.28 + 0.14 * cos(uTime * 0.31)) * aspect;
    float2 c2 = float2(0.74 + 0.15 * cos(uTime * 0.36), 0.42 + 0.16 * sin(uTime * 0.47)) * aspect;
    float2 c3 = float2(0.48 + 0.18 * sin(uTime * 0.27 + 1.4), 0.78 + 0.12 * cos(uTime * 0.33)) * aspect;

    float w1 = exp(-3.4 * dot(p - c1, p - c1));
    float w2 = exp(-3.8 * dot(p - c2, p - c2));
    float w3 = exp(-3.2 * dot(p - c3, p - c3));

    float3 col = uDeep;
    col = mix(col, uColor1, clamp(w1 * 0.85, 0.0, 1.0));
    col = mix(col, uColor2, clamp(w2 * 0.68, 0.0, 1.0));
    col = mix(col, uColor3, clamp(w3 * 0.62, 0.0, 1.0));

    // Subtle film grain to prevent dark color banding
    float grain = (hash(fragCoord + fract(uTime) * 100.0) - 0.5) * 0.022;
    col = clamp(col + grain, 0.0, 1.0);
    return half4(col, 1.0);
}
"""

@Composable
fun FluidShaderBackground(
    palette: FluidPalette,
    isPlaying: Boolean,
    modifier: Modifier = Modifier
) {
    val primary by animateColorAsState(palette.primary, tween(850), label = "c1")
    val accent by animateColorAsState(palette.accent, tween(850), label = "c2")
    val secondary by animateColorAsState(palette.secondary, tween(850), label = "c3")
    val deep by animateColorAsState(palette.deepBase, tween(850), label = "deep")

    var animTime by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isPlaying) {
        var lastNs = 0L
        while (true) {
            withFrameNanos { frameNs ->
                if (lastNs != 0L) {
                    val dt = ((frameNs - lastNs) / 1_000_000_000f).coerceAtMost(0.05f)
                    val speed = if (isPlaying) 0.55f else 0.14f
                    animTime += dt * speed
                }
                lastNs = frameNs
            }
        }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = remember { RuntimeShader(FLUID_AGSL_SHADER) }
        val brush = remember(shader) { ShaderBrush(shader) }

        Canvas(modifier = modifier.fillMaxSize()) {
            shader.setFloatUniform("uResolution", size.width, size.height)
            shader.setFloatUniform("uTime", animTime)
            shader.setFloatUniform("uColor1", primary.red, primary.green, primary.blue)
            shader.setFloatUniform("uColor2", accent.red, accent.green, accent.blue)
            shader.setFloatUniform("uColor3", secondary.red, secondary.green, secondary.blue)
            shader.setFloatUniform("uDeep", deep.red, deep.green, deep.blue)
            drawRect(brush = brush)
        }
    } else {
        // Fallback fluid radial orbs for Android 10–12
        Canvas(modifier = modifier.fillMaxSize()) {
            drawRect(color = deep)

            val c1 = Offset(
                size.width * (0.32f + 0.14f * sin(animTime * 0.42f)),
                size.height * (0.28f + 0.12f * cos(animTime * 0.31f))
            )
            val c2 = Offset(
                size.width * (0.72f + 0.14f * cos(animTime * 0.36f)),
                size.height * (0.42f + 0.14f * sin(animTime * 0.47f))
            )
            val c3 = Offset(
                size.width * (0.48f + 0.16f * sin(animTime * 0.27f + 1.4f)),
                size.height * (0.76f + 0.10f * cos(animTime * 0.33f))
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primary.copy(alpha = 0.72f), Color.Transparent),
                    center = c1,
                    radius = size.maxDimension * 0.65f
                ),
                center = c1,
                radius = size.maxDimension * 0.65f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.52f), Color.Transparent),
                    center = c2,
                    radius = size.maxDimension * 0.58f
                ),
                center = c2,
                radius = size.maxDimension * 0.58f
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(secondary.copy(alpha = 0.55f), Color.Transparent),
                    center = c3,
                    radius = size.maxDimension * 0.62f
                ),
                center = c3,
                radius = size.maxDimension * 0.62f
            )
        }
    }
}
