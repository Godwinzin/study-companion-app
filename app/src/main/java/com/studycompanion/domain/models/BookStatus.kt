package com.studycompanion.domain.models

enum class BookStatus(val code: Int) {
    READING(0),
    FINISHED(1);

    companion object {
        fun fromCode(code: Int): BookStatus = entries.firstOrNull { it.code == code } ?: READING
    }
}