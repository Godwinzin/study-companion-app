package com.studycompanion.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.studycompanion.data.local.entities.ReadingLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadingLogDao {

    @Insert
    suspend fun insert(log: ReadingLogEntity): Long

    @Query("SELECT * FROM reading_logs WHERE loggedAt >= :since")
    fun observeLogsSince(since: Long): Flow<List<ReadingLogEntity>>

    @Query("SELECT COALESCE(SUM(pagesRead), 0) FROM reading_logs WHERE loggedAt >= :since")
    fun observePagesSince(since: Long): Flow<Int>
}