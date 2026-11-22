package com.studycompanion.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

/** One multiple-choice question. Options C and D may be blank, so a question can have 2 to 4 options. */
@Entity(tableName = "quiz_questions")
data class QuizQuestionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val quizId: Long,
    val question: String,
    val optionA: String,
    val optionB: String,
    val optionC: String = "",
    val optionD: String = "",
    /** 0 = A, 1 = B, 2 = C, 3 = D. */
    val correctIndex: Int,
    val explanation: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
) {
    /** All four slots, blank ones included, so an index always means the same letter. */
    val slots: List<String> get() = listOf(optionA, optionB, optionC, optionD)

    val correctText: String get() = slots[correctIndex]
}
