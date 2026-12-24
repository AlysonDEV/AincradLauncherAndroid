package com.aincrad.launcher.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import kotlin.math.exp

class WaveAlphabetView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var onLetterSelected: ((Char) -> Unit)? = null
    var onLetterReleased: ((Char?) -> Unit)? = null

    private val letters = charArrayOf(
        '#', 'A', 'B', 'C', 'D', 'E', 'F', 'G', 'H', 'I', 'J', 'K', 'L', 'M',
        'N', 'O', 'P', 'Q', 'R', 'S', 'T', 'U', 'V', 'W', 'X', 'Y', 'Z'
    )

    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity

    // Pré-alocação total para manter 0 alocações por frame em 90Hz
    private val baseY = FloatArray(letters.size)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(145, 236, 239, 244)
        textAlign = Paint.Align.CENTER
        textSize = 11f * scaledDensity
    }
    private val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(92, 225, 230)
        textAlign = Paint.Align.CENTER
        textSize = 20f * scaledDensity
        isFakeBoldText = true
    }

    private val maxWaveOffsetPx = 44f * density
    private val sigmaPx = 52f * density
    private var touchY = -1f
    private var isTouching = false
    private var lastSelectedIndex = -1

    init {
        if (isInEditMode) {
            isTouching = true
        }
    }

    fun setThemeColors(baseTextColor: Int, accentColor: Int) {
        textPaint.color = baseTextColor
        activePaint.color = accentColor
        invalidate()
    }

    fun setThemeTypeface(tf: Typeface) {
        if (textPaint.typeface == tf) return
        textPaint.typeface = tf
        activePaint.typeface = Typeface.create(tf, Typeface.BOLD)
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val usableHeight = (h - paddingTop - paddingBottom).toFloat().coerceAtLeast(1f)
        val step = usableHeight / letters.size
        val fontOffset = (textPaint.descent() + textPaint.ascent()) * 0.5f
        for (i in letters.indices) {
            baseY[i] = paddingTop + step * (i + 0.5f) - fontOffset
        }
        if (isInEditMode) {
            touchY = h * 0.45f
        }
    }

    override fun onDraw(canvas: Canvas) {
        val baseX = width - paddingRight - (14f * density)
        val twoSigmaSq = 2f * sigmaPx * sigmaPx

        for (i in letters.indices) {
            val y = baseY[i]
            var offsetX = 0f
            var paint = textPaint

            if (isTouching && touchY >= 0f) {
                val dy = y - touchY
                val factor = exp(-(dy * dy) / twoSigmaSq)
                offsetX = maxWaveOffsetPx * factor
                if (i == lastSelectedIndex) {
                    paint = activePaint
                }
            }

            canvas.drawText(letters, i, 1, baseX - offsetX, y, paint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        return handleExternalTouch(event.y, event.actionMasked) || super.onTouchEvent(event)
    }

    fun handleExternalTouch(y: Float, actionMasked: Int): Boolean {
        when (actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                isTouching = true
                touchY = y
                val idx = indexForY(touchY)
                if (idx != lastSelectedIndex) {
                    lastSelectedIndex = idx
                    performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    onLetterSelected?.invoke(letters[idx])
                }
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val releasedChar = if (lastSelectedIndex in letters.indices) letters[lastSelectedIndex] else null
                isTouching = false
                touchY = -1f
                lastSelectedIndex = -1
                invalidate()
                onLetterReleased?.invoke(releasedChar)
                return true
            }
        }
        return false
    }

    private fun indexForY(y: Float): Int {
        val usableHeight = (height - paddingTop - paddingBottom).toFloat().coerceAtLeast(1f)
        val normalized = ((y - paddingTop) / usableHeight).coerceIn(0f, 0.9999f)
        return (normalized * letters.size).toInt().coerceIn(0, letters.lastIndex)
    }
}
