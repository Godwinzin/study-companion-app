package com.studycompanion.data.repository

import com.studycompanion.data.local.dao.ReminderDao
import com.studycompanion.data.local.entities.ReminderEntity
import com.studycompanion.domain.models.ReminderStatus
import com.studycompanion.domain.models.RepeatRule
import com.studycompanion.notifications.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject
import com.studycompanion.notifications.NotificationHelper

class ReminderRepository @Inject constructor(
    private val dao: ReminderDao,
    private val scheduler: ReminderScheduler,
    private val notificationHelper: NotificationHelper
) {

    fun observeReminders(): Flow<List<ReminderEntity>> = dao.observeAll()

    suspend fun addReminder(
        title: String,
        triggerAt: Long,
        repeatRule: RepeatRule,
        assessmentId: Long? = null
    ): Long {
        val id = dao.insert(
            ReminderEntity(
                title = title.trim(),
                triggerAt = triggerAt,
                repeatRule = repeatRule,
                assessmentId = assessmentId
            )
        )
        dao.getById(id)?.let { scheduler.schedule(it) }
        return id
    }

    /** Removes every reminder (and any visible notification) belonging to a CAT. */
    suspend fun deleteRemindersForAssessment(assessmentId: Long) {
        dao.getByAssessment(assessmentId).forEach { deleteReminder(it.id) }
    }

    suspend fun deleteReminder(id: Long) {
        dao.softDelete(id, System.currentTimeMillis())
        scheduler.cancel(id)
        notificationHelper.cancel(id)
    }

    /**
     * Called when an alarm fires. Updates the stored state, arms the next alarm for
     * recurring reminders, and returns the reminder to notify about (or null to ignore).
     */
    suspend fun onAlarmFired(id: Long): ReminderEntity? {
        val reminder = dao.getById(id) ?: return null
        val now = System.currentTimeMillis()
        val recurring = reminder.repeatRule != RepeatRule.NONE

        val updated = when {
            // A snooze alarm: clear the snooze. A one-time reminder returns to FIRED.
            reminder.snoozedUntil != null -> reminder.copy(
                snoozedUntil = null,
                status = if (recurring) reminder.status else ReminderStatus.FIRED
            )
            recurring -> {
                // Duplicate alarm for an occurrence that was already handled.
                if (reminder.triggerAt > now + DUPLICATE_GUARD_MS) return null
                reminder.copy(triggerAt = nextOccurrence(reminder.triggerAt, reminder.repeatRule, now))
            }
            reminder.status != ReminderStatus.SCHEDULED -> return null
            else -> reminder.copy(status = ReminderStatus.FIRED)
        }.copy(updatedAt = now)

        dao.update(updated)
        if (recurring) scheduler.schedule(updated) // arm the next occurrence right away
        return updated
    }

    suspend fun complete(id: Long) {
        val reminder = dao.getById(id) ?: return
        if (reminder.repeatRule == RepeatRule.NONE) {
            dao.update(
                reminder.copy(
                    status = ReminderStatus.COMPLETED,
                    snoozedUntil = null,
                    updatedAt = System.currentTimeMillis()
                )
            )
            scheduler.cancel(id)
            notificationHelper.cancel(id)
        }
    }

    suspend fun skip(id: Long) {
        val reminder = dao.getById(id) ?: return
        if (reminder.repeatRule == RepeatRule.NONE) {
            dao.update(
                reminder.copy(
                    status = ReminderStatus.SKIPPED,
                    snoozedUntil = null,
                    updatedAt = System.currentTimeMillis()
                )
            )
            scheduler.cancel(id)
            notificationHelper.cancel(id)
        }
    }

    suspend fun snooze(id: Long, minutes: Int) {
        val reminder = dao.getById(id) ?: return
        val now = System.currentTimeMillis()
        val updated = reminder.copy(
            snoozedUntil = now + minutes * 60_000L,
            status = if (reminder.repeatRule == RepeatRule.NONE) ReminderStatus.SCHEDULED else reminder.status,
            updatedAt = now
        )
        dao.update(updated)
        scheduler.schedule(updated)
    }

    /**
     * Rebuilds every alarm from the database. Runs after a reboot, an app update, a clock or
     * time-zone change, and every time the app starts.
     */
    suspend fun rescheduleAll() {
        val now = System.currentTimeMillis()
        dao.getAllActive().forEach { reminder ->
            val recurring = reminder.repeatRule != RepeatRule.NONE
            when {
                !recurring && reminder.status != ReminderStatus.SCHEDULED ->
                    scheduler.cancel(reminder.id)

                reminder.nextAlarmTime > now -> scheduler.schedule(reminder)

                // Recurring and long overdue (phone was off): skip ahead silently.
                recurring && reminder.snoozedUntil == null &&
                        now - reminder.triggerAt > MISSED_GRACE_MS -> {
                    val advanced = reminder.copy(
                        triggerAt = nextOccurrence(reminder.triggerAt, reminder.repeatRule, now),
                        updatedAt = now
                    )
                    dao.update(advanced)
                    scheduler.schedule(advanced)
                }

                // Due now or just missed: notify in a few seconds.
                else -> scheduler.schedule(reminder, atMillis = now + 3_000)
            }
        }
    }
    suspend fun updateReminder(id: Long, title: String, newTriggerAt: Long) {
        val reminder = dao.getById(id) ?: return
        val updated = reminder.copy(
            title = title,
            triggerAt = newTriggerAt,
            status = ReminderStatus.SCHEDULED,
            snoozedUntil = null,
            updatedAt = System.currentTimeMillis()
        )
        dao.update(updated)
        scheduler.schedule(updated)
        notificationHelper.cancel(id)
    }

    /** First occurrence after [now], stepping from [from] by one day or one week. */
    private fun nextOccurrence(from: Long, rule: RepeatRule, now: Long): Long {
        var time = Instant.ofEpochMilli(from).atZone(ZoneId.systemDefault())
        do {
            time = when (rule) {
                RepeatRule.DAILY -> time.plusDays(1)
                RepeatRule.WEEKLY -> time.plusWeeks(1)
                RepeatRule.NONE -> return from
            }
        } while (time.toInstant().toEpochMilli() <= now)
        return time.toInstant().toEpochMilli()
    }

    private companion object {
        const val DUPLICATE_GUARD_MS = 60_000L
        const val MISSED_GRACE_MS = 60_000L
    }
}