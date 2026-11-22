package com.studycompanion.data.local.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.studycompanion.domain.models.AssessmentStatus
import com.studycompanion.domain.models.AssessmentType

@Entity(tableName = "assessments")
data class AssessmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: AssessmentType = AssessmentType.CAT,
    val subjectId: Long? = null,
    val dueAt: Long,
    val status: AssessmentStatus = AssessmentStatus.UPCOMING,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    /** When true, the Assessments screen shows a live ticking countdown on this item. */
    @ColumnInfo(defaultValue = "0")
    val showCountdown: Boolean = false
)