package com.studycompanion.ui.quiz

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studycompanion.data.local.entities.QuizQuestionEntity
import com.studycompanion.data.repository.QuizRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class QuizTakeUiState(
    val loading: Boolean = true,
    val questions: List<QuizQuestionEntity> = emptyList(),
    val index: Int = 0,
    /** The slot (0-3) the user tapped on this question, or null before answering. */
    val selected: Int? = null,
    val score: Int = 0,
    val missed: List<QuizQuestionEntity> = emptyList(),
    val finished: Boolean = false
) {
    val current: QuizQuestionEntity? get() = questions.getOrNull(index)
    val total: Int get() = questions.size
}

@HiltViewModel
class QuizTakeViewModel @Inject constructor(
    private val repository: QuizRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    private val quizId: Long = savedStateHandle.get<Long>("quizId") ?: 0L

    private val _state = MutableStateFlow(QuizTakeUiState())
    val state: StateFlow<QuizTakeUiState> = _state

    init {
        start()
    }

    /** Loads the questions in a fresh random order. Also used by "Try again". */
    fun start() {
        _state.value = QuizTakeUiState()
        viewModelScope.launch {
            _state.value = QuizTakeUiState(
                loading = false,
                questions = repository.getQuestions(quizId).shuffled()
            )
        }
    }

    fun choose(slot: Int) {
        val s = _state.value
        val q = s.current ?: return
        if (s.selected != null) return // already answered
        val correct = slot == q.correctIndex
        _state.value = s.copy(
            selected = slot,
            score = if (correct) s.score + 1 else s.score,
            missed = if (correct) s.missed else s.missed + q
        )
    }

    fun next() {
        val s = _state.value
        if (s.selected == null || s.finished) return
        if (s.index + 1 < s.total) {
            _state.value = s.copy(index = s.index + 1, selected = null)
        } else {
            _state.value = s.copy(finished = true)
            viewModelScope.launch { repository.saveAttempt(quizId, s.score, s.total) }
        }
    }
}
