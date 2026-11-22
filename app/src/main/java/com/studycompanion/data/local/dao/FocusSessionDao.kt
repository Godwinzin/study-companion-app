package com.studycompanion.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.studycompanion.data.local.entities.FocusLogRow
import com.studycompanion.data.local.entities.FocusSessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FocusSessionDao {

    // status 0 = RUNNING, 1 = PAUSED, 2 = COMPLETED, 3 = CANCELLED
    @Query("SELECT * FROM focus_sessions WHERE status IN (0, 1) AND isDeleted = 0 ORDER BY id DESC LIMIT 1")
    fun observeActive(): Flow<FocusSessionEntity?>

    @Query("SELECT * FROM focus_sessions WHERE status IN (0, 1) AND isDeleted = 0")
    suspend fun getActive(): List<FocusSessionEntity>

    @Query("SELECT * FROM focus_sessions WHERE id = :id")
    suspend fun getById(id: Long): FocusSessionEntity?

    @Query(
        """
        SELECT COALESCE(SUM(actualMinutes), 0) FROM focus_sessions
        WHERE status IN (2, 3) AND isDeleted = 0 AND startedAt >= :since
        """
    )
    fun observeMinutesSince(since: Long): Flow<Int>

    @Query(
        "SELECT COUNT(*) FROM focus_sessions WHERE status = 2 AND isDeleted = 0 AND startedAt >= :since"
    )
    fun observeCompletedCountSince(since: Long): Flow<Int>

    /** Start times of sessions that counted, newest first, used to work out the daily streak. */
    @Query(
        """
        SELECT startedAt FROM focus_sessions
        WHERE status IN (2, 3) AND actualMinutes > 0 AND isDeleted = 0 AND startedAt >= :since
        ORDER BY startedAt DESC
        """
    )
    fun observeStartTimesSince(since: Long): Flow<List<Long>>

    @Query(
        """
        SELECT startedAt, actualMinutes, subjectId FROM focus_sessions
        WHERE status IN (2, 3) AND isDeleted = 0 AND startedAt >= :since
        """
    )
    fun observeLogsSince(since: Long): Flow<List<FocusLogRow>>

    @Insert
    suspend fun insert(session: FocusSessionEntity): Long

    @Update
    suspend fun update(session: FocusSessionEntity)
}