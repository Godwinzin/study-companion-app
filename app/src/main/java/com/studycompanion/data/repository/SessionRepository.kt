package com.studycompanion.data.repository

import com.studycompanion.data.local.dao.StudySessionDao
import com.studycompanion.data.local.entities.SessionWithSubject
import com.studycompanion.data.local.entities.StudySessionEntity
import com.studycompanion.domain.models.RepeatRule
import com.studycompanion.domain.models.SessionStatus
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class SessionRepository @Inject constructor(
    private val dao: StudySessionDao,
    private val reminderRepository: ReminderRepository
) {

    fun observeSessions(sinceMillis: Long): Flow<List<SessionWithSubject>> =
        dao.observeSince(sinceMillis)

    suspend fun addSession(
        title: String,
        subjectId: Long?,
        startAt: Long,
        durationMinutes: Int,
        remind: Boolean
    ) {
        val reminderId = if (remind && startAt > System.currentTimeMillis()) {
            reminderRepository.addReminder(title.trim(), startAt, RepeatRule.NONE)
        } else null

        dao.insert(
            StudySessionEntity(
                title = title.trim(),
                subjectId = subjectId,
                startAt = startAt,
                durationMinutes = durationMinutes,
                reminderId = reminderId
            )
        )
    }

    /** Edits every field. The reminder is created, moved or removed to match the switch. */
    suspend fun updateSession(
        session: StudySessionEntity,
        title: String,
        subjectId: Long?,
        startAt: Long,
        durationMinutes: Int,
        remind: Boolean
    ) {
        val cleanTitle = title.trim()
        val wantReminder = remind && startAt > System.currentTimeMillis()
        var reminderId = session.reminderId

        when {
            reminderId != null && !wantReminder -> {
                reminderRepository.deleteReminder(reminderId)
                reminderId = null
            }
            reminderId != null -> reminderRepository.updateReminder(reminderId, cleanTitle, startAt)
            wantReminder -> reminderId = reminderRepository.addReminder(cleanTitle, startAt, RepeatRule.NONE)
        }

        dao.update(
            session.copy(
                title = cleanTitle,
                subjectId = subjectId,
                startAt = startAt,
                durationMinutes = durationMinutes,
                status = SessionStatus.PLANNED,
                reminderId = reminderId,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    /** Completed or missed: the session is finished, so its reminder is no longer needed. */
    suspend fun setStatus(session: StudySessionEntity, status: SessionStatus) {
        session.reminderId?.let { reminderRepository.deleteReminder(it) }
        dao.update(
            session.copy(status = status, reminderId = null, updatedAt = System.currentTimeMillis())
        )
    }

    suspend fun deleteSession(session: StudySessionEntity) {
        session.reminderId?.let { reminderRepository.deleteReminder(it) }
        dao.softDelete(session.id, System.currentTimeMillis())
    }
}