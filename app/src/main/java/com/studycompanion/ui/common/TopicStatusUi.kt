package com.studycompanion.ui.common

import androidx.annotation.ColorRes
import androidx.annotation.StringRes
import com.studycompanion.R
import com.studycompanion.domain.models.TopicStatus

@StringRes
fun TopicStatus.labelRes(): Int = when (this) {
    TopicStatus.NOT_STARTED -> R.string.status_not_started
    TopicStatus.IN_PROGRESS -> R.string.status_in_progress
    TopicStatus.COMPLETED -> R.string.status_completed
}

@ColorRes
fun TopicStatus.accentRes(): Int = when (this) {
    TopicStatus.NOT_STARTED -> R.color.sc_text_secondary
    TopicStatus.IN_PROGRESS -> R.color.accent_reminders
    TopicStatus.COMPLETED -> R.color.accent_flashcards
}