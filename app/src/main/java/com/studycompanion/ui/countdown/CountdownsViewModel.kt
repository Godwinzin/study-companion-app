package com.studycompanion.ui.countdown

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studycompanion.data.local.entities.CountdownEntity
import com.studycompanion.data.repository.CountdownRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CountdownsViewModel @Inject constructor(
    private val repository: CountdownRepository
) : ViewModel() {

    /** null means "still loading". */
    val countdowns: StateFlow<List<CountdownEntity>?> = repository.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun add(title: String, note: String, dueAt: Long) {
        viewModelScope.launch { repository.add(title, note, dueAt) }
    }

    fun update(item: CountdownEntity, title: String, note: String, dueAt: Long) {
        viewModelScope.launch { repository.update(item, title, note, dueAt) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { repository.delete(id) }
    }
}
