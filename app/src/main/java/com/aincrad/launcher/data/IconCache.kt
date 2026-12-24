package com.aincrad.launcher.data

import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class IconCache(context: Context) {

    private val iconPackManager = IconPackManager(context.applicationContext)

    private val density = context.resources.displayMetrics.density
    private val densityDpi: Int = context.resources.displayMetrics.densityDpi

    private val iconSizePx: Int = (34f * density)
        .toInt()
        .coerceIn(68, 128)

    private val cornerRadiusPx: Float = 10f * density
    private val legacyPaddingPx: Int = (4f * density).toInt().coerceAtLeast(4)
    private val monoPaddingPx: Int = (5f * density).toInt().coerceAtLeast(5)
    private val dotRadiusPx: Float = 6f * density // 12dp diameter

    private val maxBytes = minOf(
        8 * 1024 * 1024,
        (Runtime.getRuntime().maxMemory() / 16L).toInt()
    )

    private val memoryCache = object : LruCache<String, Bitmap>(maxBytes) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    @Volatile
    private var activePackPackage: String? = null

    @Volatile
    private var activeAppFilter: Map<String, String> = emptyMap()

    @Volatile
    private var activeIconStyle: PrefsStore.IconStyle = PrefsStore.IconStyle.UNIFORM_SQUIRCLE

    @Volatile
    private var activeAccentColor: Int = 0xFF5CE1E6.toInt()

    fun getActivePackPackage(): String? = activePackPackage

    fun setIconPack(packPackage: String?, appFilter: Map<String, String>) {
        if (activePackPackage != packPackage || activeAppFilter.size != appFilter.size) {
            activePackPackage = packPackage
            activeAppFilter = appFilter
            memoryCache.evictAll()
        }
    }

    fun setIconStyle(style: PrefsStore.IconStyle, accentColor: Int) {
        val styleChanged = activeIconStyle != style
        val accentChanged = style == PrefsStore.IconStyle.MONOCHROME_HUD && activeAccentColor != accentColor
        if (styleChanged || accentChanged) {
            activeIconStyle = style
            activeAccentColor = accentColor
            memoryCache.evictAll()
        } else {
            activeAccentColor = accentColor
        }
    }

    fun clearAll() {
        memoryCache.evictAll()
    }

    fun getCached(key: String): Bitmap? = memoryCache.get(key)

    suspend fun loadIcon(key: String, info: LauncherActivityInfo?): Bitmap? {
        memoryCache.get(key)?.let { return it }
        if (info == null) return null

        return withContext(Dispatchers.IO) {
            memoryCache.get(key)?.let { return@withContext it }

            val packPkg = activePackPackage
            val drawable = if (packPkg != null) {
                val compKey = "${info.componentName.packageName}/${info.componentName.className}"
                val drawableName = activeAppFilter[compKey]
                if (drawableName != null) {
                    iconPackManager.loadDrawable(packPkg, drawableName)
                } else {
                    null
                }
            } else {
                null
            } ?: try {
                info.getBadgedIcon(densityDpi)
            } catch (_: Throwable) {
                return@withContext null
            }

            val bitmap = renderStyledIcon(drawable, activeIconStyle, activeAccentColor)
            memoryCache.put(key, bitmap)
            bitmap
        }
    }

    fun trimHalf() {
        memoryCache.trimToSize(maxBytes / 2)
    }

    fun invalidatePackage(packageName: String) {
        val snapshot = memoryCache.snapshot()
        for (k in snapshot.keys) {
            if (k.startsWith("$packageName/")) {
                memoryCache.remove(k)
            }
        }
    }

    private fun renderStyledIcon(
        drawable: Drawable,
        style: PrefsStore.IconStyle,
        accentColor: Int
    ): Bitmap {
        val size = iconSizePx
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)

        when (style) {
            PrefsStore.IconStyle.UNIFORM_SQUIRCLE -> drawUniform(canvas, drawable, size, isCircle = false)
            PrefsStore.IconStyle.UNIFORM_CIRCLE -> drawUniform(canvas, drawable, size, isCircle = true)
            PrefsStore.IconStyle.MONOCHROME_HUD -> drawMonochromeHud(canvas, drawable, size, accentColor)
            PrefsStore.IconStyle.MINIMAL_DOTS -> drawMinimalDot(canvas, drawable, size)
        }
        return out
    }

    private fun drawUniform(canvas: Canvas, drawable: Drawable, size: Int, isCircle: Boolean) {
        val maskPath = buildMaskPath(size, isCircle)
        val isAdaptive = drawable is AdaptiveIconDrawable

        if (isAdaptive) {
            canvas.save()
            canvas.clipPath(maskPath)
            val cx = size / 2f
            canvas.scale(1.16f, 1.16f, cx, cx)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(canvas)
            canvas.restore()
        } else {
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0xFF1E242E.toInt()
                style = Paint.Style.FILL
            }
            canvas.drawPath(maskPath, bgPaint)

            canvas.save()
            canvas.clipPath(maskPath)
            val pad = legacyPaddingPx
            drawable.setBounds(pad, pad, size - pad, size - pad)
            drawable.draw(canvas)
            canvas.restore()

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(38, 236, 239, 244)
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            canvas.drawPath(maskPath, borderPaint)
        }
    }

    private fun drawMonochromeHud(canvas: Canvas, drawable: Drawable, size: Int, accentColor: Int) {
        val maskPath = buildMaskPath(size, isCircle = false)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF1E242E.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawPath(maskPath, bgPaint)

        canvas.save()
        canvas.clipPath(maskPath)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && drawable is AdaptiveIconDrawable) {
            val mono = drawable.monochrome
            if (mono != null) {
                val m = mono.mutate()
                m.colorFilter = PorterDuffColorFilter(accentColor, PorterDuff.Mode.SRC_IN)
                val pad = monoPaddingPx
                m.setBounds(pad, pad, size - pad, size - pad)
                m.draw(canvas)
                canvas.restore()
                drawSubtleBorder(canvas, maskPath, accentColor)
                return
            }
        }

        val r = Color.red(accentColor) / 255f
        val g = Color.green(accentColor) / 255f
        val b = Color.blue(accentColor) / 255f
        val cm = ColorMatrix().apply { setSaturation(0f) }
        val tint = ColorMatrix(
            floatArrayOf(
                r, 0f, 0f, 0f, 0f,
                0f, g, 0f, 0f, 0f,
                0f, 0f, b, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        cm.postConcat(tint)

        val d = drawable.mutate()
        d.colorFilter = ColorMatrixColorFilter(cm)
        val pad = legacyPaddingPx
        d.setBounds(pad, pad, size - pad, size - pad)
        d.draw(canvas)
        canvas.restore()

        drawSubtleBorder(canvas, maskPath, accentColor)
    }

    private fun drawSubtleBorder(canvas: Canvas, maskPath: Path, accentColor: Int) {
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(64, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        canvas.drawPath(maskPath, borderPaint)
    }

    private fun drawMinimalDot(canvas: Canvas, drawable: Drawable, size: Int) {
        val dotColor = extractDominantColor(drawable)
        val cx = size / 2f
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dotColor
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cx, dotRadiusPx, dotPaint)
    }

    private fun extractDominantColor(drawable: Drawable): Int {
        val sampleSize = 16
        val sample = Bitmap.createBitmap(sampleSize, sampleSize, Bitmap.Config.ARGB_8888)
        try {
            val c = Canvas(sample)
            drawable.setBounds(0, 0, sampleSize, sampleSize)
            drawable.draw(c)

            var rSum = 0L
            var gSum = 0L
            var bSum = 0L
            var count = 0L

            for (y in 2 until sampleSize - 2) {
                for (x in 2 until sampleSize - 2) {
                    val px = sample.getPixel(x, y)
                    val a = Color.alpha(px)
                    if (a < 128) continue
                    val r = Color.red(px)
                    val g = Color.green(px)
                    val b = Color.blue(px)
                    // Ignora pixels quase pretos ou quase brancos quando possível
                    val max = maxOf(r, g, b)
                    val min = minOf(r, g, b)
                    if (max < 28 || (min > 235 && max - min < 15)) continue
                    rSum += r
                    gSum += g
                    bSum += b
                    count++
                }
            }

            if (count == 0L) {
                return activeAccentColor
            }

            val avgR = (rSum / count).toInt().coerceIn(0, 255)
            val avgG = (gSum / count).toInt().coerceIn(0, 255)
            val avgB = (bSum / count).toInt().coerceIn(0, 255)
            return clampLuminance(Color.rgb(avgR, avgG, avgB))
        } catch (_: Throwable) {
            return activeAccentColor
        } finally {
            sample.recycle()
        }
    }

    private fun clampLuminance(color: Int): Int {
        val hsl = FloatArray(3)
        androidx.core.graphics.ColorUtils.colorToHSL(color, hsl)
        hsl[1] = hsl[1].coerceAtLeast(0.35f)
        hsl[2] = hsl[2].coerceIn(0.45f, 0.76f)
        return androidx.core.graphics.ColorUtils.HSLToColor(hsl)
    }

    private fun buildMaskPath(size: Int, isCircle: Boolean): Path {
        val path = Path()
        val fSize = size.toFloat()
        if (isCircle) {
            val r = fSize / 2f
            path.addCircle(r, r, r - 0.5f, Path.Direction.CW)
        } else {
            val rect = RectF(0.5f, 0.5f, fSize - 0.5f, fSize - 0.5f)
            path.addRoundRect(rect, cornerRadiusPx, cornerRadiusPx, Path.Direction.CW)
        }
        return path
    }
}
