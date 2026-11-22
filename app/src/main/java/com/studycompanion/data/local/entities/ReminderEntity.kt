package com.studycompanion.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.studycompanion.domain.models.ReminderStatus
import com.studycompanion.domain.models.RepeatRule

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    /** Epoch millis of the next regular occurrence. */
    val triggerAt: Long,
    val repeatRule: RepeatRule = RepeatRule.NONE,
    val status: ReminderStatus = ReminderStatus.SCHEDULED,
    /** If set, the alarm is a snooze and fires at this time instead of triggerAt. */
    val snoozedUntil: Long? = null,
    /** Set when this reminder belongs to a CAT, exam or assignment. */
    val assessmentId: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
) {
    val nextAlarmTime: Long get() = snoozedUntil ?: triggerAt
}