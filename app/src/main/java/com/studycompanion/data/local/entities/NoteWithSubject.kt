package com.studycompanion.data.local.entities

import androidx.room.Embedded

data class NoteWithSubject(
    @Embedded val note: NoteEntity,
    val subjectName: String?
)