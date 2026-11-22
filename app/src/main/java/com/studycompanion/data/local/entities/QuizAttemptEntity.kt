package com.studycompanion.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

/** One finished run through a quiz. */
@Entity(tableName = "quiz_attempts")
data class QuizAttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val quizId: Long,
    val score: Int,
    val total: Int,
    val takenAt: Long = System.currentTimeMillis()
) {
    val percent: Int get() = if (total == 0) 0 else score * 100 / total
}
