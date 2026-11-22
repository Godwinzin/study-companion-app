package com.studycompanion.data.local.entities

/** One tag name on one note, used to show tags on the note cards. */
data class NoteTagName(
    val noteId: Long,
    val name: String
)