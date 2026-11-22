package com.studycompanion.domain.models

enum class FocusStatus(val code: Int) {
    RUNNING(0),
    PAUSED(1),
    COMPLETED(2),
    CANCELLED(3);

    companion object {
        fun fromCode(code: Int): FocusStatus =
            entries.firstOrNull { it.code == code } ?: RUNNING
    }
}