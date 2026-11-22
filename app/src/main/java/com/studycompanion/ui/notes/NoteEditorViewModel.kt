package com.studycompanion.ui.notes

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studycompanion.data.local.entities.NoteEntity
import com.studycompanion.data.local.entities.SubjectEntity
import com.studycompanion.data.repository.NoteRepository
import com.studycompanion.data.repository.SubjectRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

data class NoteDraft(
    val title: String,
    val body: String,
    val spans: String,
    val subjectId: Long?,
    val tags: List<String>
)

@HiltViewModel
class NoteEditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: NoteRepository,
    private val subjects: SubjectRepository
) : ViewModel() {

    /** 0 means a new note that has not been saved yet. */
    private var currentId: Long = savedStateHandle.get<Long>("noteId") ?: 0L

    private val _loaded = MutableStateFlow<NoteEntity?>(null)
    val loaded: StateFlow<NoteEntity?> = _loaded

    private val _tags = MutableStateFlow<List<String>>(emptyList())
    val tags: StateFlow<List<String>> = _tags

    var subjectId: Long? = null
        private set

    /** The newest content the editor has produced. Used to refill the screen after a rotation. */
    var latestDraft: NoteDraft? = null
        private set

    private var lastSaved: NoteDraft? = null
    private var deleted = false
    private val mutex = Mutex()
    private val draft = MutableStateFlow<NoteDraft?>(null)

    @OptIn(FlowPreview::class)
    private val autosave = viewModelScope.launch {
        // Waits for a short pause in typing, then saves.
        draft.filterNotNull().debounce(800).collect { persist(it, leaving = false) }
    }

    init {
        if (currentId != 0L) {
            viewModelScope.launch {
                repository.getNote(currentId)?.let { note ->
                    val tagNames = repository.tagsFor(currentId)
                    subjectId = note.subjectId
                    _tags.value = tagNames
                    lastSaved = NoteDraft(note.title, note.body, note.spans, note.subjectId, tagNames)
                    _loaded.value = note
                }
            }
        }
    }

    suspend fun loadSubjects(): List<SubjectEntity> =
        subjects.observeSubjects().first().map { it.subject }

    suspend fun loadAllTags(): List<String> = repository.allTagNames()

    fun setSubject(id: Long?) {
        subjectId = id
    }

    /** Returns true if a new tag was added. Call onEdited afterwards so it is saved. */
    fun addTag(raw: String): Boolean {
        val name = normalizeTag(raw)
        if (name.isEmpty() || name in _tags.value) return false
        _tags.value = _tags.value + name
        return true
    }

    fun removeTag(name: String) {
        _tags.value = _tags.value - name
    }

    fun onEdited(title: String, body: String, spans: String) {
        val value = NoteDraft(title, body, spans, subjectId, _tags.value)
        latestDraft = value
        draft.value = value
    }

    /** Saves right away when leaving the screen. Survives the screen being closed. */
    fun flush(title: String, body: String, spans: String) {
        val value = NoteDraft(title, body, spans, subjectId, _tags.value)
        latestDraft = value
        viewModelScope.launch(NonCancellable) { persist(value, leaving = true) }
    }

    fun deleteCurrent() {
        deleted = true
        viewModelScope.launch(NonCancellable) {
            mutex.withLock {
                if (currentId != 0L) repository.softDelete(currentId)
            }
        }
    }

    private suspend fun persist(d: NoteDraft, leaving: Boolean) {
        mutex.withLock {
            if (deleted) return
            val blank = d.title.isBlank() && d.body.isBlank()
            when {
                currentId == 0L -> {
                    if (blank) return // an empty new note is never saved
                    currentId = repository.create(d.title.trim(), d.body, d.spans, d.subjectId)
                    if (d.tags.isNotEmpty()) repository.setTags(currentId, d.tags)
                    lastSaved = d
                }
                blank && leaving -> {
                    repository.softDelete(currentId)
                    deleted = true
                }
                d != lastSaved -> {
                    repository.update(currentId, d.title.trim(), d.body, d.spans, d.subjectId)
                    if (d.tags != lastSaved?.tags) repository.setTags(currentId, d.tags)
                    lastSaved = d
                }
            }
        }
    }

    /** "#Exam Prep" becomes "exam-prep". */
    private fun normalizeTag(raw: String): String =
        raw.trim().trimStart('#').lowercase()
            .replace(",", "")
            .replace(Regex("\\s+"), "-")
            .take(30)
}