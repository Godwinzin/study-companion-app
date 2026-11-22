package com.studycompanion.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.studycompanion.data.local.entities.SessionWithSubject
import com.studycompanion.data.local.entities.StudySessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StudySessionDao {

    // status = 0 means PLANNED. Older completed/missed sessions are hidden from the agenda.
    @Query(
        """
        SELECT st.*, su.name AS subjectName
        FROM study_sessions st
        LEFT JOIN subjects su ON su.id = st.subjectId
        WHERE st.isDeleted = 0 AND (st.status = 0 OR st.startAt >= :sinceMillis)
        ORDER BY st.startAt
        """
    )
    fun observeSince(sinceMillis: Long): Flow<List<SessionWithSubject>>

    @Insert
    suspend fun insert(session: StudySessionEntity): Long

    @Update
    suspend fun update(session: StudySessionEntity)

    @Query("UPDATE study_sessions SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: Long, now: Long)
}