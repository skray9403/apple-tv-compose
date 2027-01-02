package com.appletv.clone.ui.theme

import android.content.Context
import android.graphics.drawable.BitmapDrawable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * Zero-dependency ambient backdrop color extractor for Apple TV-style hero & synopsis scrims.
 * Samples a tiny 24x24 software bitmap via Coil on Dispatchers.Default and clamps HSL
 * into dark cinematic bounds (S: 0.22..0.55, L: 0.08..0.20) to guarantee >= 7:1 white text contrast.
 */
object AmbientColorExtractor {
    private val cache = ConcurrentHashMap<String, Color>()

    suspend fun extractAmbientColor(
        context: Context,
        imageUrl: String?,
        fallback: Color
    ): Color {
        val url = imageUrl?.trim()?.takeIf { it.isNotBlank() } ?: return fallback
        cache[url]?.let { return it }

        val extracted = withContext(Dispatchers.Default) {
            runCatching {
                val loader = ImageLoader(context)
                val req = ImageRequest.Builder(context)
                    .data(url)
                    .size(24, 24)
                    .allowHardware(false)
                    .build()
                val res = loader.execute(req) as? SuccessResult ?: return@runCatching null
                val bmp = (res.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching null

                var rSum = 0L
                var gSum = 0L
                var bSum = 0L
                var weightSum = 0L

                val w = bmp.width
                val h = bmp.height
                val hsl = FloatArray(3)
                for (y in 0 until h) {
                    for (x in 0 until w) {
                        val px = bmp.getPixel(x, y)
                        val a = (px ushr 24) and 0xFF
                        if (a < 180) continue
                        val r = (px ushr 16) and 0xFF
                        val g = (px ushr 8) and 0xFF
                        val b = px and 0xFF
                        ColorUtils.RGBToHSL(r, g, b, hsl)
                        // Skip near-pure-black or near-pure-white pixels; weight richer hues higher
                        if (hsl[2] < 0.06f || hsl[2] > 0.92f) continue
                        val weight = (1L + (hsl[1] * 4f).toLong())
                        rSum += r * weight
                        gSum += g * weight
                        bSum += b * weight
                        weightSum += weight
                    }
                }
                if (weightSum == 0L) return@runCatching null

                val avgR = (rSum / weightSum).toInt().coerceIn(0, 255)
                val avgG = (gSum / weightSum).toInt().coerceIn(0, 255)
                val avgB = (bSum / weightSum).toInt().coerceIn(0, 255)
                ColorUtils.RGBToHSL(avgR, avgG, avgB, hsl)
                hsl[1] = hsl[1].coerceIn(0.22f, 0.55f)
                hsl[2] = hsl[2].coerceIn(0.08f, 0.20f)
                Color(ColorUtils.HSLToColor(hsl))
            }.getOrNull()
        }

        val finalColor = extracted ?: clampFallback(fallback)
        cache[url] = finalColor
        return finalColor
    }

    private fun clampFallback(fallback: Color): Color {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(fallback.toArgb(), hsl)
        hsl[1] = hsl[1].coerceIn(0.18f, 0.50f)
        hsl[2] = hsl[2].coerceIn(0.08f, 0.18f)
        return Color(ColorUtils.HSLToColor(hsl))
    }
}
