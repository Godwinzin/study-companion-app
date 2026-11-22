package com.studycompanion.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.ColumnInfo
@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    /** Markdown text exactly as typed. */
    val body: String,
    /** JSON list of formatting ranges. Empty for older plain notes. */
    @ColumnInfo(defaultValue = "''")
    val spans: String = "",
    val subjectId: Long? = null,
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
)