package com.studycompanion.domain.models

enum class ReminderStatus(val code: Int) {
    SCHEDULED(0),
    FIRED(1),
    COMPLETED(2),
    SKIPPED(3);

    companion object {
        fun fromCode(code: Int): ReminderStatus =
            entries.firstOrNull { it.code == code } ?: SCHEDULED
    }
}