package com.studycompanion.domain.models

enum class SessionStatus(val code: Int) {
    PLANNED(0),
    COMPLETED(1),
    MISSED(2);

    companion object {
        fun fromCode(code: Int): SessionStatus =
            entries.firstOrNull { it.code == code } ?: PLANNED
    }
}