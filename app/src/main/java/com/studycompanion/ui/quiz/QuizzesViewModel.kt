package com.studycompanion.ui.quiz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studycompanion.data.local.entities.QuizEntity
import com.studycompanion.data.local.entities.SubjectEntity
import com.studycompanion.data.repository.QuizRepository
import com.studycompanion.data.repository.SubjectRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class QuizItem(
    val quiz: QuizEntity,
    val subjectName: String?,
    val questionCount: Int,
    /** Percentage of the most recent attempt, or null if never taken. */
    val lastPercent: Int?
)

@HiltViewModel
class QuizzesViewModel @Inject constructor(
    private val repository: QuizRepository,
    private val subjectRepository: SubjectRepository
) : ViewModel() {

    /** null means "still loading". */
    val items: StateFlow<List<QuizItem>?> = combine(
        repository.observeQuizzes(),
        repository.observeAllQuestions(),
        repository.observeAttempts(),
        subjectRepository.observeSubjects()
    ) { quizzes, questions, attempts, subjectRows ->
        val names = subjectRows.associate { it.subject.id to it.subject.name }
        val counts = questions.groupingBy { it.quizId }.eachCount()
        // Attempts come newest first, so the first match per quiz is the latest.
        val last = attempts.groupBy { it.quizId }.mapValues { it.value.first().percent }
        quizzes.map { QuizItem(it, names[it.subjectId], counts[it.id] ?: 0, last[it.id]) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun add(title: String, subjectId: Long?) {
        viewModelScope.launch { repository.addQuiz(title, subjectId) }
    }

    fun update(quiz: QuizEntity, title: String, subjectId: Long?) {
        viewModelScope.launch { repository.updateQuiz(quiz, title, subjectId) }
    }

    fun delete(id: Long) {
        viewModelScope.launch { repository.deleteQuiz(id) }
    }

    suspend fun loadSubjects(): List<SubjectEntity> =
        subjectRepository.observeSubjects().first().map { it.subject }
}
