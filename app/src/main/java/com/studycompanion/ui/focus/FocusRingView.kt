package com.studycompanion.ui.focus

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.util.AttributeSet
import android.view.View
import com.google.android.material.color.MaterialColors
import kotlin.math.min

/** A thick ring that shows how much of the timer is left, with a gradient on the filled part. */
class FocusRingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private val density = resources.displayMetrics.density
    private val strokeWidth = 14 * density
    private val rect = RectF()

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = this@FocusRingView.strokeWidth
        color = MaterialColors.getColor(this@FocusRingView, com.google.android.material.R.attr.colorOutlineVariant)
    }
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = this@FocusRingView.strokeWidth
        strokeCap = Paint.Cap.ROUND
    }

    /** 0f to 1f: the part of the ring that is filled. */
    var fraction: Float = 1f
        set(value) {
            val clamped = value.coerceIn(0f, 1f)
            if (clamped != field) {
                field = clamped
                invalidate()
            }
        }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val wanted = (260 * density).toInt()
        val size = min(
            resolveSize(wanted, widthMeasureSpec),
            resolveSize(wanted, heightMeasureSpec)
        )
        setMeasuredDimension(size, size)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val inset = strokeWidth / 2 + paddingLeft
        rect.set(inset, inset, w - inset, h - inset)
        arcPaint.shader = SweepGradient(
            w / 2f, h / 2f,
            intArrayOf(0xFF4F46E5.toInt(), 0xFF6E6FF3.toInt(), 0xFF14B8A6.toInt(), 0xFF4F46E5.toInt()),
            floatArrayOf(0f, 0.4f, 0.8f, 1f)
        ).also { gradient ->
            // Start at 12 o'clock.
            val matrix = android.graphics.Matrix()
            matrix.postRotate(-90f, w / 2f, h / 2f)
            gradient.setLocalMatrix(matrix)
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawArc(rect, 0f, 360f, false, trackPaint)
        if (fraction > 0f) {
            canvas.drawArc(rect, -90f, 360f * fraction, false, arcPaint)
        }
    }
}
