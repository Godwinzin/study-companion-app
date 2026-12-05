package com.studycompanion.ui.quiz

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studycompanion.data.local.entities.SubjectEntity
import com.studycompanion.data.remote.ApiError
import com.studycompanion.data.remote.ApiResult
import com.studycompanion.data.remote.NetworkMonitor
import com.studycompanion.data.remote.QuizQuestionDto
import com.studycompanion.data.remote.withProgress
import com.studycompanion.data.repository.AiRepository
import com.studycompanion.data.repository.QuizRepository
import com.studycompanion.data.repository.SubjectRepository
import com.studycompanion.data.local.entities.NoteWithSubject
import com.studycompanion.data.repository.NoteRepository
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


/** One generated question that has not been saved yet. [options] always has 4 slots. */
data class DraftQuestion(
    val id: Long,
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String
)

sealed interface GenerateUiState {
    data object Input : GenerateUiState
    data class Loading(val step: Int) : GenerateUiState
    data class Failed(val error: ApiError) : GenerateUiState
    data class Preview(val drafts: List<DraftQuestion>) : GenerateUiState
}

@HiltViewModel
class QuizGenerateViewModel @Inject constructor(
    private val aiRepository: AiRepository,
    private val quizRepository: QuizRepository,
    private val subjectRepository: SubjectRepository,
    private val noteRepository: NoteRepository,
    networkMonitor: NetworkMonitor,
    savedStateHandle: SavedStateHandle
) : ViewModel() {

    /** 0 means "create a new quiz from the result"; anything else adds to that quiz. */
    val quizId: Long = savedStateHandle.get<Long>("quizId") ?: 0L

    private val _state = MutableStateFlow<GenerateUiState>(GenerateUiState.Input)
    val state: StateFlow<GenerateUiState> = _state.asStateFlow()

    val online: StateFlow<Boolean> = networkMonitor.online
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    /** Emits the id of the quiz the questions were saved into. */
    private val _saved = Channel<Long>(Channel.BUFFERED)
    val saved = _saved.receiveAsFlow()

    private var nextDraftId = 1L
    private var saving = false

    init {
        // Quietly wake the server while the user types, so the real request is fast.
        viewModelScope.launch { aiRepository.warmUp() }
    }

    suspend fun loadSubjects(): List<SubjectEntity> =
        subjectRepository.observeSubjects().first().map { it.subject }

    /** Notes that have some text, pinned first, then the most recently edited. */
    suspend fun loadNotes(): List<NoteWithSubject> =
        noteRepository.observeNotes().first().filter { it.note.body.isNotBlank() }

    fun generate(topic: String, notes: String, count: Int, steps: Int) {
        if (_state.value is GenerateUiState.Loading) return
        viewModelScope.launch {
            _state.value = GenerateUiState.Loading(0)
            val result = withProgress(
                steps = steps,
                onStep = { _state.value = GenerateUiState.Loading(it) }
            ) {
                aiRepository.generateQuiz(topic, notes, count)
            }
            _state.value = when (result) {
                is ApiResult.Success -> {
                    val drafts = result.data.map { it.toDraft() }
                    if (drafts.isEmpty()) GenerateUiState.Failed(ApiError.Unknown)
                    else GenerateUiState.Preview(drafts)
                }
                is ApiResult.Failure -> GenerateUiState.Failed(result.error)
            }
        }
    }

    fun backToInput() {
        if (_state.value !is GenerateUiState.Loading) _state.value = GenerateUiState.Input
    }

    fun deleteDraft(id: Long) = changeDrafts { list -> list.filterNot { it.id == id } }

    fun updateDraft(
        id: Long,
        question: String,
        options: List<String>,
        correctIndex: Int,
        explanation: String
    ) = changeDrafts { list ->
        list.map {
            if (it.id != id) it
            else it.copy(
                question = question.trim(),
                options = options.map { o -> o.trim() },
                correctIndex = correctIndex,
                explanation = explanation.trim()
            )
        }
    }

    fun save(title: String, subjectId: Long?) {
        val drafts = (_state.value as? GenerateUiState.Preview)?.drafts.orEmpty()
        if (drafts.isEmpty() || saving) return
        saving = true
        viewModelScope.launch {
            // Finish writing even if the screen is closed halfway, so a quiz is never half saved.
            val target = withContext(NonCancellable) {
                val id = if (quizId == 0L) quizRepository.addQuiz(title, subjectId) else quizId
                drafts.forEach {
                    quizRepository.addQuestion(id, it.question, it.options, it.correctIndex, it.explanation)
                }
                id
            }
            _saved.send(target)
        }
    }

    private fun changeDrafts(change: (List<DraftQuestion>) -> List<DraftQuestion>) {
        val current = _state.value as? GenerateUiState.Preview ?: return
        _state.value = GenerateUiState.Preview(change(current.drafts))
    }

    private fun QuizQuestionDto.toDraft() = DraftQuestion(
        id = nextDraftId++,
        question = question.trim(),
        // The server may send 2 to 4 options; the database always stores 4 slots.
        options = (options + List(4) { "" }).take(4),
        correctIndex = correctIndex.coerceIn(0, 3),
        explanation = explanation.trim()
    )
}