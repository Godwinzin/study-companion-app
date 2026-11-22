package com.studycompanion.domain.models

enum class RepeatRule(val code: Int) {
    NONE(0),
    DAILY(1),
    WEEKLY(2);

    companion object {
        fun fromCode(code: Int): RepeatRule = entries.firstOrNull { it.code == code } ?: NONE
    }
}