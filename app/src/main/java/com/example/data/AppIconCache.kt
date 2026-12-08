package com.example.data

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object AppIconCache {
    private val maxCacheKb = ((Runtime.getRuntime().maxMemory() / 1024L) / 16L)
        .toInt()
        .coerceIn(4096, 16384)

    private val memoryCache = object : LruCache<String, ImageBitmap>(maxCacheKb) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            // 4 bytes per pixel in KB
            return ((value.width * value.height * 4) / 1024).coerceAtLeast(1)
        }
    }

    fun getCached(key: String): ImageBitmap? = memoryCache.get(key)

    fun trimMemory() {
        memoryCache.evictAll()
    }

    fun invalidate(keyPrefix: String) {
        val snapshot = memoryCache.snapshot().keys
        for (k in snapshot) {
            if (k.startsWith(keyPrefix)) {
                memoryCache.remove(k)
            }
        }
    }

    suspend fun loadAppIcon(
        context: Context,
        packageName: String,
        targetSizePx: Int = 144,
        activityName: String = "",
        externalIconPackPackage: String? = null
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        val cacheKey = if (externalIconPackPackage != null) {
            "pack:$externalIconPackPackage:$packageName"
        } else {
            "pkg:$packageName"
        }
        memoryCache.get(cacheKey)?.let { return@withContext it }
        try {
            val packDrawable = if (!externalIconPackPackage.isNullOrBlank()) {
                IconPackHelper.loadThemedDrawable(
                    context = context,
                    packPackageName = externalIconPackPackage,
                    targetPackage = packageName,
                    targetActivity = activityName
                )
            } else null

            val drawable = packDrawable ?: context.packageManager.getApplicationIcon(packageName)
            val bmp = drawableToBitmap(drawable, targetSizePx)
            val img = bmp.asImageBitmap()
            memoryCache.put(cacheKey, img)
            img
        } catch (_: PackageManager.NameNotFoundException) {
            null
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun loadCustomIconFile(path: String): ImageBitmap? = withContext(Dispatchers.IO) {
        val cacheKey = "file:$path"
        memoryCache.get(cacheKey)?.let { return@withContext it }
        try {
            val file = File(path)
            if (!file.exists()) return@withContext null
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(path, opts)
            opts.inSampleSize = calculateInSampleSize(opts.outWidth, opts.outHeight, 192, 192)
            opts.inJustDecodeBounds = false
            opts.inPreferredConfig = Bitmap.Config.ARGB_8888
            val bmp = BitmapFactory.decodeFile(path, opts) ?: return@withContext null
            val img = bmp.asImageBitmap()
            memoryCache.put(cacheKey, img)
            img
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun saveCustomIconFromUri(
        context: Context,
        packageName: String,
        uri: Uri
    ): String? = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.filesDir, "custom_icons").apply { mkdirs() }
            val outFile = File(dir, "${packageName.replace('.', '_')}.png")
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, 256, 256)
            }
            val raw = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return@withContext null

            val scaled = Bitmap.createScaledBitmap(raw, 192, 192, true)
            if (scaled !== raw) raw.recycle()
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.PNG, 90, fos)
            }
            scaled.recycle()
            invalidate("file:${outFile.absolutePath}")
            outFile.absolutePath
        } catch (_: Throwable) {
            null
        }
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            val src = drawable.bitmap
            if (src.width <= sizePx && src.height <= sizePx) {
                return src
            }
            return Bitmap.createScaledBitmap(src, sizePx, sizePx, true)
        }
        val w = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(sizePx) ?: sizePx
        val h = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(sizePx) ?: sizePx
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    fun calculateInSampleSize(width: Int, height: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (height > reqH || width > reqW) {
            val halfH = height / 2
            val halfW = width / 2
            while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize.coerceAtLeast(1)
    }
}
