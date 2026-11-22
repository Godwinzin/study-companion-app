package com.studycompanion.data.local.entities

/** Light rows used by the Progress screen, so it does not load whole sessions. */
data class FocusLogRow(
    val startedAt: Long,
    val actualMinutes: Int,
    val subjectId: Long?
)
