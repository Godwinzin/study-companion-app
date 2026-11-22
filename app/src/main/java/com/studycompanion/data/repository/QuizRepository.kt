package com.studycompanion.data.repository

import com.studycompanion.data.local.dao.QuizDao
import com.studycompanion.data.local.entities.QuizAttemptEntity
import com.studycompanion.data.local.entities.QuizEntity
import com.studycompanion.data.local.entities.QuizQuestionEntity
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class QuizRepository @Inject constructor(private val dao: QuizDao) {

    fun observeQuizzes(): Flow<List<QuizEntity>> = dao.observeQuizzes()
    fun observeQuiz(id: Long): Flow<QuizEntity?> = dao.observeQuiz(id)
    fun observeAllQuestions(): Flow<List<QuizQuestionEntity>> = dao.observeAllQuestions()
    fun observeQuestions(quizId: Long): Flow<List<QuizQuestionEntity>> = dao.observeQuestions(quizId)
    fun observeAttempts(): Flow<List<QuizAttemptEntity>> = dao.observeAttempts()
    suspend fun getQuestions(quizId: Long): List<QuizQuestionEntity> = dao.getQuestions(quizId)

    suspend fun addQuiz(title: String, subjectId: Long?): Long =
        dao.insertQuiz(QuizEntity(title = title.trim(), subjectId = subjectId))

    suspend fun updateQuiz(quiz: QuizEntity, title: String, subjectId: Long?) =
        dao.updateQuiz(quiz.copy(title = title.trim(), subjectId = subjectId, updatedAt = System.currentTimeMillis()))

    /** Removes the quiz and its questions. Past attempts stay in the database but are no longer shown. */
    suspend fun deleteQuiz(id: Long) {
        val now = System.currentTimeMillis()
        dao.softDeleteQuestionsOf(id, now)
        dao.softDeleteQuiz(id, now)
    }

    suspend fun addQuestion(
        quizId: Long,
        question: String,
        options: List<String>,
        correctIndex: Int,
        explanation: String
    ) {
        dao.insertQuestion(
            QuizQuestionEntity(
                quizId = quizId,
                question = question.trim(),
                optionA = options[0].trim(),
                optionB = options[1].trim(),
                optionC = options[2].trim(),
                optionD = options[3].trim(),
                correctIndex = correctIndex,
                explanation = explanation.trim()
            )
        )
    }

    suspend fun updateQuestion(
        item: QuizQuestionEntity,
        question: String,
        options: List<String>,
        correctIndex: Int,
        explanation: String
    ) {
        dao.updateQuestion(
            item.copy(
                question = question.trim(),
                optionA = options[0].trim(),
                optionB = options[1].trim(),
                optionC = options[2].trim(),
                optionD = options[3].trim(),
                correctIndex = correctIndex,
                explanation = explanation.trim(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteQuestion(id: Long) = dao.softDeleteQuestion(id, System.currentTimeMillis())

    suspend fun saveAttempt(quizId: Long, score: Int, total: Int) {
        dao.insertAttempt(QuizAttemptEntity(quizId = quizId, score = score, total = total))
    }
}
