package com.studycompanion.data.local.entities

import androidx.room.Embedded

data class AssessmentWithSubject(
    @Embedded val assessment: AssessmentEntity,
    val subjectName: String?
)