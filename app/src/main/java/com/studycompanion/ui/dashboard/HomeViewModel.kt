package com.studycompanion.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studycompanion.data.local.entities.ReminderEntity
import com.studycompanion.data.local.entities.SessionWithSubject
import com.studycompanion.data.preferences.UserPreferences
import com.studycompanion.data.repository.AssessmentRepository
import com.studycompanion.data.repository.FocusRepository
import com.studycompanion.data.repository.ReminderRepository
import com.studycompanion.data.repository.SessionRepository
import com.studycompanion.domain.models.AssessmentType
import com.studycompanion.domain.models.ReminderStatus
import com.studycompanion.domain.models.SessionStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import com.studycompanion.data.repository.ReadingRepository
import com.studycompanion.data.repository.CountdownRepository
import com.studycompanion.data.repository.NotificationInboxRepository
import com.studycompanion.data.repository.FlashcardRepository
import com.studycompanion.data.local.entities.CountdownEntity
import com.studycompanion.domain.usecases.DeckSummary
import com.studycompanion.domain.usecases.StudyQueue

data class UpcomingItem(val title: String, val startAt: Long)

data class HomeAssessment(
    val id: Long,
    val title: String,
    val type: AssessmentType,
    val subjectName: String?,
    val subjectId: Long?,
    val dueAt: Long
)
data class HomeExtras(
    val cats: List<HomeAssessment>,
    val readingPages: Int,
    val readingTarget: Int,
    val cards: DeckSummary,
    val countdown: CountdownEntity?,
    val unreadNotifications: Int
)

data class HomeUiState(
    val completedMinutes: Int,
    val goalMinutes: Int,
    val pendingCount: Int,
    val missedCount: Int,
    val upcoming: List<UpcomingItem>,
    val assessments: List<HomeAssessment> = emptyList(),
    val readingPages: Int = 0,
    val readingTarget: Int = UserPreferences.DEFAULT_READING_PAGES,
    val cards: DeckSummary = DeckSummary(0, 0, 0),
    /** The nearest countdown that has not finished yet, or null. */
    val countdown: CountdownEntity? = null,
    val unreadNotifications: Int = 0
) {
    val progressPercent: Int
        get() = if (goalMinutes <= 0) 0 else (completedMinutes * 100 / goalMinutes).coerceIn(0, 100)
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    prefs: UserPreferences,
    sessions: SessionRepository,
    reminders: ReminderRepository,
    focus: FocusRepository,
    assessments: AssessmentRepository,
    reading: ReadingRepository,
    flashcards: FlashcardRepository,
    countdowns: CountdownRepository,
    inbox: NotificationInboxRepository
) : ViewModel() {

    val userName: StateFlow<String> = prefs.userName.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserPreferences.DEFAULT_NAME
    )

    /** Emits once a minute so "pending" turns into "missed" and countdowns refresh. */
    private val ticker = flow {
        while (true) {
            emit(Unit)
            delay(60_000)
        }
    }

    private val windowStart: Long = LocalDate.now().minusDays(7)
        .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private val todayStartMillis: Long = LocalDate.now()
        .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /** Upcoming CATs, refreshed every minute too (this also carries the ticker). */
    private val upcomingAssessments = combine(assessments.observeUpcoming(), ticker) { list, _ ->
        list.take(8).map {
            HomeAssessment(
                id = it.assessment.id,
                title = it.assessment.title,
                type = it.assessment.type,
                subjectName = it.subjectName,
                subjectId = it.assessment.subjectId,
                dueAt = it.assessment.dueAt
            )
        }
    }
    private val readingToday = combine(
        reading.observePagesSince(todayStartMillis),
        prefs.dailyReadingPages
    ) { pages, target -> pages to target }

    /** The CAT list and the reading numbers, combined so `uiState` stays at five flows. */
    private val cardSummary = combine(flashcards.observeAll(), ticker) { list, _ ->
        StudyQueue.summarize(list, null)
    }

    private val nextCountdown = combine(countdowns.observeAll(), ticker) { list, _ ->
        val now = System.currentTimeMillis()
        list.firstOrNull { it.dueAt > now }
    }

    private val extras = combine(
        upcomingAssessments, readingToday, cardSummary, nextCountdown, inbox.observeUnreadCount()
    ) { cats, reading, cards, countdown, unread ->
        HomeExtras(cats, reading.first, reading.second, cards, countdown, unread)
    }

    /** null means "still loading". */
    val uiState: StateFlow<HomeUiState?> = combine(
        sessions.observeSessions(windowStart),
        reminders.observeReminders(),
        prefs.dailyGoalMinutes,
        focus.observeMinutesSince(todayStartMillis),
        extras
    ) { sessionList, reminderList, goal, focusMinutes, extra ->
        buildState(sessionList, reminderList, goal, focusMinutes, extra)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private fun buildState(
        sessions: List<SessionWithSubject>,
        reminders: List<ReminderEntity>,
        goalMinutes: Int,
        focusMinutes: Int,
        extras: HomeExtras
    ): HomeUiState {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val todayStart = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
        val tomorrowStart = LocalDate.now(zone).plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()

        val today = sessions.map { it.session }.filter { it.startAt in todayStart until tomorrowStart }
        val completedMinutes = today
            .filter { it.status == SessionStatus.COMPLETED }
            .sumOf { it.durationMinutes } + focusMinutes
        val pending = today.count { it.status == SessionStatus.PLANNED && it.endAt >= now }
        val missed = sessions.map { it.session }.count {
            it.status == SessionStatus.MISSED ||
                    (it.status == SessionStatus.PLANNED && it.endAt < now)
        }

        // Reminders that belong to a session are already represented by that session.
        val linkedReminderIds = sessions.mapNotNull { it.session.reminderId }.toSet()
        val sessionItems = sessions.map { it.session }
            .filter { it.status == SessionStatus.PLANNED && it.startAt >= now }
            .map { UpcomingItem(it.title, it.startAt) }
        val reminderItems = reminders
            .filter {
                it.status == ReminderStatus.SCHEDULED &&
                        it.id !in linkedReminderIds &&
                        it.nextAlarmTime >= now
            }
            .map { UpcomingItem(it.title, it.nextAlarmTime) }

        return HomeUiState(
            completedMinutes = completedMinutes,
            goalMinutes = goalMinutes,
            pendingCount = pending,
            missedCount = missed,
            upcoming = (sessionItems + reminderItems).sortedBy { it.startAt }.take(3),
            assessments = extras.cats,
            readingPages = extras.readingPages,
            readingTarget = extras.readingTarget,
            cards = extras.cards,
            countdown = extras.countdown,
            unreadNotifications = extras.unreadNotifications
        )
    }
}