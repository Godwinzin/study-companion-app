package com.studycompanion.ui.progress

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studycompanion.data.local.entities.FocusLogRow
import com.studycompanion.data.local.entities.QuizAttemptEntity
import com.studycompanion.data.local.entities.ReadingLogEntity
import com.studycompanion.data.local.entities.SessionWithSubject
import com.studycompanion.data.repository.FlashcardRepository
import com.studycompanion.data.repository.FocusRepository
import com.studycompanion.data.repository.QuizRepository
import com.studycompanion.data.repository.ReadingRepository
import com.studycompanion.data.repository.SessionRepository
import com.studycompanion.data.repository.SubjectRepository
import com.studycompanion.domain.models.SessionStatus
import com.studycompanion.domain.usecases.DeckSummary
import com.studycompanion.domain.usecases.StudyQueue
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

data class DayBar(val date: LocalDate, val minutes: Int)

data class SubjectTime(val subjectId: Long?, val name: String?, val minutes: Int)

data class ProgressUiState(
    val rangeDays: Int,
    val streak: Int,
    val bestStreak: Int,
    val activeToday: Boolean,
    val studyMinutes: Int,
    val sessionsDone: Int,
    val pagesRead: Int,
    val quizzesTaken: Int,
    val quizAverage: Int?,
    val days: List<DayBar>,
    val subjects: List<SubjectTime>,
    val cards: DeckSummary
)

private data class RawData(
    val focus: List<FocusLogRow>,
    val sessions: List<SessionWithSubject>,
    val reading: List<ReadingLogEntity>,
    val attempts: List<QuizAttemptEntity>,
    val subjectNames: Map<Long, String>
)

@HiltViewModel
class ProgressViewModel @Inject constructor(
    focus: FocusRepository,
    sessions: SessionRepository,
    reading: ReadingRepository,
    quizzes: QuizRepository,
    subjects: SubjectRepository,
    flashcards: FlashcardRepository
) : ViewModel() {

    private val zone: ZoneId = ZoneId.systemDefault()

    /** A year back is plenty for streaks and keeps the queries small. */
    private val since: Long = LocalDate.now(zone).minusDays(365).atStartOfDay(zone).toInstant().toEpochMilli()

    private val range = MutableStateFlow(7)
    val rangeDays: StateFlow<Int> = range

    fun setRange(days: Int) {
        range.value = days
    }

    private val raw = combine(
        focus.observeLogsSince(since),
        sessions.observeSessions(since),
        reading.observeLogsSince(since),
        quizzes.observeAttempts(),
        subjects.observeSubjects()
    ) { f, s, r, a, subjectRows ->
        RawData(f, s, r, a, subjectRows.associate { it.subject.id to it.subject.name })
    }

    /** null means "still loading". */
    val state: StateFlow<ProgressUiState?> = combine(raw, flashcards.observeAll(), range) { data, cards, days ->
        build(data, StudyQueue.summarize(cards, null), days)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun day(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    private fun build(data: RawData, cards: DeckSummary, rangeDays: Int): ProgressUiState {
        val today = LocalDate.now(zone)
        val first = today.minusDays(rangeDays - 1L)

        val doneSessions = data.sessions.map { it.session }.filter { it.status == SessionStatus.COMPLETED }

        // Every day on which the user did something counts as an active day.
        val active = HashSet<LocalDate>()
        data.focus.forEach { active += day(it.startedAt) }
        doneSessions.forEach { active += day(it.startAt) }
        data.reading.forEach { if (it.pagesRead > 0 || it.minutes > 0) active += day(it.loggedAt) }
        data.attempts.forEach { active += day(it.takenAt) }

        // Current streak: consecutive active days up to today (or up to yesterday if today is still empty).
        var streak = 0
        var cursor = if (today in active) today else today.minusDays(1)
        while (cursor in active) {
            streak++
            cursor = cursor.minusDays(1)
        }
        var best = 0
        var run = 0
        var previous: LocalDate? = null
        for (d in active.sorted()) {
            run = if (previous != null && d == previous.plusDays(1)) run + 1 else 1
            if (run > best) best = run
            previous = d
        }

        // Minutes per day and per subject inside the chosen range.
        val perDay = HashMap<LocalDate, Int>()
        val perSubject = HashMap<Long?, Int>()
        fun add(date: LocalDate, subjectId: Long?, minutes: Int) {
            if (date < first || date > today || minutes <= 0) return
            perDay[date] = (perDay[date] ?: 0) + minutes
            perSubject[subjectId] = (perSubject[subjectId] ?: 0) + minutes
        }
        data.focus.forEach { add(day(it.startedAt), it.subjectId, it.actualMinutes) }
        doneSessions.forEach { add(day(it.startAt), it.subjectId, it.durationMinutes) }

        val days = (0 until rangeDays).map { i ->
            val d = first.plusDays(i.toLong())
            DayBar(d, perDay[d] ?: 0)
        }
        val subjectList = perSubject.entries
            .map { SubjectTime(it.key, it.key?.let { id -> data.subjectNames[id] }, it.value) }
            .sortedByDescending { it.minutes }
            .take(6)

        val inRange = data.attempts.filter { day(it.takenAt) >= first }

        return ProgressUiState(
            rangeDays = rangeDays,
            streak = streak,
            bestStreak = best,
            activeToday = today in active,
            studyMinutes = days.sumOf { it.minutes },
            sessionsDone = doneSessions.count { day(it.startAt) in first..today },
            pagesRead = data.reading.filter { day(it.loggedAt) >= first }.sumOf { it.pagesRead },
            quizzesTaken = inRange.size,
            quizAverage = if (inRange.isEmpty()) null else inRange.map { it.percent }.average().toInt(),
            days = days,
            subjects = subjectList,
            cards = cards
        )
    }
}
