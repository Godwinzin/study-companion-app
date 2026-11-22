package com.studycompanion.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.studycompanion.domain.models.SessionStatus

@Entity(tableName = "study_sessions")
data class StudySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val subjectId: Long? = null,
    val startAt: Long,
    val durationMinutes: Int,
    val status: SessionStatus = SessionStatus.PLANNED,
    /** The reminder that notifies about this session, if any. Reminders are separate records. */
    val reminderId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
) {
    val endAt: Long get() = startAt + durationMinutes * 60_000L
}