package com.studycompanion.ui.learn

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studycompanion.data.local.entities.SubjectEntity
import com.studycompanion.data.local.entities.SubjectWithCounts
import com.studycompanion.data.repository.SubjectRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SubjectListViewModel @Inject constructor(
    private val repository: SubjectRepository
) : ViewModel() {

    /** null means "still loading", so the empty state does not flash on screen. */
    val subjects: StateFlow<List<SubjectWithCounts>?> = repository.observeSubjects()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun addSubject(name: String, description: String, code: String, creditHours: Int) {
        viewModelScope.launch { repository.addSubject(name, description, code, creditHours) }
    }

    fun updateSubject(
        subject: SubjectEntity,
        name: String,
        description: String,
        code: String,
        creditHours: Int
    ) {
        viewModelScope.launch {
            repository.updateSubject(
                subject.copy(
                    name = name.trim(),
                    description = description.trim(),
                    code = code.trim(),
                    creditHours = creditHours
                )
            )
        }
    }

    fun deleteSubject(id: Long) {
        viewModelScope.launch { repository.deleteSubject(id) }
    }
}
