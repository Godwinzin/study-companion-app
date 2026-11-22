package com.studycompanion.domain.models

enum class AssessmentType(val code: Int) {
    CAT(0),
    EXAM(1),
    ASSIGNMENT(2),
    OTHER(3);

    companion object {
        fun fromCode(code: Int): AssessmentType = entries.firstOrNull { it.code == code } ?: CAT
    }
}