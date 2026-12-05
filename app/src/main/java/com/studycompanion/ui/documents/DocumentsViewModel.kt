package com.studycompanion.ui.documents

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studycompanion.data.local.entities.DocumentEntity
import com.studycompanion.data.local.entities.SubjectEntity
import com.studycompanion.data.repository.AddResult
import com.studycompanion.data.repository.DocumentRepository
import com.studycompanion.data.repository.PickResult
import com.studycompanion.data.repository.SubjectRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DocumentItem(val doc: DocumentEntity, val subjectName: String?)

data class DocumentsUiState(
    val items: List<DocumentItem>,
    val subjects: List<SubjectEntity>,
    val selectedSubjectId: Long?,
    /** Every document, so the screen can tell "none yet" from "none in this subject". */
    val totalAll: Int
)

sealed interface DocumentEvent {
    data object Added : DocumentEvent
    data object TooLarge : DocumentEvent
    data object Failed : DocumentEvent
}

@HiltViewModel
class DocumentsViewModel @Inject constructor(
    private val repository: DocumentRepository,
    private val subjectRepository: SubjectRepository
) : ViewModel() {

    private val selected = MutableStateFlow<Long?>(null)

    /** null means "still loading". */
    val uiState: StateFlow<DocumentsUiState?> = combine(
        repository.observeAll(),
        subjectRepository.observeSubjects(),
        selected
    ) { docs, subjectRows, subjectId ->
        val subjects = subjectRows.map { it.subject }
        val names = subjects.associate { it.id to it.name }
        val shown = if (subjectId == null) docs else docs.filter { it.subjectId == subjectId }
        DocumentsUiState(
            items = shown.map { DocumentItem(it, names[it.subjectId]) },
            subjects = subjects,
            selectedSubjectId = subjectId,
            totalAll = docs.size
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _events = Channel<DocumentEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun selectSubject(id: Long?) {
        selected.value = id
    }

    suspend fun inspect(uri: Uri): PickResult = repository.inspect(uri)

    /** Runs in the view model's scope, so rotating the phone does not interrupt the copy. */
    fun add(uri: Uri, info: PickResult.Ok, title: String, subjectId: Long?) {
        viewModelScope.launch {
            val event = when (repository.add(uri, info, title, subjectId)) {
                is AddResult.Added -> DocumentEvent.Added
                AddResult.TooLarge -> DocumentEvent.TooLarge
                AddResult.Failed -> DocumentEvent.Failed
            }
            _events.send(event)
        }
    }

    fun update(doc: DocumentEntity, title: String, subjectId: Long?) {
        viewModelScope.launch { repository.update(doc, title, subjectId) }
    }

    fun delete(doc: DocumentEntity) {
        viewModelScope.launch { repository.delete(doc) }
    }

    fun uriFor(doc: DocumentEntity): Uri? = repository.uriFor(doc)

    suspend fun loadSubjects(): List<SubjectEntity> =
        subjectRepository.observeSubjects().first().map { it.subject }
}