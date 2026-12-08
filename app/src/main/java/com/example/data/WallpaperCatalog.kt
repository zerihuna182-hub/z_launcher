package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.net.Uri
import androidx.annotation.DrawableRes
import com.example.R
import com.example.model.WallpaperCategory
import com.example.model.WallpaperItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object WallpaperCatalog {

    val builtInWallpapers: List<WallpaperItem> = listOf(
        // Nature
        WallpaperItem(
            id = "wall_nature_alpine",
            title = "Alpine Aurora Lake",
            category = WallpaperCategory.NATURE,
            drawableName = "img_wall_nature",
            is4K = true
        ),
        WallpaperItem(
            id = "wall_nature_mist",
            title = "Midnight Pine Ridge",
            category = WallpaperCategory.NATURE,
            proceduralId = "proc_nature_ridge",
            is4K = true
        ),
        // Cars & Supercars
        WallpaperItem(
            id = "wall_cars_hyper",
            title = "Cyber Tunnel Hypercar",
            category = WallpaperCategory.CARS,
            drawableName = "img_wall_supercar",
            is4K = true
        ),
        WallpaperItem(
            id = "wall_cars_carbon",
            title = "Carbon Apex Velocity",
            category = WallpaperCategory.CARS,
            proceduralId = "proc_cars_carbon",
            is4K = true
        ),
        // Technology
        WallpaperItem(
            id = "wall_tech_silicon",
            title = "Titanium Silicon Matrix",
            category = WallpaperCategory.TECHNOLOGY,
            drawableName = "img_wall_tech",
            is4K = true
        ),
        WallpaperItem(
            id = "wall_tech_circuit",
            title = "Cybernetic Trace",
            category = WallpaperCategory.TECHNOLOGY,
            proceduralId = "proc_tech_circuit",
            is4K = true
        ),
        // Abstract
        WallpaperItem(
            id = "wall_abstract_amoled",
            title = "Liquid Obsidian Ribbon",
            category = WallpaperCategory.ABSTRACT,
            drawableName = "img_wall_abstract",
            is4K = true
        ),
        WallpaperItem(
            id = "wall_abstract_prism",
            title = "Refracted Prism Waves",
            category = WallpaperCategory.ABSTRACT,
            proceduralId = "proc_abstract_prism",
            is4K = true
        ),
        // AMOLED Dark
        WallpaperItem(
            id = "wall_amoled_pure",
            title = "True AMOLED Horizon",
            category = WallpaperCategory.AMOLED,
            proceduralId = "proc_amoled_horizon",
            is4K = true
        ),
        WallpaperItem(
            id = "wall_amoled_stealth",
            title = "Stealth Stealth Grid",
            category = WallpaperCategory.AMOLED,
            proceduralId = "proc_amoled_grid",
            is4K = true
        ),
        // Minimalist
        WallpaperItem(
            id = "wall_minimal_bauhaus",
            title = "Obsidian Geometry",
            category = WallpaperCategory.MINIMALIST,
            proceduralId = "proc_minimal_geo",
            is4K = true
        ),
        WallpaperItem(
            id = "wall_minimal_nordic",
            title = "Nordic Frost",
            category = WallpaperCategory.MINIMALIST,
            proceduralId = "proc_minimal_nordic",
            is4K = false
        ),
        // Gradient
        WallpaperItem(
            id = "wall_grad_cyan",
            title = "Electric Cyan Dusk",
            category = WallpaperCategory.GRADIENT,
            proceduralId = "proc_grad_cyan",
            is4K = true
        ),
        WallpaperItem(
            id = "wall_grad_sunset",
            title = "Solar Amber Velvet",
            category = WallpaperCategory.GRADIENT,
            proceduralId = "proc_grad_sunset",
            is4K = true
        ),
        WallpaperItem(
            id = "wall_grad_violet",
            title = "Deep Violet Nebula",
            category = WallpaperCategory.GRADIENT,
            proceduralId = "proc_grad_violet",
            is4K = true
        )
    )

    @DrawableRes
    fun drawableResFor(name: String?): Int? = when (name) {
        "img_wall_nature" -> R.drawable.img_wall_nature
        "img_wall_supercar" -> R.drawable.img_wall_supercar
        "img_wall_tech" -> R.drawable.img_wall_tech
        "img_wall_abstract" -> R.drawable.img_wall_abstract
        else -> null
    }

    suspend fun importWallpaperFromUri(context: Context, uri: Uri): WallpaperItem? =
        withContext(Dispatchers.IO) {
            try {
                val dir = File(context.filesDir, "custom_wallpapers").apply { mkdirs() }
                val id = "custom_${System.currentTimeMillis()}"
                val outFile = File(dir, "$id.jpg")
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = AppIconCache.calculateInSampleSize(
                        bounds.outWidth,
                        bounds.outHeight,
                        1440,
                        2560
                    )
                }
                val bmp = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, decodeOpts)
                } ?: return@withContext null

                FileOutputStream(outFile).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 88, fos)
                }
                bmp.recycle()
                WallpaperItem(
                    id = id,
                    title = "Imported Photo",
                    category = WallpaperCategory.CUSTOM,
                    customUri = outFile.absolutePath,
                    is4K = bounds.outWidth >= 2160
                )
            } catch (_: Throwable) {
                null
            }
        }

    suspend fun renderItemToBitmap(
        context: Context,
        item: WallpaperItem,
        lowRamMode: Boolean,
        cropScale: Float = 1f,
        cropOffsetX: Float = 0f,
        cropOffsetY: Float = 0f
    ): Bitmap? = withContext(Dispatchers.IO) {
        val targetW = if (lowRamMode) 1080 else if (item.is4K) 1440 else 1080
        val targetH = if (lowRamMode) 1920 else if (item.is4K) 2560 else 1920

        val base: Bitmap? = when {
            item.drawableName != null -> {
                val resId = drawableResFor(item.drawableName) ?: return@withContext null
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = if (lowRamMode) 2 else 1
                }
                BitmapFactory.decodeResource(context.resources, resId, opts)
            }
            item.customUri != null -> {
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = if (lowRamMode) 2 else 1
                }
                BitmapFactory.decodeFile(item.customUri, opts)
            }
            item.proceduralId != null -> {
                renderProceduralBitmap(item.proceduralId, targetW, targetH)
            }
            else -> null
        }

        if (base == null) return@withContext null
        if (cropScale == 1f && cropOffsetX == 0f && cropOffsetY == 0f) {
            return@withContext base
        }

        val out = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val baseAspect = base.width.toFloat() / base.height.toFloat()
        val targetAspect = targetW.toFloat() / targetH.toFloat()
        val drawScale = if (baseAspect > targetAspect) {
            (targetH.toFloat() / base.height.toFloat()) * cropScale
        } else {
            (targetW.toFloat() / base.width.toFloat()) * cropScale
        }
        val drawW = base.width * drawScale
        val drawH = base.height * drawScale
        val left = (targetW - drawW) / 2f + cropOffsetX * targetW * 0.4f
        val top = (targetH - drawH) / 2f + cropOffsetY * targetH * 0.4f
        canvas.drawColor(Color.BLACK)
        canvas.save()
        canvas.translate(left, top)
        canvas.scale(drawScale, drawScale)
        canvas.drawBitmap(base, 0f, 0f, paint)
        canvas.restore()
        base.recycle()
        out
    }

    fun renderProceduralBitmap(id: String, width: Int, height: Int): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawProceduralOnCanvas(canvas, id, width.toFloat(), height.toFloat())
        return bmp
    }

    fun drawProceduralOnCanvas(canvas: Canvas, id: String, w: Float, h: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        when (id) {
            "proc_amoled_horizon" -> {
                canvas.drawColor(Color.BLACK)
                paint.shader = RadialGradient(
                    w * 0.5f, h * 0.62f, w * 0.85f,
                    intArrayOf(Color.parseColor("#FF00E5FF"), Color.parseColor("#66004F58"), Color.BLACK),
                    floatArrayOf(0f, 0.35f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, paint)
                paint.shader = null
                paint.color = Color.BLACK
                canvas.drawCircle(w * 0.5f, h * 1.05f, h * 0.45f, paint)
            }
            "proc_amoled_grid" -> {
                canvas.drawColor(Color.BLACK)
                paint.color = Color.parseColor("#1A00E5FF")
                paint.strokeWidth = w * 0.003f
                val step = w / 10f
                var x = 0f
                while (x <= w) {
                    canvas.drawLine(x, 0f, x, h, paint)
                    x += step
                }
                var y = 0f
                while (y <= h) {
                    canvas.drawLine(0f, y, w, y, paint)
                    y += step
                }
                paint.shader = RadialGradient(
                    w * 0.5f, h * 0.4f, w * 0.7f,
                    intArrayOf(Color.parseColor("#3300E5FF"), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, paint)
            }
            "proc_grad_cyan" -> {
                paint.shader = LinearGradient(
                    0f, 0f, w, h,
                    intArrayOf(
                        Color.parseColor("#FF061326"),
                        Color.parseColor("#FF0C3454"),
                        Color.parseColor("#FF00A8C6"),
                        Color.parseColor("#FF08142A")
                    ),
                    floatArrayOf(0f, 0.38f, 0.72f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, paint)
            }
            "proc_grad_sunset" -> {
                paint.shader = LinearGradient(
                    0f, 0f, w, h,
                    intArrayOf(
                        Color.parseColor("#FF190A2E"),
                        Color.parseColor("#FF7C2D12"),
                        Color.parseColor("#FFF59E0B"),
                        Color.parseColor("#FF1F102E")
                    ),
                    floatArrayOf(0f, 0.45f, 0.78f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, paint)
            }
            "proc_grad_violet" -> {
                paint.shader = LinearGradient(
                    0f, 0f, w * 0.6f, h,
                    intArrayOf(
                        Color.parseColor("#FF070818"),
                        Color.parseColor("#FF311068"),
                        Color.parseColor("#FF6D28D9"),
                        Color.parseColor("#FF090D1F")
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, paint)
            }
            "proc_minimal_geo" -> {
                canvas.drawColor(Color.parseColor("#FF0D1321"))
                paint.color = Color.parseColor("#FF1D2D44")
                canvas.drawCircle(w * 0.75f, h * 0.28f, w * 0.48f, paint)
                paint.color = Color.parseColor("#FF00E5FF")
                paint.alpha = 180
                canvas.drawCircle(w * 0.26f, h * 0.66f, w * 0.16f, paint)
            }
            "proc_minimal_nordic" -> {
                paint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(Color.parseColor("#FFE8EEF5"), Color.parseColor("#FFCBD5E1")),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, paint)
                paint.shader = null
                paint.color = Color.parseColor("#FF334155")
                canvas.drawCircle(w * 0.5f, h * 0.45f, w * 0.24f, paint)
            }
            "proc_nature_ridge" -> {
                paint.shader = LinearGradient(
                    0f, 0f, 0f, h,
                    intArrayOf(Color.parseColor("#FF050B18"), Color.parseColor("#FF0F2942"), Color.parseColor("#FF1E3A5F")),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, paint)
                paint.shader = null
                val ridge1 = Path().apply {
                    moveTo(0f, h * 0.65f)
                    lineTo(w * 0.35f, h * 0.52f)
                    lineTo(w * 0.68f, h * 0.61f)
                    lineTo(w, h * 0.50f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                paint.color = Color.parseColor("#FF0A1929")
                canvas.drawPath(ridge1, paint)
                val ridge2 = Path().apply {
                    moveTo(0f, h * 0.76f)
                    lineTo(w * 0.48f, h * 0.64f)
                    lineTo(w, h * 0.74f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                paint.color = Color.parseColor("#FF040B14")
                canvas.drawPath(ridge2, paint)
            }
            "proc_cars_carbon" -> {
                canvas.drawColor(Color.parseColor("#FF090B0E"))
                paint.color = Color.parseColor("#FF161B22")
                val stripe = w * 0.05f
                var i = -h
                while (i < w + h) {
                    canvas.drawLine(i, 0f, i + h * 0.5f, h, paint.apply { strokeWidth = stripe * 0.45f })
                    i += stripe
                }
                paint.shader = LinearGradient(
                    0f, h * 0.45f, w, h * 0.55f,
                    intArrayOf(Color.TRANSPARENT, Color.parseColor("#AA00E5FF"), Color.parseColor("#AAF43F5E"), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, h * 0.48f, w, h * 0.505f, paint)
            }
            "proc_tech_circuit" -> {
                canvas.drawColor(Color.parseColor("#FF060D1A"))
                paint.color = Color.parseColor("#5500E5FF")
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = w * 0.005f
                for (row in 1..8) {
                    val y = h * (row / 9f)
                    val path = Path().apply {
                        moveTo(0f, y)
                        lineTo(w * (0.2f + (row % 3) * 0.15f), y)
                        lineTo(w * (0.35f + (row % 3) * 0.15f), y - h * 0.04f)
                        lineTo(w, y - h * 0.04f)
                    }
                    canvas.drawPath(path, paint)
                }
            }
            else -> {
                paint.shader = LinearGradient(
                    0f, 0f, w, h,
                    intArrayOf(Color.parseColor("#FF090D16"), Color.parseColor("#FF1E1B4B"), Color.parseColor("#FF0E7490")),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, w, h, paint)
                paint.shader = RadialGradient(
                    w * 0.3f, h * 0.35f, w * 0.6f,
                    intArrayOf(Color.parseColor("#6600E5FF"), Color.TRANSPARENT),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(w * 0.3f, h * 0.35f, w * 0.6f, paint)
            }
        }
    }
}
