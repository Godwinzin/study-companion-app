package com.studycompanion.data.repository

import com.studycompanion.data.local.dao.AssessmentDao
import com.studycompanion.data.local.entities.AssessmentEntity
import com.studycompanion.data.local.entities.AssessmentWithSubject
import com.studycompanion.domain.models.AssessmentStatus
import com.studycompanion.domain.models.AssessmentType
import com.studycompanion.domain.models.RepeatRule
import com.studycompanion.domain.usecases.AssessmentReminderPlan
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import com.studycompanion.data.preferences.UserPreferences
import kotlinx.coroutines.flow.first

class AssessmentRepository @Inject constructor(
    private val dao: AssessmentDao,
    private val reminders: ReminderRepository,
    private val prefs: UserPreferences
) {

    fun observeUpcoming(): Flow<List<AssessmentWithSubject>> = dao.observeUpcoming()

    suspend fun add(
        title: String,
        type: AssessmentType,
        subjectId: Long?,
        dueAt: Long,
        showCountdown: Boolean = false
    ) {
        val clean = title.trim()
        val id = dao.insert(
            AssessmentEntity(
                title = clean, type = type, subjectId = subjectId, dueAt = dueAt, showCountdown = showCountdown
            )
        )
        createReminders(id, clean, dueAt)
    }

    /** Saves the changes and rebuilds the reminder ladder for the new date. */
    suspend fun update(
        assessment: AssessmentEntity,
        title: String,
        type: AssessmentType,
        subjectId: Long?,
        dueAt: Long,
        showCountdown: Boolean = false
    ) {
        val clean = title.trim()
        reminders.deleteRemindersForAssessment(assessment.id)
        dao.update(
            assessment.copy(
                title = clean,
                type = type,
                subjectId = subjectId,
                dueAt = dueAt,
                showCountdown = showCountdown,
                updatedAt = System.currentTimeMillis()
            )
        )
        createReminders(assessment.id, clean, dueAt)
    }

    suspend fun markDone(assessment: AssessmentEntity) {
        reminders.deleteRemindersForAssessment(assessment.id)
        dao.update(
            assessment.copy(status = AssessmentStatus.DONE, updatedAt = System.currentTimeMillis())
        )
    }

    suspend fun delete(assessment: AssessmentEntity) {
        reminders.deleteRemindersForAssessment(assessment.id)
        dao.softDelete(assessment.id, System.currentTimeMillis())
    }

    private suspend fun createReminders(assessmentId: Long, label: String, dueAt: Long) {
        val morning = prefs.morningReminderMinutes.first()
        AssessmentReminderPlan.build(label, dueAt, morningMinutes = morning).forEach { step ->
            reminders.addReminder(step.title, step.triggerAt, RepeatRule.NONE, assessmentId)
        }
    }

    /** Rebuilds the ladder of every upcoming CAT, used when the morning time changes. */
    suspend fun rebuildUpcomingReminders() {
        dao.getUpcoming().forEach { a ->
            reminders.deleteRemindersForAssessment(a.id)
            createReminders(a.id, a.title, a.dueAt)
        }
    }
}