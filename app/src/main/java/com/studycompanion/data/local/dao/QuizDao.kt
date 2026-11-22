package com.studycompanion.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.studycompanion.data.local.entities.QuizAttemptEntity
import com.studycompanion.data.local.entities.QuizEntity
import com.studycompanion.data.local.entities.QuizQuestionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface QuizDao {

    @Query("SELECT * FROM quizzes WHERE isDeleted = 0 ORDER BY updatedAt DESC")
    fun observeQuizzes(): Flow<List<QuizEntity>>

    @Query("SELECT * FROM quizzes WHERE id = :id AND isDeleted = 0")
    fun observeQuiz(id: Long): Flow<QuizEntity?>

    @Query("SELECT * FROM quiz_questions WHERE isDeleted = 0")
    fun observeAllQuestions(): Flow<List<QuizQuestionEntity>>

    @Query("SELECT * FROM quiz_questions WHERE quizId = :quizId AND isDeleted = 0 ORDER BY id DESC")
    fun observeQuestions(quizId: Long): Flow<List<QuizQuestionEntity>>

    @Query("SELECT * FROM quiz_questions WHERE quizId = :quizId AND isDeleted = 0")
    suspend fun getQuestions(quizId: Long): List<QuizQuestionEntity>

    @Query("SELECT * FROM quiz_attempts ORDER BY takenAt DESC")
    fun observeAttempts(): Flow<List<QuizAttemptEntity>>

    @Insert
    suspend fun insertQuiz(quiz: QuizEntity): Long

    @Update
    suspend fun updateQuiz(quiz: QuizEntity)

    @Query("UPDATE quizzes SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteQuiz(id: Long, now: Long)

    @Query("UPDATE quiz_questions SET isDeleted = 1, updatedAt = :now WHERE quizId = :quizId")
    suspend fun softDeleteQuestionsOf(quizId: Long, now: Long)

    @Insert
    suspend fun insertQuestion(question: QuizQuestionEntity): Long

    @Update
    suspend fun updateQuestion(question: QuizQuestionEntity)

    @Query("UPDATE quiz_questions SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDeleteQuestion(id: Long, now: Long)

    @Insert
    suspend fun insertAttempt(attempt: QuizAttemptEntity): Long
}
