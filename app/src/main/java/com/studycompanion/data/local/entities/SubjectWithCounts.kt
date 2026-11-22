package com.studycompanion.data.local.entities

import androidx.room.Embedded

data class SubjectWithCounts(
    @Embedded val subject: SubjectEntity,
    val totalTopics: Int,
    val completedTopics: Int
) {
    val progressPercent: Int
        get() = if (totalTopics == 0) 0 else completedTopics * 100 / totalTopics
}