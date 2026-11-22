package com.studycompanion.ui.notes

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.GridLayout
import android.widget.ScrollView
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.studycompanion.R

object ColorPicker {

    /** Solid colors that stay readable on both the light and the dark theme. */
    val TEXT_COLORS = intArrayOf(
        0xFFE5484D.toInt(), 0xFFF76B15.toInt(), 0xFFC99A00.toInt(), 0xFF30A46C.toInt(), 0xFF12A594.toInt(),
        0xFF3E63DD.toInt(), 0xFF5B5CE2.toInt(), 0xFF8E4EC6.toInt(), 0xFFD6409F.toInt(), 0xFF8B8D98.toInt()
    )

    /** See-through colors, so the text on top stays readable in both themes. */
    val HIGHLIGHT_COLORS = intArrayOf(
        0x66FFD60A, 0x6634C759, 0x660A84FF, 0x66FF2D55, 0x66FF9F0A, 0x66BF5AF2
    )

    fun show(context: Context, title: String, colors: IntArray, onPick: (Int?) -> Unit) {
        val density = context.resources.displayMetrics.density
        val size = (38 * density).toInt()
        val margin = (4 * density).toInt()

        val grid = GridLayout(context).apply { columnCount = 5 }

        // Scrollable, so a longer palette still fits on a small screen.
        val scroll = ScrollView(context).apply {
            setPadding((16 * density).toInt(), (8 * density).toInt(), (16 * density).toInt(), 0)
            addView(grid)
        }

        lateinit var dialog: AlertDialog
        colors.forEach { color ->
            val swatch = View(context).apply {
                layoutParams = GridLayout.LayoutParams().apply {
                    width = size
                    height = size
                    setMargins(margin, margin, margin, margin)
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(color)
                    setStroke((1 * density).toInt(), 0x33808080)
                }
                setOnClickListener {
                    dialog.dismiss()
                    onPick(color)
                }
            }
            grid.addView(swatch)
        }

        dialog = MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setView(scroll)
            .setNegativeButton(R.string.cancel, null)
            .setNeutralButton(R.string.note_color_remove) { _, _ -> onPick(null) }
            .create()
        dialog.show()
    }
}