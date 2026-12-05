package com.studycompanion.ui.flashcards

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studycompanion.data.local.entities.NoteWithSubject
import com.studycompanion.data.local.entities.SubjectEntity
import com.studycompanion.data.remote.ApiError
import com.studycompanion.data.remote.ApiResult
import com.studycompanion.data.remote.FlashcardDto
import com.studycompanion.data.remote.NetworkMonitor
import com.studycompanion.data.remote.withProgress
import com.studycompanion.data.repository.AiRepository
import com.studycompanion.data.repository.FlashcardRepository
import com.studycompanion.data.repository.NoteRepository
import com.studycompanion.data.repository.SubjectRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** One generated card that has not been saved yet. */
data class DraftCard(val id: Long, val front: String, val back: String)

sealed interface CardGenerateUiState {
    data object Input : CardGenerateUiState
    data class Loading(val step: Int) : CardGenerateUiState
    data class Failed(val error: ApiError) : CardGenerateUiState
    data class Preview(val drafts: List<DraftCard>) : CardGenerateUiState
}

@HiltViewModel
class FlashcardGenerateViewModel @Inject constructor(
    private val aiRepository: AiRepository,
    private val flashcardRepository: FlashcardRepository,
    private val subjectRepository: SubjectRepository,
    private val noteRepository: NoteRepository,
    networkMonitor: NetworkMonitor,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    /** The subject chosen on the Cards tab, or 0 for none. It is only the starting choice. */
    val initialSubjectId: Long = savedStateHandle.get<Long>("subjectId") ?: 0L

    private val _state = MutableStateFlow<CardGenerateUiState>(CardGenerateUiState.Input)
    val state: StateFlow<CardGenerateUiState> = _state.asStateFlow()

    val online: StateFlow<Boolean> = networkMonitor.online
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    /** Emits how many cards were saved. */
    private val _saved = Channel<Int>(Channel.BUFFERED)
    val saved = _saved.receiveAsFlow()

    private var nextDraftId = 1L
    private var saving = false

    init {
        viewModelScope.launch { aiRepository.warmUp() }
    }

    suspend fun loadSubjects(): List<SubjectEntity> =
        subjectRepository.observeSubjects().first().map { it.subject }

    suspend fun loadNotes(): List<NoteWithSubject> =
        noteRepository.observeNotes().first().filter { it.note.body.isNotBlank() }

    fun generate(topic: String, notes: String, count: Int, steps: Int) {
        if (_state.value is CardGenerateUiState.Loading) return
        viewModelScope.launch {
            _state.value = CardGenerateUiState.Loading(0)
            val result = withProgress(
                steps = steps,
                onStep = { _state.value = CardGenerateUiState.Loading(it) }
            ) {
                aiRepository.generateFlashcards(topic, notes, count)
            }
            _state.value = when (result) {
                is ApiResult.Success -> {
                    val drafts = result.data.map { it.toDraft() }
                    if (drafts.isEmpty()) CardGenerateUiState.Failed(ApiError.Unknown)
                    else CardGenerateUiState.Preview(drafts)
                }
                is ApiResult.Failure -> CardGenerateUiState.Failed(result.error)
            }
        }
    }

    fun backToInput() {
        if (_state.value !is CardGenerateUiState.Loading) _state.value = CardGenerateUiState.Input
    }

    fun deleteDraft(id: Long) = changeDrafts { list -> list.filterNot { it.id == id } }

    fun updateDraft(id: Long, front: String, back: String) = changeDrafts { list ->
        list.map { if (it.id == id) it.copy(front = front.trim(), back = back.trim()) else it }
    }

    fun save(subjectId: Long?) {
        val drafts = (_state.value as? CardGenerateUiState.Preview)?.drafts.orEmpty()
        if (drafts.isEmpty() || saving) return
        saving = true
        viewModelScope.launch {
            // Finish writing even if the screen closes halfway, so no batch is half saved.
            withContext(NonCancellable) {
                drafts.forEach { flashcardRepository.add(it.front, it.back, subjectId) }
            }
            _saved.send(drafts.size)
        }
    }

    private fun changeDrafts(change: (List<DraftCard>) -> List<DraftCard>) {
        val current = _state.value as? CardGenerateUiState.Preview ?: return
        _state.value = CardGenerateUiState.Preview(change(current.drafts))
    }

    private fun FlashcardDto.toDraft() =
        DraftCard(id = nextDraftId++, front = front.trim(), back = back.trim())
}