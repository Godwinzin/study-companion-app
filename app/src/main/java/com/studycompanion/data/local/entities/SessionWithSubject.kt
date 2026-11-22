package com.studycompanion.data.local.entities

import androidx.room.Embedded

data class SessionWithSubject(
    @Embedded val session: StudySessionEntity,
    val subjectName: String?
)