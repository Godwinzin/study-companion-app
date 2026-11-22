package com.studycompanion.domain.models

enum class AssessmentStatus(val code: Int) {
    UPCOMING(0),
    DONE(1);

    companion object {
        fun fromCode(code: Int): AssessmentStatus = entries.firstOrNull { it.code == code } ?: UPCOMING
    }
}