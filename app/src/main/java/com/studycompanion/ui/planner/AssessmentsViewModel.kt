package com.studycompanion.ui.planner

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studycompanion.data.local.entities.AssessmentEntity
import com.studycompanion.data.local.entities.AssessmentWithSubject
import com.studycompanion.data.local.entities.SubjectEntity
import com.studycompanion.data.repository.AssessmentRepository
import com.studycompanion.data.repository.SubjectRepository
import com.studycompanion.domain.models.AssessmentType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** [total] counts everything upcoming, so the screen can tell "none yet" from "none of this type". */
data class AssessmentsUiState(
    val items: List<AssessmentWithSubject>,
    val total: Int,
    val selectedType: AssessmentType?
)

@HiltViewModel
class AssessmentsViewModel @Inject constructor(
    private val repository: AssessmentRepository,
    private val subjects: SubjectRepository
) : ViewModel() {

    private val selectedType = MutableStateFlow<AssessmentType?>(null)

    /** null means "still loading". */
    val state: StateFlow<AssessmentsUiState?> = combine(
        repository.observeUpcoming(),
        selectedType
    ) { all, type ->
        val shown = if (type == null) all else all.filter { it.assessment.type == type }
        AssessmentsUiState(shown, all.size, type)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun selectType(type: AssessmentType?) {
        selectedType.value = type
    }

    suspend fun loadSubjects(): List<SubjectEntity> =
        subjects.observeSubjects().first().map { it.subject }

    fun add(title: String, type: AssessmentType, subjectId: Long?, dueAt: Long, showCountdown: Boolean) {
        viewModelScope.launch { repository.add(title, type, subjectId, dueAt, showCountdown) }
    }

    fun update(
        assessment: AssessmentEntity,
        title: String,
        type: AssessmentType,
        subjectId: Long?,
        dueAt: Long,
        showCountdown: Boolean
    ) {
        viewModelScope.launch { repository.update(assessment, title, type, subjectId, dueAt, showCountdown) }
    }

    fun markDone(assessment: AssessmentEntity) {
        viewModelScope.launch { repository.markDone(assessment) }
    }

    fun delete(assessment: AssessmentEntity) {
        viewModelScope.launch { repository.delete(assessment) }
    }
}