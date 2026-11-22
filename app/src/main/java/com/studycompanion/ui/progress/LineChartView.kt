package com.studycompanion.ui.progress

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import com.studycompanion.R

/** A smooth line chart with a soft fill under the line, one point per day. */
class LineChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    class Point(val label: String, val value: Int, val highlight: Boolean)

    private var points: List<Point> = emptyList()
    private var showValues = true
    private var labelEvery = 1

    private val density = resources.displayMetrics.density
    private val primary = context.getColor(R.color.sc_primary)

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = primary
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = primary }
    private val dotHolePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.sc_surface) }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.sc_divider)
        strokeWidth = 1f * density
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = context.getColor(R.color.sc_text_secondary)
        textSize = 11f * density
        textAlign = Paint.Align.CENTER
    }

    private val line = Path()
    private val fill = Path()

    /** [showValues] writes the minutes above each point; [labelEvery] writes a label under every n-th point. */
    fun setPoints(points: List<Point>, showValues: Boolean, labelEvery: Int) {
        this.points = points
        this.showValues = showValues
        this.labelEvery = labelEvery.coerceAtLeast(1)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (points.isEmpty()) return

        val labelSpace = 22f * density
        val topSpace = 22f * density
        val sidePad = 14f * density
        val baseY = height - labelSpace
        val chartHeight = (baseY - topSpace).coerceAtLeast(1f)
        val maxValue = points.maxOf { it.value }.coerceAtLeast(1)

        // Three faint guide lines.
        for (i in 0..2) {
            val y = baseY - chartHeight * i / 2f
            canvas.drawLine(0f, y, width.toFloat(), y, gridPaint)
        }

        val usable = width - 2 * sidePad
        val step = if (points.size > 1) usable / (points.size - 1) else 0f
        val xs = FloatArray(points.size) { i -> if (points.size > 1) sidePad + step * i else width / 2f }
        val ys = FloatArray(points.size) { i -> baseY - chartHeight * points[i].value / maxValue }

        // Smooth curve through the points using cubic segments with horizontal handles.
        line.reset()
        line.moveTo(xs[0], ys[0])
        for (i in 1 until points.size) {
            val midX = (xs[i - 1] + xs[i]) / 2f
            line.cubicTo(midX, ys[i - 1], midX, ys[i], xs[i], ys[i])
        }
        fill.set(line)
        fill.lineTo(xs.last(), baseY)
        fill.lineTo(xs[0], baseY)
        fill.close()

        fillPaint.shader = LinearGradient(
            0f, topSpace, 0f, baseY,
            (primary and 0x00FFFFFF) or (0x55 shl 24),
            (primary and 0x00FFFFFF),
            Shader.TileMode.CLAMP
        )
        canvas.drawPath(fill, fillPaint)
        canvas.drawPath(line, linePaint)

        points.forEachIndexed { i, p ->
            // Dots: every point in the week view, only today in the month view.
            val drawDot = if (points.size <= 8) true else p.highlight
            if (drawDot) {
                canvas.drawCircle(xs[i], ys[i], 5f * density, dotPaint)
                canvas.drawCircle(xs[i], ys[i], 2.5f * density, dotHolePaint)
            }
            if (showValues && p.value > 0) {
                canvas.drawText(formatMinutes(p.value), xs[i], ys[i] - 10f * density, textPaint)
            }
            if (i % labelEvery == 0) {
                textPaint.isFakeBoldText = p.highlight
                canvas.drawText(p.label, xs[i], height - 5f * density, textPaint)
                textPaint.isFakeBoldText = false
            }
        }
    }

    private fun formatMinutes(minutes: Int): String =
        if (minutes >= 60) "${minutes / 60}h${if (minutes % 60 > 0) "${minutes % 60}" else ""}" else "${minutes}m"
}
