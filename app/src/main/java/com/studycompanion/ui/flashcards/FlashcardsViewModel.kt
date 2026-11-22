package com.studycompanion.ui.flashcards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studycompanion.data.local.entities.FlashcardEntity
import com.studycompanion.data.local.entities.SubjectEntity
import com.studycompanion.data.repository.FlashcardRepository
import com.studycompanion.data.repository.SubjectRepository
import com.studycompanion.domain.usecases.DeckSummary
import com.studycompanion.domain.usecases.StudyQueue
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class FlashcardItem(val card: FlashcardEntity, val subjectName: String?)

data class FlashcardsUiState(
    val items: List<FlashcardItem>,
    val summary: DeckSummary,
    val subjects: List<SubjectEntity>,
    val selectedSubjectId: Long?,
    /** Every card in the app, so the screen can tell "no cards" from "no cards in this subject". */
    val totalAll: Int
)

@HiltViewModel
class FlashcardsViewModel @Inject constructor(
    private val repository: FlashcardRepository,
    private val subjectRepository: SubjectRepository
) : ViewModel() {

    private val selected = MutableStateFlow<Long?>(null)

    /** null means "still loading". */
    val uiState: StateFlow<FlashcardsUiState?> = combine(
        repository.observeAll(),
        subjectRepository.observeSubjects(),
        selected
    ) { cards, subjectRows, subjectId ->
        val subjects = subjectRows.map { it.subject }
        val names = subjects.associate { it.id to it.name }
        val shown = if (subjectId == null) cards else cards.filter { it.subjectId == subjectId }
        FlashcardsUiState(
            items = shown.map { FlashcardItem(it, names[it.subjectId]) },
            summary = StudyQueue.summarize(cards, subjectId),
            subjects = subjects,
            selectedSubjectId = subjectId,
            totalAll = cards.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun selectSubject(id: Long?) {
        selected.value = id
    }

    fun add(front: String, back: String, subjectId: Long?) {
        viewModelScope.launch { repository.add(front, back, subjectId) }
    }

    fun update(card: FlashcardEntity, front: String, back: String, subjectId: Long?) {
        viewModelScope.launch { repository.update(card, front, back, subjectId) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { repository.delete(id) }
    }

    suspend fun loadSubjects(): List<SubjectEntity> =
        subjectRepository.observeSubjects().first().map { it.subject }
}
