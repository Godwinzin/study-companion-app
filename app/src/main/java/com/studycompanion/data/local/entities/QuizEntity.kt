package com.studycompanion.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

/** A named set of multiple-choice questions, optionally tied to a subject. */
@Entity(tableName = "quizzes")
data class QuizEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val subjectId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
)
