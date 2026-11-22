package com.studycompanion.ui.common

import android.content.Context
import com.studycompanion.R

/** Turns a due time into the text shown on live countdowns. */
object CountdownFormat {

    /** Full ticking text, e.g. "3d 04h 12m 09s". Null once the time has passed. */
    fun live(context: Context, dueAt: Long, now: Long = System.currentTimeMillis()): String? {
        val left = (dueAt - now) / 1000
        if (left <= 0) return null
        val d = left / 86_400
        val h = left % 86_400 / 3_600
        val m = left % 3_600 / 60
        val s = left % 60
        return if (d > 0) context.getString(R.string.countdown_live_days, d, h, m, s)
        else context.getString(R.string.countdown_live_hours, h, m, s)
    }

    /** Short, minute-level text for the Home card, e.g. "12 days" or "5 h 20 m". */
    fun short(context: Context, dueAt: Long, now: Long = System.currentTimeMillis()): String {
        val minutes = (dueAt - now) / 60_000
        if (minutes <= 0) return context.getString(R.string.countdown_time_up)
        val d = minutes / 1_440
        val h = minutes % 1_440 / 60
        val m = minutes % 60
        return when {
            d >= 2 -> context.getString(R.string.countdown_short_days, d)
            d == 1L -> context.getString(R.string.countdown_short_day_hours, d, h)
            h > 0 -> context.getString(R.string.countdown_short_hours, h, m)
            else -> context.getString(R.string.countdown_short_minutes, m)
        }
    }
}
