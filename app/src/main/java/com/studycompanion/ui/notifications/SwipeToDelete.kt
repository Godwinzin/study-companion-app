package com.studycompanion.ui.notifications

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.RecyclerView
import com.studycompanion.R

/** Swipe either way to delete; a red background with a bin icon and "Delete" follows the finger. */
class SwipeToDelete(
    context: Context,
    private val onDelete: (position: Int) -> Unit
) : ItemTouchHelper.SimpleCallback(0, ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT) {

    private val density = context.resources.displayMetrics.density
    private val label = context.getString(R.string.notifications_delete)
    private val icon = ContextCompat.getDrawable(context, R.drawable.ic_delete)!!.mutate().apply {
        setTint(0xFFFFFFFF.toInt())
    }
    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.sc_error) }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        textSize = 14f * density
        isFakeBoldText = true
    }
    private val rect = RectF()

    override fun onMove(
        recyclerView: RecyclerView,
        viewHolder: RecyclerView.ViewHolder,
        target: RecyclerView.ViewHolder
    ) = false

    override fun onSwiped(viewHolder: RecyclerView.ViewHolder, direction: Int) {
        val position = viewHolder.bindingAdapterPosition
        if (position != RecyclerView.NO_POSITION) onDelete(position)
    }

    override fun onChildDraw(
        c: Canvas,
        recyclerView: RecyclerView,
        viewHolder: RecyclerView.ViewHolder,
        dX: Float,
        dY: Float,
        actionState: Int,
        isCurrentlyActive: Boolean
    ) {
        val item = viewHolder.itemView
        if (dX != 0f) {
            // The red area covers exactly the part of the card the finger has uncovered.
            if (dX > 0) rect.set(item.left.toFloat(), item.top.toFloat(), item.left + dX, item.bottom.toFloat())
            else rect.set(item.right + dX, item.top.toFloat(), item.right.toFloat(), item.bottom.toFloat())
            c.drawRect(rect, backgroundPaint)

            val iconSize = (24 * density).toInt()
            val pad = (20 * density).toInt()
            val textWidth = textPaint.measureText(label)
            val contentWidth = iconSize + 8 * density + textWidth
            // Only draw the icon and word once enough red is showing to hold them.
            if (kotlin.math.abs(dX) > contentWidth + pad * 2) {
                val centerY = (item.top + item.bottom) / 2
                val iconTop = centerY - iconSize / 2
                val startX = if (dX > 0) item.left + pad else (item.right - pad - contentWidth).toInt()
                icon.setBounds(startX, iconTop, startX + iconSize, iconTop + iconSize)
                icon.draw(c)
                val textY = centerY - (textPaint.descent() + textPaint.ascent()) / 2
                c.drawText(label, startX + iconSize + 8 * density, textY, textPaint)
            }
        }
        super.onChildDraw(c, recyclerView, viewHolder, dX, dY, actionState, isCurrentlyActive)
    }
}
