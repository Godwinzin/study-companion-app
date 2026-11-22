package com.studycompanion.domain.models

enum class TopicStatus(val code: Int) {
    NOT_STARTED(0),
    IN_PROGRESS(1),
    COMPLETED(2);

    companion object {
        fun fromCode(code: Int): TopicStatus = entries.firstOrNull { it.code == code } ?: NOT_STARTED
    }
}