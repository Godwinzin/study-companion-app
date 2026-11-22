package com.studycompanion.ui.quiz

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studycompanion.data.local.entities.QuizEntity
import com.studycompanion.data.local.entities.QuizQuestionEntity
import com.studycompanion.data.repository.QuizRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class QuizDetailUiState(
    /** null when the quiz no longer exists (deleted). */
    val quiz: QuizEntity?,
    val questions: List<QuizQuestionEntity>,
    val attempts: Int,
    val bestPercent: Int?,
    val lastPercent: Int?
)

@HiltViewModel
class QuizDetailViewModel @Inject constructor(
    private val repository: QuizRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    val quizId: Long = savedStateHandle.get<Long>("quizId") ?: 0L

    /** null means "still loading". */
    val state: StateFlow<QuizDetailUiState?> = combine(
        repository.observeQuiz(quizId),
        repository.observeQuestions(quizId),
        repository.observeAttempts()
    ) { quiz, questions, allAttempts ->
        val mine = allAttempts.filter { it.quizId == quizId }
        QuizDetailUiState(
            quiz = quiz,
            questions = questions,
            attempts = mine.size,
            bestPercent = mine.maxOfOrNull { it.percent },
            lastPercent = mine.firstOrNull()?.percent
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun addQuestion(question: String, options: List<String>, correctIndex: Int, explanation: String) {
        viewModelScope.launch { repository.addQuestion(quizId, question, options, correctIndex, explanation) }
    }

    fun updateQuestion(
        item: QuizQuestionEntity,
        question: String,
        options: List<String>,
        correctIndex: Int,
        explanation: String
    ) {
        viewModelScope.launch { repository.updateQuestion(item, question, options, correctIndex, explanation) }
    }

    fun deleteQuestion(id: Long) {
        viewModelScope.launch { repository.deleteQuestion(id) }
    }
}
