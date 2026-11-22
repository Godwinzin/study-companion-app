package com.studycompanion.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.studycompanion.data.local.entities.CountdownEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CountdownDao {

    @Query("SELECT * FROM countdowns WHERE isDeleted = 0 ORDER BY dueAt")
    fun observeAll(): Flow<List<CountdownEntity>>

    @Insert
    suspend fun insert(countdown: CountdownEntity): Long

    @Update
    suspend fun update(countdown: CountdownEntity)

    @Query("UPDATE countdowns SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: Long, now: Long)
}
