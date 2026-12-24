package com.aincrad.launcher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.Shader
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object WallpaperPresets {

    enum class Preset(val title: String, val subtitle: String) {
        AINCRAD_GRID("Aincrad Grid", "Grade HUD em ciano sutil"),
        FLOOR_75_DUSK("Floor 75 Dusk", "Crepúsculo profundo e âmbar"),
        GLACIER_CYAN("Glacier Cyan", "Planos árticos translúcidos"),
        OBSIDIAN_MONO("Obsidian Mono", "Preto fosco minimalista"),
        MONOCHROME_DUNES("Monochrome Dunes", "Neblina clara e dunas P&B");

        companion object {
            fun fromName(name: String?): Preset =
                entries.firstOrNull { it.name == name } ?: AINCRAD_GRID
        }
    }

    private const val MAX_WIDTH = 720
    private const val MAX_HEIGHT = 1600
    private const val GALLERY_FILE_NAME = "launcher_wallpaper.jpg"

    fun createPresetDrawable(preset: Preset): Drawable = PresetWallpaperDrawable(preset)

    suspend fun saveGalleryWallpaper(context: Context, uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val resolver = appContext.contentResolver
        var decoded: Bitmap? = null
        var scaled: Bitmap? = null
        try {
            val finalBitmap: Bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(resolver, uri)
                decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val srcW = info.size.width.coerceAtLeast(1)
                    val srcH = info.size.height.coerceAtLeast(1)
                    if (srcW > MAX_WIDTH || srcH > MAX_HEIGHT) {
                        val ratio = minOf(MAX_WIDTH.toFloat() / srcW, MAX_HEIGHT.toFloat() / srcH)
                        val targetW = (srcW * ratio).toInt().coerceAtLeast(1)
                        val targetH = (srcH * ratio).toInt().coerceAtLeast(1)
                        decoder.setTargetSize(targetW, targetH)
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
                decoded
            } else {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, boundsOpts)
                } ?: return@withContext false

                if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@withContext false

                val sampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, MAX_WIDTH, MAX_HEIGHT)
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
                decoded = resolver.openInputStream(uri)?.use { input ->
                    BitmapFactory.decodeStream(input, null, decodeOpts)
                } ?: return@withContext false

                if (decoded.width > MAX_WIDTH || decoded.height > MAX_HEIGHT) {
                    val ratio = minOf(
                        MAX_WIDTH.toFloat() / decoded.width,
                        MAX_HEIGHT.toFloat() / decoded.height
                    )
                    val targetW = (decoded.width * ratio).toInt().coerceAtLeast(1)
                    val targetH = (decoded.height * ratio).toInt().coerceAtLeast(1)
                    scaled = Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
                    scaled
                } else {
                    decoded
                }
            }

            val outFile = File(appContext.filesDir, GALLERY_FILE_NAME)
            FileOutputStream(outFile).use { out ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
            }
            true
        } catch (_: Throwable) {
            false
        } finally {
            if (scaled != null && scaled !== decoded) {
                scaled?.recycle()
            }
            decoded?.recycle()
        }
    }

    suspend fun loadGalleryWallpaper(context: Context): Bitmap? = withContext(Dispatchers.IO) {
        val file = File(context.applicationContext.filesDir, GALLERY_FILE_NAME)
        if (!file.exists()) return@withContext null
        try {
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } catch (_: Throwable) {
            null
        }
    }

    private fun calculateInSampleSize(srcW: Int, srcH: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (srcH > reqH || srcW > reqW) {
            val halfH = srcH / 2
            val halfW = srcW / 2
            while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private class PresetWallpaperDrawable(private val preset: Preset) : Drawable() {
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val secondaryPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val shardPath = Path()
        private val dunePath1 = Path()
        private val dunePath2 = Path()
        private val dunePath3 = Path()

        override fun onBoundsChange(bounds: Rect) {
            super.onBoundsChange(bounds)
            val w = bounds.width().toFloat().coerceAtLeast(1f)
            val h = bounds.height().toFloat().coerceAtLeast(1f)

            when (preset) {
                Preset.AINCRAD_GRID -> {
                    bgPaint.shader = LinearGradient(
                        0f, 0f, 0f, h,
                        intArrayOf(0xFF0A0E16.toInt(), 0xFF111824.toInt(), 0xFF090C12.toInt()),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    glowPaint.shader = RadialGradient(
                        w * 0.72f, h * 0.22f, w * 0.61f,
                        intArrayOf(0x2E5CE1E6, 0x005CE1E6),
                        null,
                        Shader.TileMode.CLAMP
                    )
                    linePaint.apply {
                        color = Color.argb(22, 92, 225, 230)
                        strokeWidth = 1.5f
                        style = Paint.Style.STROKE
                    }
                    secondaryPaint.apply {
                        color = Color.argb(42, 92, 225, 230)
                        strokeWidth = 2f
                        style = Paint.Style.STROKE
                    }
                }
                Preset.FLOOR_75_DUSK -> {
                    bgPaint.shader = LinearGradient(
                        0f, 0f, w * 0.4f, h,
                        intArrayOf(0xFF140F23.toInt(), 0xFF1F2338.toInt(), 0xFF0C1018.toInt()),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    glowPaint.shader = RadialGradient(
                        w * 0.5f, h * 0.34f, w * 0.72f,
                        intArrayOf(0x30F59E0B, 0x145CE1E6, 0x000C1018),
                        floatArrayOf(0f, 0.45f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    linePaint.apply {
                        color = Color.argb(38, 245, 158, 11)
                        strokeWidth = 2f
                        style = Paint.Style.STROKE
                    }
                }
                Preset.GLACIER_CYAN -> {
                    bgPaint.shader = LinearGradient(
                        0f, 0f, w, h,
                        intArrayOf(0xFF07131A.toInt(), 0xFF0E2936.toInt(), 0xFF091118.toInt()),
                        floatArrayOf(0f, 0.48f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    glowPaint.apply {
                        shader = null
                        color = Color.argb(18, 92, 225, 230)
                        style = Paint.Style.FILL
                    }
                    shardPath.reset()
                    shardPath.moveTo(0f, h * 0.18f)
                    shardPath.lineTo(w, h * 0.38f)
                    shardPath.lineTo(w, h * 0.62f)
                    shardPath.lineTo(0f, h * 0.42f)
                    shardPath.close()
                    linePaint.apply {
                        color = Color.argb(46, 92, 225, 230)
                        strokeWidth = 2f
                        style = Paint.Style.STROKE
                    }
                }
                Preset.OBSIDIAN_MONO -> {
                    bgPaint.shader = LinearGradient(
                        0f, 0f, 0f, h,
                        intArrayOf(0xFF0A0C10.toInt(), 0xFF151922.toInt(), 0xFF080A0D.toInt()),
                        floatArrayOf(0f, 0.45f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    glowPaint.shader = RadialGradient(
                        w * 0.5f, h * 0.25f, w * 0.58f,
                        intArrayOf(0x1EECEFF4, 0x00080A0D),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                Preset.MONOCHROME_DUNES -> {
                    // Céu neblina claro apenas no terço superior + dunas escuras abaixo para contraste do relógio
                    bgPaint.shader = LinearGradient(
                        0f, 0f, 0f, h * 0.42f,
                        intArrayOf(0xFFDCE2EA.toInt(), 0xFFB8C2CE.toInt(), 0xFF6B7583.toInt()),
                        floatArrayOf(0f, 0.55f, 1f),
                        Shader.TileMode.CLAMP
                    )
                    glowPaint.apply {
                        shader = null
                        color = 0xFF3E4754.toInt()
                        style = Paint.Style.FILL
                    }
                    linePaint.apply {
                        shader = null
                        color = 0xFF252B35.toInt()
                        style = Paint.Style.FILL
                    }
                    secondaryPaint.apply {
                        shader = null
                        color = 0xFF12151A.toInt()
                        style = Paint.Style.FILL
                    }
                    dunePath1.reset()
                    dunePath1.moveTo(0f, h * 0.28f)
                    dunePath1.cubicTo(w * 0.28f, h * 0.22f, w * 0.62f, h * 0.33f, w, h * 0.26f)
                    dunePath1.lineTo(w, h)
                    dunePath1.lineTo(0f, h)
                    dunePath1.close()

                    dunePath2.reset()
                    dunePath2.moveTo(0f, h * 0.44f)
                    dunePath2.cubicTo(w * 0.36f, h * 0.50f, w * 0.72f, h * 0.38f, w, h * 0.43f)
                    dunePath2.lineTo(w, h)
                    dunePath2.lineTo(0f, h)
                    dunePath2.close()

                    dunePath3.reset()
                    dunePath3.moveTo(0f, h * 0.64f)
                    dunePath3.cubicTo(w * 0.32f, h * 0.59f, w * 0.68f, h * 0.70f, w, h * 0.63f)
                    dunePath3.lineTo(w, h)
                    dunePath3.lineTo(0f, h)
                    dunePath3.close()
                }
            }
        }

        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat()
            val h = bounds.height().toFloat()
            if (w <= 0f || h <= 0f) return

            canvas.drawRect(0f, 0f, w, h, bgPaint)

            when (preset) {
                Preset.AINCRAD_GRID -> {
                    canvas.drawCircle(w * 0.72f, h * 0.22f, w * 0.61f, glowPaint)
                    val step = (w / 10f).coerceAtLeast(48f)
                    var x = 0f
                    while (x <= w) {
                        canvas.drawLine(x, 0f, x, h, linePaint)
                        x += step
                    }
                    var y = 0f
                    while (y <= h) {
                        canvas.drawLine(0f, y, w, y, linePaint)
                        y += step
                    }
                    secondaryPaint.alpha = 42
                    canvas.drawCircle(w * 0.72f, h * 0.22f, w * 0.236f, secondaryPaint)
                    secondaryPaint.alpha = 24
                    canvas.drawCircle(w * 0.72f, h * 0.22f, w * 0.347f, secondaryPaint)
                }
                Preset.FLOOR_75_DUSK -> {
                    canvas.drawCircle(w * 0.5f, h * 0.34f, w * 0.72f, glowPaint)
                    val margin = w * 0.1f
                    canvas.drawLine(margin, h * 0.34f, w - margin, h * 0.34f, linePaint)
                }
                Preset.GLACIER_CYAN -> {
                    canvas.drawPath(shardPath, glowPaint)
                    canvas.drawLine(0f, h * 0.18f, w, h * 0.38f, linePaint)
                }
                Preset.OBSIDIAN_MONO -> {
                    canvas.drawCircle(w * 0.5f, h * 0.25f, w * 0.58f, glowPaint)
                }
                Preset.MONOCHROME_DUNES -> {
                    canvas.drawPath(dunePath1, glowPaint)
                    canvas.drawPath(dunePath2, linePaint)
                    canvas.drawPath(dunePath3, secondaryPaint)
                }
            }
        }

        override fun setAlpha(alpha: Int) {
            bgPaint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            bgPaint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.OPAQUE
    }
}
