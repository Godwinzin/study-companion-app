package com.studycompanion.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.studycompanion.data.local.entities.AssessmentEntity
import com.studycompanion.data.local.entities.AssessmentWithSubject
import kotlinx.coroutines.flow.Flow

@Dao
interface AssessmentDao {

    // status = 0 means UPCOMING
    @Query(
        """
        SELECT a.*, su.name AS subjectName
        FROM assessments a
        LEFT JOIN subjects su ON su.id = a.subjectId
        WHERE a.isDeleted = 0 AND a.status = 0
        ORDER BY a.dueAt
        """
    )
    fun observeUpcoming(): Flow<List<AssessmentWithSubject>>

    @Insert
    suspend fun insert(assessment: AssessmentEntity): Long

    @Update
    suspend fun update(assessment: AssessmentEntity)

    @Query("UPDATE assessments SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: Long, now: Long)

    @Query("SELECT * FROM assessments WHERE isDeleted = 0 AND status = 0")
    suspend fun getUpcoming(): List<AssessmentEntity>
}