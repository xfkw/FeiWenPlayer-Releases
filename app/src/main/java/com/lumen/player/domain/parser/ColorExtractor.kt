package com.lumen.player.domain.parser

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.lumen.player.domain.model.FluidPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ColorExtractor(
    private val context: Context,
    private val imageLoader: ImageLoader
) {
    private val cache = LruCache<String, FluidPalette>(80)

    suspend fun extract(artworkKey: String?, artworkModel: Any?): FluidPalette {
        return extractWithStatus(artworkKey, artworkModel).first
    }

    suspend fun extractWithStatus(artworkKey: String?, artworkModel: Any?): Pair<FluidPalette, Boolean> {
        if (artworkModel == null || artworkKey.isNullOrBlank()) {
            return FluidPalette.Default to false
        }
        cache.get(artworkKey)?.let { return it to true }

        return withContext(Dispatchers.IO) {
            try {
                val request = ImageRequest.Builder(context)
                    .data(artworkModel)
                    .size(160)
                    .allowHardware(false)
                    .build()
                val result = imageLoader.execute(request)
                val bitmap = (result as? SuccessResult)?.drawable
                    ?.let { (it as? BitmapDrawable)?.bitmap }
                if (bitmap != null) {
                    val extracted = extractFromBitmap(bitmap)
                    cache.put(artworkKey, extracted)
                    extracted to true
                } else {
                    FluidPalette.Default to false
                }
            } catch (_: Throwable) {
                FluidPalette.Default to false
            }
        }
    }

    private fun extractFromBitmap(bitmap: Bitmap): FluidPalette {
        val palette = Palette.from(bitmap).maximumColorCount(16).generate()
        val dominant = palette.getDarkVibrantColor(
            palette.getDominantColor(FluidPalette.Default.primary.toArgb())
        )
        val vibrant = palette.getVibrantColor(
            palette.getLightVibrantColor(FluidPalette.Default.accent.toArgb())
        )
        val muted = palette.getDarkMutedColor(
            palette.getMutedColor(FluidPalette.Default.secondary.toArgb())
        )

        val deepBase = ColorUtils.blendARGB(dominant, android.graphics.Color.BLACK, 0.72f)
        val primary = ensureMinimumLuminance(dominant, 0.16f)
        val accent = ensureMinimumLuminance(vibrant, 0.35f)
        val secondary = ensureMinimumLuminance(muted, 0.20f)

        return FluidPalette(
            primary = Color(primary),
            accent = Color(accent),
            secondary = Color(secondary),
            deepBase = Color(deepBase)
        )
    }

    private fun ensureMinimumLuminance(argb: Int, minLum: Float): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(argb, hsl)
        if (hsl[2] < minLum) hsl[2] = minLum
        if (hsl[2] > 0.72f) hsl[2] = 0.72f
        if (hsl[1] < 0.25f) hsl[1] = 0.32f
        return ColorUtils.HSLToColor(hsl)
    }
}
