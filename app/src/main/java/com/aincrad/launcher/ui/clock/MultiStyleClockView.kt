package com.aincrad.launcher.ui.clock

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import java.util.Calendar
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

class MultiStyleClockView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity

    private var currentStyle: ClockStyle = ClockStyle.MINIMAL_HUD

    private var primaryColor: Int = Color.WHITE
    private var secondaryColor: Int = 0xFFB0B8C4.toInt()
    private var accentColor: Int = 0xFF00E5FF.toInt()
    private var dimSecondaryColor: Int = applyAlpha(secondaryColor, 0.22f)
    private var subtleTrackColor: Int = applyAlpha(secondaryColor, 0.16f)
    private var flapCardColor: Int = 0xFF161922.toInt()
    private var flapDividerColor: Int = 0xFF0A0C10.toInt()
    private var flapBorderColor: Int = applyAlpha(secondaryColor, 0.28f)

    private var clockTypeface: Typeface = Typeface.DEFAULT

    private val calendar: Calendar = Calendar.getInstance()
    private var hour24: Int = 23
    private var hour12: Int = 11
    private var minute: Int = 40
    private var dayOfWeek: Int = Calendar.MONDAY

    private var hourStr: String = "23"
    private var minuteStr: String = "40"
    private var colonStr: String = ":"
    private var fullTimeStr: String = "23:40"
    private var daySpacedStr: String = "S E G"
    private var wordLine1: String = "vinte e três"
    private var wordLine2: String = "e quarenta"
    private var hasWordLine2: Boolean = true

    private var digit0: Int = 2
    private var digit1: Int = 3
    private var digit2: Int = 4
    private var digit3: Int = 0

    private val wordBuilder = StringBuilder(48)

    // Pre-allocated Paints
    private val primaryTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = primaryColor
        textAlign = Paint.Align.LEFT
        typeface = clockTypeface
    }

    private val secondaryTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = secondaryColor
        textAlign = Paint.Align.LEFT
        typeface = clockTypeface
    }

    private val accentTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accentColor
        textAlign = Paint.Align.LEFT
        typeface = clockTypeface
    }

    private val outlineTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = primaryColor
        style = Paint.Style.STROKE
        strokeWidth = 2.6f * density
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
        textAlign = Paint.Align.LEFT
        typeface = clockTypeface
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    // Pre-allocated geometry objects
    private val textBounds = Rect()
    private val tempRectF = RectF()
    private val leftCardRect = RectF()
    private val rightCardRect = RectF()
    private val outerArcRect = RectF()
    private val innerArcRect = RectF()

    init {
        if (isInEditMode) {
            calendar.set(Calendar.HOUR_OF_DAY, 23)
            calendar.set(Calendar.MINUTE, 40)
            calendar.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            updateTimeFields()
        } else {
            refreshTimeInternal(requestRelayout = false)
        }
    }

    fun setStyle(style: ClockStyle) {
        if (currentStyle == style) return
        currentStyle = style
        requestLayout()
        invalidate()
    }

    fun setColors(primary: Int, secondary: Int, accent: Int) {
        primaryColor = primary
        secondaryColor = secondary
        accentColor = accent
        dimSecondaryColor = applyAlpha(secondary, 0.22f)
        subtleTrackColor = applyAlpha(secondary, 0.16f)
        flapBorderColor = applyAlpha(secondary, 0.28f)

        primaryTextPaint.color = primaryColor
        secondaryTextPaint.color = secondaryColor
        accentTextPaint.color = accentColor
        outlineTextPaint.color = primaryColor

        invalidate()
    }

    fun setClockTypeface(typeface: Typeface) {
        clockTypeface = typeface
        primaryTextPaint.typeface = typeface
        secondaryTextPaint.typeface = typeface
        accentTextPaint.typeface = typeface
        outlineTextPaint.typeface = typeface
        invalidate()
    }

    fun refreshTime() {
        refreshTimeInternal(requestRelayout = true)
    }

    private fun refreshTimeInternal(requestRelayout: Boolean) {
        val prevHasWordLine2 = hasWordLine2
        calendar.timeInMillis = System.currentTimeMillis()
        updateTimeFields()
        if (requestRelayout && currentStyle == ClockStyle.WORD_CLOCK && prevHasWordLine2 != hasWordLine2) {
            requestLayout()
        }
        invalidate()
    }

    private fun updateTimeFields() {
        hour24 = calendar.get(Calendar.HOUR_OF_DAY)
        hour12 = hour24 % 12
        if (hour12 == 0) hour12 = 12
        minute = calendar.get(Calendar.MINUTE)
        dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)

        hourStr = TWO_DIGITS[hour24]
        minuteStr = TWO_DIGITS[minute]
        fullTimeStr = FULL_TIME_CACHE_KEY_OR_BUILD(hour24, minute)

        digit0 = hour24 / 10
        digit1 = hour24 % 10
        digit2 = minute / 10
        digit3 = minute % 10

        daySpacedStr = when (dayOfWeek) {
            Calendar.SUNDAY -> "D O M"
            Calendar.MONDAY -> "S E G"
            Calendar.TUESDAY -> "T E R"
            Calendar.WEDNESDAY -> "Q U A"
            Calendar.THURSDAY -> "Q U I"
            Calendar.FRIDAY -> "S E X"
            Calendar.SATURDAY -> "S Á B"
            else -> "S E G"
        }

        buildWordClockStrings(hour24, minute)
    }

    private fun FULL_TIME_CACHE_KEY_OR_BUILD(h: Int, m: Int): String {
        wordBuilder.setLength(0)
        wordBuilder.append(TWO_DIGITS[h]).append(':').append(TWO_DIGITS[m])
        return wordBuilder.toString()
    }

    private fun buildWordClockStrings(h: Int, m: Int) {
        wordBuilder.setLength(0)
        when (h) {
            0 -> wordBuilder.append("meia-noite")
            12 -> wordBuilder.append("meio-dia")
            1 -> wordBuilder.append("uma")
            2 -> wordBuilder.append("duas")
            else -> wordBuilder.append(PT_NUMBERS[h])
        }
        if (m == 0 && h != 0 && h != 12) {
            wordBuilder.append(if (h == 1) " hora" else " horas")
        }
        wordLine1 = wordBuilder.toString()

        if (m == 0) {
            wordLine2 = ""
            hasWordLine2 = false
        } else {
            wordBuilder.setLength(0)
            wordBuilder.append("e ").append(PT_NUMBERS[m])
            wordLine2 = wordBuilder.toString()
            hasWordLine2 = true
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        if (currentStyle == ClockStyle.HIDDEN) {
            setMeasuredDimension(0, 0)
            return
        }

        val desiredHeightDp = when (currentStyle) {
            ClockStyle.MINIMAL_HUD -> 76f
            ClockStyle.CONDENSED_TALL -> 104f
            ClockStyle.EDITORIAL_DAY -> 84f
            ClockStyle.STACKED -> 118f
            ClockStyle.MINIMAL_ANALOG -> 140f
            ClockStyle.COMPACT -> 44f
            ClockStyle.DOT_MATRIX -> 76f
            ClockStyle.HOLLOW_OUTLINE -> 84f
            ClockStyle.WORD_CLOCK -> if (hasWordLine2) 78f else 52f
            ClockStyle.SPLIT_FLAP -> 94f
            ClockStyle.CONCENTRIC_ARC -> 144f
            ClockStyle.BINARY_DOTS -> 78f
            ClockStyle.HIDDEN -> 0f
        }

        val desiredWidthDp = when (currentStyle) {
            ClockStyle.MINIMAL_ANALOG -> 140f
            ClockStyle.CONCENTRIC_ARC -> 144f
            ClockStyle.SPLIT_FLAP -> 188f
            else -> 260f
        }

        val desiredW = (desiredWidthDp * density).toInt() + paddingLeft + paddingRight
        val desiredH = (desiredHeightDp * density).toInt() + paddingTop + paddingBottom

        val width = resolveSize(desiredW, widthMeasureSpec)
        val height = resolveSize(desiredH, heightMeasureSpec)
        setMeasuredDimension(width, height)
    }

    override fun onDraw(canvas: Canvas) {
        if (currentStyle == ClockStyle.HIDDEN || width == 0 || height == 0) return

        val contentLeft = paddingLeft.toFloat()
        val contentTop = paddingTop.toFloat()
        val contentWidth = (width - paddingLeft - paddingRight).toFloat()
        val contentHeight = (height - paddingTop - paddingBottom).toFloat()
        if (contentWidth <= 0f || contentHeight <= 0f) return

        val cy = contentTop + contentHeight * 0.5f

        when (currentStyle) {
            ClockStyle.MINIMAL_HUD -> drawMinimalHud(canvas, contentLeft, cy)
            ClockStyle.CONDENSED_TALL -> drawCondensedTall(canvas, contentLeft, cy)
            ClockStyle.EDITORIAL_DAY -> drawEditorialDay(canvas, contentLeft, cy)
            ClockStyle.STACKED -> drawStacked(canvas, contentLeft, cy)
            ClockStyle.MINIMAL_ANALOG -> drawMinimalAnalog(canvas, contentLeft, cy, contentWidth, contentHeight)
            ClockStyle.COMPACT -> drawCompact(canvas, contentLeft, cy)
            ClockStyle.DOT_MATRIX -> drawDotMatrix(canvas, contentLeft, cy, contentWidth, contentHeight)
            ClockStyle.HOLLOW_OUTLINE -> drawHollowOutline(canvas, contentLeft, cy)
            ClockStyle.WORD_CLOCK -> drawWordClock(canvas, contentLeft, cy)
            ClockStyle.SPLIT_FLAP -> drawSplitFlap(canvas, contentLeft, cy, contentWidth, contentHeight)
            ClockStyle.CONCENTRIC_ARC -> drawConcentricArc(canvas, contentLeft, cy, contentWidth, contentHeight)
            ClockStyle.BINARY_DOTS -> drawBinaryDots(canvas, contentLeft, cy, contentWidth, contentHeight)
            ClockStyle.HIDDEN -> Unit
        }
    }

    private fun drawMinimalHud(canvas: Canvas, contentLeft: Float, cy: Float) {
        primaryTextPaint.textSize = 50f * scaledDensity
        primaryTextPaint.textScaleX = 1f
        accentTextPaint.textSize = 50f * scaledDensity
        accentTextPaint.textScaleX = 1f

        val hourW = primaryTextPaint.measureText(hourStr)
        val colonW = accentTextPaint.measureText(colonStr)

        val baseline = cy - (primaryTextPaint.ascent() + primaryTextPaint.descent()) * 0.5f - 4f * density

        canvas.drawText(hourStr, contentLeft, baseline, primaryTextPaint)
        canvas.drawText(colonStr, contentLeft + hourW, baseline, accentTextPaint)
        canvas.drawText(minuteStr, contentLeft + hourW + colonW, baseline, primaryTextPaint)

        // Small Aincrad HUD accent bar aligned to left
        fillPaint.color = accentColor
        val barW = 22f * density
        val barH = 2.5f * density
        val barTop = baseline + 10f * density
        tempRectF.set(contentLeft, barTop, contentLeft + barW, barTop + barH)
        canvas.drawRoundRect(tempRectF, barH * 0.5f, barH * 0.5f, fillPaint)
    }

    private fun drawCondensedTall(canvas: Canvas, contentLeft: Float, cy: Float) {
        primaryTextPaint.textSize = 68f * scaledDensity
        primaryTextPaint.textScaleX = 0.76f
        accentTextPaint.textSize = 68f * scaledDensity
        accentTextPaint.textScaleX = 0.76f

        val gap = 14f * density
        val hourW = primaryTextPaint.measureText(hourStr)
        val baseline = cy - (primaryTextPaint.ascent() + primaryTextPaint.descent()) * 0.5f

        canvas.drawText(hourStr, contentLeft, baseline, primaryTextPaint)
        canvas.drawText(minuteStr, contentLeft + hourW + gap, baseline, accentTextPaint)

        // Center dot separator
        fillPaint.color = secondaryColor
        canvas.drawCircle(contentLeft + hourW + gap * 0.5f, cy, 2.5f * density, fillPaint)

        primaryTextPaint.textScaleX = 1f
        accentTextPaint.textScaleX = 1f
    }

    private fun drawEditorialDay(canvas: Canvas, contentLeft: Float, cy: Float) {
        accentTextPaint.textSize = 13f * scaledDensity
        accentTextPaint.textScaleX = 1f
        primaryTextPaint.textSize = 46f * scaledDensity
        primaryTextPaint.textScaleX = 1f

        val dayW = accentTextPaint.measureText(daySpacedStr)
        val barW = 2.5f * density
        val gap1 = 12f * density
        val gap2 = 14f * density

        val dayBaseline = cy - (accentTextPaint.ascent() + accentTextPaint.descent()) * 0.5f
        canvas.drawText(daySpacedStr, contentLeft, dayBaseline, accentTextPaint)

        val barX = contentLeft + dayW + gap1
        val barH = 34f * density
        fillPaint.color = accentColor
        tempRectF.set(barX, cy - barH * 0.5f, barX + barW, cy + barH * 0.5f)
        canvas.drawRoundRect(tempRectF, barW * 0.5f, barW * 0.5f, fillPaint)

        val timeBaseline = cy - (primaryTextPaint.ascent() + primaryTextPaint.descent()) * 0.5f
        canvas.drawText(fullTimeStr, barX + barW + gap2, timeBaseline, primaryTextPaint)
    }

    private fun drawStacked(canvas: Canvas, contentLeft: Float, cy: Float) {
        primaryTextPaint.textSize = 44f * scaledDensity
        primaryTextPaint.textScaleX = 1f
        accentTextPaint.textSize = 44f * scaledDensity
        accentTextPaint.textScaleX = 1f

        val lineGap = 4f * density
        primaryTextPaint.getTextBounds(hourStr, 0, hourStr.length, textBounds)
        val digitH = textBounds.height().toFloat()

        val topBaseline = cy - lineGap * 0.5f - 2f * density
        val bottomBaseline = cy + lineGap * 0.5f + digitH + 2f * density

        canvas.drawText(hourStr, contentLeft, topBaseline, primaryTextPaint)
        canvas.drawText(minuteStr, contentLeft, bottomBaseline, accentTextPaint)
    }

    private fun drawMinimalAnalog(
        canvas: Canvas,
        contentLeft: Float,
        cy: Float,
        contentWidth: Float,
        contentHeight: Float
    ) {
        val radius = min(contentWidth, contentHeight) * 0.5f - 6f * density
        if (radius <= 0f) return
        val cx = contentLeft + radius + 2f * density

        // Outer ring
        strokePaint.color = subtleTrackColor
        strokePaint.strokeWidth = 1.6f * density
        canvas.drawCircle(cx, cy, radius, strokePaint)

        // 12 hour ticks
        val innerTickMajor = radius - 10f * density
        val innerTickMinor = radius - 6f * density
        val outerTick = radius - 2f * density

        for (i in 0 until 12) {
            val angleRad = Math.toRadians((i * 30 - 90).toDouble())
            val cosA = cos(angleRad).toFloat()
            val sinA = sin(angleRad).toFloat()
            val isMajor = (i % 3 == 0)

            strokePaint.color = if (isMajor) primaryColor else dimSecondaryColor
            strokePaint.strokeWidth = if (isMajor) 2.2f * density else 1.2f * density
            val startR = if (isMajor) innerTickMajor else innerTickMinor

            canvas.drawLine(
                cx + startR * cosA,
                cy + startR * sinA,
                cx + outerTick * cosA,
                cy + outerTick * sinA,
                strokePaint
            )
        }

        // Hour hand
        val hourAngleRad = Math.toRadians(((hour12 + minute / 60f) * 30f - 90f).toDouble())
        strokePaint.color = primaryColor
        strokePaint.strokeWidth = 3.2f * density
        val hourLen = radius * 0.52f
        canvas.drawLine(
            cx,
            cy,
            cx + hourLen * cos(hourAngleRad).toFloat(),
            cy + hourLen * sin(hourAngleRad).toFloat(),
            strokePaint
        )

        // Minute hand
        val minAngleRad = Math.toRadians((minute * 6f - 90f).toDouble())
        strokePaint.color = accentColor
        strokePaint.strokeWidth = 2.0f * density
        val minLen = radius * 0.76f
        canvas.drawLine(
            cx,
            cy,
            cx + minLen * cos(minAngleRad).toFloat(),
            cy + minLen * sin(minAngleRad).toFloat(),
            strokePaint
        )

        // Center pivot
        fillPaint.color = accentColor
        canvas.drawCircle(cx, cy, 3.5f * density, fillPaint)
    }

    private fun drawCompact(canvas: Canvas, contentLeft: Float, cy: Float) {
        primaryTextPaint.textSize = 24f * scaledDensity
        primaryTextPaint.textScaleX = 1f
        val baseline = cy - (primaryTextPaint.ascent() + primaryTextPaint.descent()) * 0.5f
        canvas.drawText(fullTimeStr, contentLeft, baseline, primaryTextPaint)
    }

    private fun drawDotMatrix(
        canvas: Canvas,
        contentLeft: Float,
        cy: Float,
        contentWidth: Float,
        contentHeight: Float
    ) {
        // 4 digits (5 cols each = 20) + 1 colon (2 cols) + 4 gaps (1 col each = 4) => 26 cols, 7 rows
        val totalCols = 26
        val totalRows = 7
        val cellByW = contentWidth / (totalCols + 1f)
        val cellByH = contentHeight / (totalRows + 1f)
        val cell = min(cellByW, cellByH)
        val dotRadius = cell * 0.36f

        val gridH = totalRows * cell
        val startX = contentLeft + dotRadius
        val startY = cy - gridH * 0.5f + cell * 0.5f

        drawMatrixGlyph(canvas, DIGIT_MATRIX[digit0], startX, startY, cell, dotRadius, primaryColor)
        drawMatrixGlyph(canvas, DIGIT_MATRIX[digit1], startX + 6f * cell, startY, cell, dotRadius, primaryColor)
        drawColonMatrix(canvas, startX + 12f * cell, startY, cell, dotRadius)
        drawMatrixGlyph(canvas, DIGIT_MATRIX[digit2], startX + 15f * cell, startY, cell, dotRadius, primaryColor)
        drawMatrixGlyph(canvas, DIGIT_MATRIX[digit3], startX + 21f * cell, startY, cell, dotRadius, primaryColor)
    }

    private fun drawMatrixGlyph(
        canvas: Canvas,
        glyph: Array<IntArray>,
        startX: Float,
        startY: Float,
        cell: Float,
        dotRadius: Float,
        activeColor: Int
    ) {
        for (row in 0 until 7) {
            val rowBits = glyph[row]
            val py = startY + row * cell
            for (col in 0 until 5) {
                fillPaint.color = if (rowBits[col] == 1) activeColor else dimSecondaryColor
                canvas.drawCircle(startX + col * cell, py, dotRadius, fillPaint)
            }
        }
    }

    private fun drawColonMatrix(
        canvas: Canvas,
        startX: Float,
        startY: Float,
        cell: Float,
        dotRadius: Float
    ) {
        for (row in 0 until 7) {
            val isLit = (row == 2 || row == 4)
            val py = startY + row * cell
            fillPaint.color = if (isLit) accentColor else dimSecondaryColor
            canvas.drawCircle(startX + cell * 0.5f, py, dotRadius, fillPaint)
        }
    }

    private fun drawHollowOutline(canvas: Canvas, contentLeft: Float, cy: Float) {
        outlineTextPaint.textSize = 56f * scaledDensity
        outlineTextPaint.strokeWidth = 2.6f * density
        outlineTextPaint.color = primaryColor
        val baseline = cy - (outlineTextPaint.ascent() + outlineTextPaint.descent()) * 0.5f
        canvas.drawText(fullTimeStr, contentLeft, baseline, outlineTextPaint)
    }

    private fun drawWordClock(canvas: Canvas, contentLeft: Float, cy: Float) {
        primaryTextPaint.textSize = 23f * scaledDensity
        primaryTextPaint.textScaleX = 1f
        accentTextPaint.textSize = 21f * scaledDensity
        accentTextPaint.textScaleX = 1f

        if (!hasWordLine2) {
            val baseline = cy - (primaryTextPaint.ascent() + primaryTextPaint.descent()) * 0.5f
            canvas.drawText(wordLine1, contentLeft, baseline, primaryTextPaint)
        } else {
            val lineGap = 6f * density
            val line1H = primaryTextPaint.descent() - primaryTextPaint.ascent()
            val line2H = accentTextPaint.descent() - accentTextPaint.ascent()
            val totalH = line1H + lineGap + line2H
            val topY = cy - totalH * 0.5f

            val baseline1 = topY - primaryTextPaint.ascent()
            val baseline2 = topY + line1H + lineGap - accentTextPaint.ascent()

            canvas.drawText(wordLine1, contentLeft, baseline1, primaryTextPaint)
            canvas.drawText(wordLine2, contentLeft, baseline2, accentTextPaint)
        }
    }

    private fun drawSplitFlap(
        canvas: Canvas,
        contentLeft: Float,
        cy: Float,
        contentWidth: Float,
        contentHeight: Float
    ) {
        val gap = 10f * density
        val maxCardW = 78f * density
        val cardW = min(maxCardW, (contentWidth - gap - 8f * density) * 0.5f)
        val cardH = min(74f * density, contentHeight - 8f * density)
        val corner = 10f * density

        val leftX = contentLeft
        val rightX = contentLeft + cardW + gap
        val topY = cy - cardH * 0.5f
        val bottomY = cy + cardH * 0.5f

        leftCardRect.set(leftX, topY, leftX + cardW, bottomY)
        rightCardRect.set(rightX, topY, rightX + cardW, bottomY)

        // Card backgrounds
        fillPaint.color = flapCardColor
        canvas.drawRoundRect(leftCardRect, corner, corner, fillPaint)
        canvas.drawRoundRect(rightCardRect, corner, corner, fillPaint)

        // Subtle borders
        strokePaint.color = flapBorderColor
        strokePaint.strokeWidth = 1f * density
        canvas.drawRoundRect(leftCardRect, corner, corner, strokePaint)
        canvas.drawRoundRect(rightCardRect, corner, corner, strokePaint)

        // Digits centered inside each card
        primaryTextPaint.textSize = 40f * scaledDensity
        primaryTextPaint.textScaleX = 1f
        primaryTextPaint.textAlign = Paint.Align.CENTER
        val baseline = cy - (primaryTextPaint.ascent() + primaryTextPaint.descent()) * 0.5f
        canvas.drawText(hourStr, leftCardRect.centerX(), baseline, primaryTextPaint)
        canvas.drawText(minuteStr, rightCardRect.centerX(), baseline, primaryTextPaint)
        primaryTextPaint.textAlign = Paint.Align.LEFT

        // Horizontal split-flap divider lines
        strokePaint.color = flapDividerColor
        strokePaint.strokeWidth = 2f * density
        canvas.drawLine(leftCardRect.left, cy, leftCardRect.right, cy, strokePaint)
        canvas.drawLine(rightCardRect.left, cy, rightCardRect.right, cy, strokePaint)
    }

    private fun drawConcentricArc(
        canvas: Canvas,
        contentLeft: Float,
        cy: Float,
        contentWidth: Float,
        contentHeight: Float
    ) {
        val outerR = min(contentWidth, contentHeight) * 0.5f - 8f * density
        val innerR = outerR - 11f * density
        if (innerR <= 0f) return
        val cx = contentLeft + outerR + 3f * density

        outerArcRect.set(cx - outerR, cy - outerR, cx + outerR, cy + outerR)
        innerArcRect.set(cx - innerR, cy - innerR, cx + innerR, cy + innerR)

        // Minute ring (outer)
        strokePaint.strokeWidth = 4.5f * density
        strokePaint.color = subtleTrackColor
        canvas.drawArc(outerArcRect, 0f, 360f, false, strokePaint)

        val minuteSweep = (minute / 60f) * 360f
        if (minuteSweep > 0f) {
            strokePaint.color = accentColor
            canvas.drawArc(outerArcRect, -90f, minuteSweep, false, strokePaint)
        }

        // Hour ring (inner)
        strokePaint.strokeWidth = 4.5f * density
        strokePaint.color = subtleTrackColor
        canvas.drawArc(innerArcRect, 0f, 360f, false, strokePaint)

        val hourSweep = ((hour12 + minute / 60f) / 12f) * 360f
        if (hourSweep > 0f) {
            strokePaint.color = primaryColor
            canvas.drawArc(innerArcRect, -90f, hourSweep, false, strokePaint)
        }

        // Center digital readout
        primaryTextPaint.textSize = 22f * scaledDensity
        primaryTextPaint.textScaleX = 1f
        primaryTextPaint.textAlign = Paint.Align.CENTER
        val baseline = cy - (primaryTextPaint.ascent() + primaryTextPaint.descent()) * 0.5f
        canvas.drawText(fullTimeStr, cx, baseline, primaryTextPaint)
        primaryTextPaint.textAlign = Paint.Align.LEFT
    }

    private fun drawBinaryDots(
        canvas: Canvas,
        contentLeft: Float,
        cy: Float,
        contentWidth: Float,
        contentHeight: Float
    ) {
        // 2 rows: top = 5 bits for hour (0..23), bottom = 6 bits for minute (0..59)
        val maxCols = 6
        val spacing = min(contentWidth / (maxCols + 1f), contentHeight * 0.42f)
        val dotRadius = spacing * 0.28f
        val rowOffset = spacing * 0.55f
        val startX = contentLeft + dotRadius

        val hourBitsCount = 5
        val hourY = cy - rowOffset
        for (i in 0 until hourBitsCount) {
            val bitIndex = hourBitsCount - 1 - i
            val isOn = ((hour24 shr bitIndex) and 1) == 1
            fillPaint.color = if (isOn) accentColor else dimSecondaryColor
            canvas.drawCircle(startX + i * spacing, hourY, dotRadius, fillPaint)
        }

        val minBitsCount = 6
        val minY = cy + rowOffset
        for (i in 0 until minBitsCount) {
            val bitIndex = minBitsCount - 1 - i
            val isOn = ((minute shr bitIndex) and 1) == 1
            fillPaint.color = if (isOn) accentColor else dimSecondaryColor
            canvas.drawCircle(startX + i * spacing, minY, dotRadius, fillPaint)
        }
    }

    private fun applyAlpha(color: Int, factor: Float): Int {
        val alpha = (Color.alpha(color) * factor).toInt().coerceIn(0, 255)
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color))
    }

    companion object {
        private val TWO_DIGITS = Array(60) { i ->
            if (i < 10) "0$i" else i.toString()
        }

        private val PT_NUMBERS = arrayOf(
            "zero", "um", "dois", "três", "quatro", "cinco", "seis", "sete", "oito", "nove",
            "dez", "onze", "doze", "treze", "quatorze", "quinze", "dezesseis", "dezessete", "dezoito", "dezenove",
            "vinte", "vinte e um", "vinte e dois", "vinte e três", "vinte e quatro",
            "vinte e cinco", "vinte e seis", "vinte e sete", "vinte e oito", "vinte e nove",
            "trinta", "trinta e um", "trinta e dois", "trinta e três", "trinta e quatro",
            "trinta e cinco", "trinta e seis", "trinta e sete", "trinta e oito", "trinta e nove",
            "quarenta", "quarenta e um", "quarenta e dois", "quarenta e três", "quarenta e quatro",
            "quarenta e cinco", "quarenta e seis", "quarenta e sete", "quarenta e oito", "quarenta e nove",
            "cinquenta", "cinquenta e um", "cinquenta e dois", "cinquenta e três", "cinquenta e quatro",
            "cinquenta e cinco", "cinquenta e seis", "cinquenta e sete", "cinquenta e oito", "cinquenta e nove"
        )

        // 5x7 dot matrix patterns for digits 0..9
        private val DIGIT_MATRIX: Array<Array<IntArray>> = arrayOf(
            // 0
            arrayOf(
                intArrayOf(0, 1, 1, 1, 0),
                intArrayOf(1, 0, 0, 0, 1),
                intArrayOf(1, 0, 0, 1, 1),
                intArrayOf(1, 0, 1, 0, 1),
                intArrayOf(1, 1, 0, 0, 1),
                intArrayOf(1, 0, 0, 0, 1),
                intArrayOf(0, 1, 1, 1, 0)
            ),
            // 1
            arrayOf(
                intArrayOf(0, 0, 1, 0, 0),
                intArrayOf(0, 1, 1, 0, 0),
                intArrayOf(0, 0, 1, 0, 0),
                intArrayOf(0, 0, 1, 0, 0),
                intArrayOf(0, 0, 1, 0, 0),
                intArrayOf(0, 0, 1, 0, 0),
                intArrayOf(0, 1, 1, 1, 0)
            ),
            // 2
            arrayOf(
                intArrayOf(0, 1, 1, 1, 0),
                intArrayOf(1, 0, 0, 0, 1),
                intArrayOf(0, 0, 0, 0, 1),
                intArrayOf(0, 0, 1, 1, 0),
                intArrayOf(0, 1, 0, 0, 0),
                intArrayOf(1, 0, 0, 0, 0),
                intArrayOf(1, 1, 1, 1, 1)
            ),
            // 3
            arrayOf(
                intArrayOf(1, 1, 1, 1, 0),
                intArrayOf(0, 0, 0, 0, 1),
                intArrayOf(0, 0, 0, 0, 1),
                intArrayOf(0, 1, 1, 1, 0),
                intArrayOf(0, 0, 0, 0, 1),
                intArrayOf(0, 0, 0, 0, 1),
                intArrayOf(1, 1, 1, 1, 0)
            ),
            // 4
            arrayOf(
                intArrayOf(0, 0, 0, 1, 0),
                intArrayOf(0, 0, 1, 1, 0),
                intArrayOf(0, 1, 0, 1, 0),
                intArrayOf(1, 0, 0, 1, 0),
                intArrayOf(1, 1, 1, 1, 1),
                intArrayOf(0, 0, 0, 1, 0),
                intArrayOf(0, 0, 0, 1, 0)
            ),
            // 5
            arrayOf(
                intArrayOf(1, 1, 1, 1, 1),
                intArrayOf(1, 0, 0, 0, 0),
                intArrayOf(1, 1, 1, 1, 0),
                intArrayOf(0, 0, 0, 0, 1),
                intArrayOf(0, 0, 0, 0, 1),
                intArrayOf(1, 0, 0, 0, 1),
                intArrayOf(0, 1, 1, 1, 0)
            ),
            // 6
            arrayOf(
                intArrayOf(0, 0, 1, 1, 0),
                intArrayOf(0, 1, 0, 0, 0),
                intArrayOf(1, 0, 0, 0, 0),
                intArrayOf(1, 1, 1, 1, 0),
                intArrayOf(1, 0, 0, 0, 1),
                intArrayOf(1, 0, 0, 0, 1),
                intArrayOf(0, 1, 1, 1, 0)
            ),
            // 7
            arrayOf(
                intArrayOf(1, 1, 1, 1, 1),
                intArrayOf(0, 0, 0, 0, 1),
                intArrayOf(0, 0, 0, 1, 0),
                intArrayOf(0, 0, 1, 0, 0),
                intArrayOf(0, 1, 0, 0, 0),
                intArrayOf(0, 1, 0, 0, 0),
                intArrayOf(0, 1, 0, 0, 0)
            ),
            // 8
            arrayOf(
                intArrayOf(0, 1, 1, 1, 0),
                intArrayOf(1, 0, 0, 0, 1),
                intArrayOf(1, 0, 0, 0, 1),
                intArrayOf(0, 1, 1, 1, 0),
                intArrayOf(1, 0, 0, 0, 1),
                intArrayOf(1, 0, 0, 0, 1),
                intArrayOf(0, 1, 1, 1, 0)
            ),
            // 9
            arrayOf(
                intArrayOf(0, 1, 1, 1, 0),
                intArrayOf(1, 0, 0, 0, 1),
                intArrayOf(1, 0, 0, 0, 1),
                intArrayOf(0, 1, 1, 1, 1),
                intArrayOf(0, 0, 0, 0, 1),
                intArrayOf(0, 0, 0, 1, 0),
                intArrayOf(0, 1, 1, 0, 0)
            )
        )
    }
}
