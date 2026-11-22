package com.studycompanion.ui.common

import android.graphics.Color

/** Gives every subject a steady color, so a subject looks the same everywhere in the app. */
object SubjectColors {
    private val palette = intArrayOf(
        Color.parseColor("#10B981"),
        Color.parseColor("#3B82F6"),
        Color.parseColor("#8B5CF6"),
        Color.parseColor("#F59E0B"),
        Color.parseColor("#EF4444"),
        Color.parseColor("#14B8A6"),
        Color.parseColor("#EC4899"),
        Color.parseColor("#6366F1")
    )

    private val none = Color.parseColor("#94A3B8")

    fun forId(subjectId: Long?): Int =
        if (subjectId == null) none else palette[(subjectId % palette.size).toInt()]
}
