package com.studycompanion.data.repository

import com.studycompanion.data.local.dao.FocusSessionDao
import com.studycompanion.data.local.entities.FocusLogRow
import com.studycompanion.data.local.entities.FocusSessionEntity
import com.studycompanion.domain.models.FocusStatus
import com.studycompanion.notifications.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class FocusRepository @Inject constructor(
    private val dao: FocusSessionDao,
    private val scheduler: ReminderScheduler
) {

    fun observeActive(): Flow<FocusSessionEntity?> = dao.observeActive()
    fun observeMinutesSince(since: Long): Flow<Int> = dao.observeMinutesSince(since)
    fun observeCompletedCountSince(since: Long): Flow<Int> = dao.observeCompletedCountSince(since)

    fun observeLogsSince(since: Long): Flow<List<FocusLogRow>> = dao.observeLogsSince(since)
    fun observeStartTimesSince(since: Long): Flow<List<Long>> = dao.observeStartTimesSince(since)

    suspend fun start(subjectId: Long?, minutes: Int) {
        if (dao.getActive().isNotEmpty()) return // only one timer at a time
        val now = System.currentTimeMillis()
        val endAt = now + minutes * 60_000L
        val id = dao.insert(
            FocusSessionEntity(
                subjectId = subjectId,
                plannedMinutes = minutes,
                startedAt = now,
                endAt = endAt
            )
        )
        scheduler.scheduleFocus(id, endAt)
    }

    suspend fun pause(id: Long) {
        val session = dao.getById(id) ?: return
        if (session.status != FocusStatus.RUNNING) return
        val now = System.currentTimeMillis()
        dao.update(
            session.copy(
                status = FocusStatus.PAUSED,
                remainingMs = (session.endAt - now).coerceAtLeast(0),
                updatedAt = now
            )
        )
        scheduler.cancelFocus(id)
    }

    suspend fun resume(id: Long) {
        val session = dao.getById(id) ?: return
        if (session.status != FocusStatus.PAUSED) return
        val now = System.currentTimeMillis()
        val endAt = now + (session.remainingMs ?: 0L)
        dao.update(
            session.copy(status = FocusStatus.RUNNING, endAt = endAt, remainingMs = null, updatedAt = now)
        )
        scheduler.scheduleFocus(id, endAt)
    }

    /** Stops early. The minutes already focused still count. */
    suspend fun stop(id: Long) {
        val session = dao.getById(id) ?: return
        if (session.status != FocusStatus.RUNNING && session.status != FocusStatus.PAUSED) return
        val now = System.currentTimeMillis()
        val remaining = if (session.status == FocusStatus.PAUSED) {
            session.remainingMs ?: 0L
        } else {
            (session.endAt - now).coerceAtLeast(0)
        }
        val elapsedMs = (session.plannedMinutes * 60_000L - remaining).coerceAtLeast(0)
        dao.update(
            session.copy(
                status = FocusStatus.CANCELLED,
                actualMinutes = (elapsedMs / 60_000L).toInt(),
                remainingMs = null,
                updatedAt = now
            )
        )
        scheduler.cancelFocus(id)
    }

    /**
     * Called when the alarm fires or the screen sees zero. Only the first caller gets the
     * completed session back, so the notification is posted once.
     */
    suspend fun onTimerFinished(id: Long): FocusSessionEntity? {
        val session = dao.getById(id) ?: return null
        if (session.status != FocusStatus.RUNNING) return null
        val now = System.currentTimeMillis()
        if (session.endAt > now + 2_000) return null // not finished yet

        val done = session.copy(
            status = FocusStatus.COMPLETED,
            actualMinutes = session.plannedMinutes,
            remainingMs = null,
            updatedAt = now
        )
        dao.update(done)
        scheduler.cancelFocus(id)
        return done
    }

    /** After a restart or app start: re-arm the alarm, or close a timer that ended meanwhile. */
    suspend fun restore() {
        val now = System.currentTimeMillis()
        dao.getActive().forEach { session ->
            if (session.status != FocusStatus.RUNNING) return@forEach
            if (session.endAt <= now) {
                dao.update(
                    session.copy(
                        status = FocusStatus.COMPLETED,
                        actualMinutes = session.plannedMinutes,
                        updatedAt = now
                    )
                )
            } else {
                scheduler.scheduleFocus(session.id, session.endAt)
            }
        }
    }
}