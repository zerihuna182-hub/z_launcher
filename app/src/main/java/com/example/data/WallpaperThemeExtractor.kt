package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import com.example.model.WallpaperItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

data class ExtractedThemePalette(
    val accentHex: Long,
    val backgroundHex: Long,
    val surfaceHex: Long
)

object WallpaperThemeExtractor {

    /**
     * Low-RAM safe (max 48x48 sample) wallpaper color extraction for Theme Studio.
     */
    suspend fun extractPaletteForWallpaper(
        context: Context,
        wallpaper: WallpaperItem?
    ): ExtractedThemePalette = withContext(Dispatchers.IO) {
        if (wallpaper == null) {
            return@withContext defaultPalette()
        }
        var sample: Bitmap? = null
        try {
            sample = when {
                wallpaper.drawableName != null -> {
                    val resId = WallpaperCatalog.drawableResFor(wallpaper.drawableName)
                    if (resId != null) {
                        val opts = BitmapFactory.Options().apply { inSampleSize = 16 }
                        val decoded = BitmapFactory.decodeResource(context.resources, resId, opts)
                        if (decoded != null) {
                            val tiny = Bitmap.createScaledBitmap(decoded, 48, 48, true)
                            if (tiny !== decoded) decoded.recycle()
                            tiny
                        } else null
                    } else null
                }
                wallpaper.customUri != null -> {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 16 }
                    val decoded = BitmapFactory.decodeFile(wallpaper.customUri, opts)
                    if (decoded != null) {
                        val tiny = Bitmap.createScaledBitmap(decoded, 48, 48, true)
                        if (tiny !== decoded) decoded.recycle()
                        tiny
                    } else null
                }
                wallpaper.proceduralId != null -> {
                    WallpaperCatalog.renderProceduralBitmap(wallpaper.proceduralId, 48, 48)
                }
                else -> null
            }
            if (sample != null) extractPaletteFromBitmap(sample) else defaultPalette()
        } catch (_: Throwable) {
            defaultPalette()
        } finally {
            sample?.recycle()
        }
    }

    fun extractPaletteFromBitmap(bitmap: Bitmap): ExtractedThemePalette {
        val buckets = HashMap<Int, Int>()
        var bestBucket = 0
        var bestScore = -1f
        val hsv = FloatArray(3)

        val w = bitmap.width.coerceAtMost(48)
        val h = bitmap.height.coerceAtMost(48)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val px = bitmap.getPixel(x, y)
                if (Color.alpha(px) < 128) continue
                Color.colorToHSV(px, hsv)
                val sat = hsv[1]
                val v = hsv[2]
                // Skip pure blacks or blown-out whites so accent remains vibrant
                if (v < 0.14f || (sat < 0.12f && v > 0.88f)) continue

                // Quantize RGB to 4 bits per channel
                val qr = (Color.red(px) shr 4) shl 4
                val qg = (Color.green(px) shr 4) shl 4
                val qb = (Color.blue(px) shr 4) shl 4
                val qColor = Color.rgb(qr, qg, qb)
                val count = (buckets[qColor] ?: 0) + 1
                buckets[qColor] = count

                // Weight vibrancy strongly so vivid colors win over dark backgrounds
                val score = count * (0.4f + sat * 2.4f) * (0.5f + v)
                if (score > bestScore) {
                    bestScore = score
                    bestBucket = qColor
                }
            }
        }

        if (bestScore < 0f) return defaultPalette()

        Color.colorToHSV(bestBucket, hsv)
        // Boost saturation/value slightly so dark theme text/buttons stay crisp
        val accentHsv = floatArrayOf(
            hsv[0],
            max(hsv[1], 0.58f),
            min(max(hsv[2], 0.78f), 0.98f)
        )
        val accentColorInt = Color.HSVToColor(accentHsv)

        val bgHsv = floatArrayOf(hsv[0], min(hsv[1], 0.45f), 0.08f)
        val surfaceHsv = floatArrayOf(hsv[0], min(hsv[1], 0.40f), 0.14f)

        return ExtractedThemePalette(
            accentHex = accentColorInt.toLong() and 0xFFFFFFFFL,
            backgroundHex = Color.HSVToColor(bgHsv).toLong() and 0xFFFFFFFFL,
            surfaceHex = Color.HSVToColor(surfaceHsv).toLong() and 0xFFFFFFFFL
        )
    }

    private fun defaultPalette() = ExtractedThemePalette(
        accentHex = 0xFF00E5FFL,
        backgroundHex = 0xFF070C18L,
        surfaceHex = 0xFF10192DL
    )
}
