package com.studycompanion.ui.learn

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studycompanion.data.local.entities.SubjectEntity
import com.studycompanion.data.local.entities.TopicEntity
import com.studycompanion.data.repository.SubjectRepository
import com.studycompanion.data.repository.TopicRepository
import com.studycompanion.domain.models.TopicStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SubjectDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val subjectRepository: SubjectRepository,
    private val topicRepository: TopicRepository
) : ViewModel() {

    // The navigation argument "subjectId" is delivered through SavedStateHandle.
    private val subjectId: Long = checkNotNull(savedStateHandle.get<Long>("subjectId"))

    val subject: StateFlow<SubjectEntity?> = subjectRepository.observeSubject(subjectId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** null means "still loading". */
    val topics: StateFlow<List<TopicEntity>?> = topicRepository.observeTopics(subjectId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun addTopic(title: String) {
        viewModelScope.launch { topicRepository.addTopic(subjectId, title) }
    }

    fun renameTopic(topic: TopicEntity, newTitle: String) {
        viewModelScope.launch { topicRepository.renameTopic(topic, newTitle) }
    }

    fun setStatus(topic: TopicEntity, status: TopicStatus) {
        viewModelScope.launch { topicRepository.setStatus(topic.id, status) }
    }

    fun deleteTopic(topic: TopicEntity) {
        viewModelScope.launch { topicRepository.deleteTopic(topic.id) }
    }

    fun updateSubject(name: String, description: String, code: String, creditHours: Int) {
        val current = subject.value ?: return
        viewModelScope.launch {
            subjectRepository.updateSubject(
                current.copy(
                    name = name.trim(),
                    description = description.trim(),
                    code = code.trim(),
                    creditHours = creditHours
                )
            )
        }
    }

    fun deleteSubject(onDone: () -> Unit) {
        viewModelScope.launch {
            subjectRepository.deleteSubject(subjectId)
            onDone()
        }
    }
}