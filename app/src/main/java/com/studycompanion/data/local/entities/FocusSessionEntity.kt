package com.studycompanion.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.studycompanion.domain.models.FocusStatus

@Entity(tableName = "focus_sessions")
data class FocusSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val subjectId: Long? = null,
    val plannedMinutes: Int,
    val startedAt: Long,
    /** While RUNNING: the moment the timer finishes. */
    val endAt: Long,
    /** While PAUSED: how much time was left. */
    val remainingMs: Long? = null,
    val status: FocusStatus = FocusStatus.RUNNING,
    /** Minutes actually focused. Filled in when the session is completed or stopped. */
    val actualMinutes: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
)