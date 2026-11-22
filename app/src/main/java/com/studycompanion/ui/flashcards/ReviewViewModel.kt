package com.studycompanion.ui.flashcards

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studycompanion.data.local.entities.FlashcardEntity
import com.studycompanion.data.repository.FlashcardRepository
import com.studycompanion.domain.usecases.Grade
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReviewUiState(
    val loading: Boolean = true,
    /** The card being shown. null once the session is finished (or when nothing was due). */
    val current: FlashcardEntity? = null,
    val revealed: Boolean = false,
    /** Cards finished so far. A card answered "Again" is not finished; it comes back later. */
    val reviewed: Int = 0,
    val total: Int = 0
)

@HiltViewModel
class ReviewViewModel @Inject constructor(
    private val repository: FlashcardRepository,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    /** 0 (the default) means all subjects. */
    private val subjectId: Long? = savedStateHandle.get<Long>("subjectId")?.takeIf { it > 0 }

    private val queue = ArrayDeque<FlashcardEntity>()
    private var busy = false

    private val _state = MutableStateFlow(ReviewUiState())
    val state: StateFlow<ReviewUiState> = _state

    init {
        viewModelScope.launch {
            queue.addAll(repository.buildQueue(subjectId))
            val total = queue.size
            _state.value = ReviewUiState(
                loading = false,
                current = queue.removeFirstOrNull(),
                total = total
            )
        }
    }

    fun reveal() {
        val current = _state.value
        if (current.current != null && !current.revealed) {
            _state.value = current.copy(revealed = true)
        }
    }

    fun answer(grade: Grade) {
        val current = _state.value
        val card = current.current ?: return
        if (!current.revealed || busy) return
        busy = true
        viewModelScope.launch {
            val updated = repository.review(card, grade)
            // A forgotten card goes to the back of this session's queue.
            if (grade == Grade.AGAIN) queue.addLast(updated)
            _state.value = current.copy(
                current = queue.removeFirstOrNull(),
                revealed = false,
                reviewed = if (grade == Grade.AGAIN) current.reviewed else current.reviewed + 1
            )
            busy = false
        }
    }
}
