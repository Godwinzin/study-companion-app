package com.studycompanion.ui.notes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studycompanion.data.local.entities.NoteWithSubject
import com.studycompanion.data.repository.NoteRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class NoteSort { RECENT, OLDEST, TITLE }

data class NoteItem(val note: NoteWithSubject, val tags: List<String>)

/** [total] counts every note, so the screen can tell "no notes" from "no matches". */
data class NotesUiState(val items: List<NoteItem>, val total: Int)

@HiltViewModel
class NotesViewModel @Inject constructor(
    private val repository: NoteRepository
) : ViewModel() {

    private val _query = MutableStateFlow("")
    private val _selectedTag = MutableStateFlow<String?>(null)
    val selectedTag: StateFlow<String?> = _selectedTag

    private val _sort = MutableStateFlow(NoteSort.RECENT)
    val sort: StateFlow<NoteSort> = _sort

    /** null means "still loading". */
    val uiState: StateFlow<NotesUiState?> = combine(
        repository.observeNotes(),
        repository.observeNoteTags(),
        _query,
        _selectedTag,
        _sort
    ) { notes, tagRows, query, tag, sort ->
        val tagsByNote = tagRows.groupBy({ it.noteId }, { it.name })
        val all = notes.map { NoteItem(it, tagsByNote[it.note.id].orEmpty().sorted()) }
        val needle = query.trim().removePrefix("#")
        val shown = all.filter { item ->
            (tag == null || tag in item.tags) && (needle.isEmpty() || item.matches(needle))
        }
        // Pinned notes always come first, then the chosen order.
        val ordered = when (sort) {
            NoteSort.RECENT -> shown.sortedWith(compareByDescending<NoteItem> { it.note.note.isPinned }
                .thenByDescending { it.note.note.updatedAt })
            NoteSort.OLDEST -> shown.sortedWith(compareByDescending<NoteItem> { it.note.note.isPinned }
                .thenBy { it.note.note.updatedAt })
            NoteSort.TITLE -> shown.sortedWith(compareByDescending<NoteItem> { it.note.note.isPinned }
                .thenBy { it.note.note.title.lowercase() })
        }
        NotesUiState(ordered, all.size)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Tags that are on at least one note, for the filter chips. */
    val usedTags: StateFlow<List<String>> = repository.observeUsedTags()
        .map { list -> list.map { it.name } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setQuery(text: String) {
        _query.value = text
    }

    fun setSort(sort: NoteSort) {
        _sort.value = sort
    }

    fun selectTag(name: String?) {
        _selectedTag.value = name
    }

    fun setPinned(id: Long, pinned: Boolean) {
        viewModelScope.launch { repository.setPinned(id, pinned) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { repository.softDelete(id) }
    }

    fun restore(id: Long) {
        viewModelScope.launch { repository.restore(id) }
    }

    private fun NoteItem.matches(needle: String): Boolean =
        note.note.title.contains(needle, ignoreCase = true) ||
                note.note.body.contains(needle, ignoreCase = true) ||
                (note.subjectName?.contains(needle, ignoreCase = true) ?: false) ||
                tags.any { it.contains(needle, ignoreCase = true) }
}