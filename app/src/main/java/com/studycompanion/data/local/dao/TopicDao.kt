package com.studycompanion.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.studycompanion.data.local.entities.TopicEntity
import com.studycompanion.domain.models.TopicStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface TopicDao {

    @Query("SELECT * FROM topics WHERE subjectId = :subjectId AND isDeleted = 0 ORDER BY createdAt")
    fun observeBySubject(subjectId: Long): Flow<List<TopicEntity>>

    @Insert
    suspend fun insert(topic: TopicEntity): Long

    @Update
    suspend fun update(topic: TopicEntity)

    @Query("UPDATE topics SET status = :status, updatedAt = :now WHERE id = :id")
    suspend fun updateStatus(id: Long, status: TopicStatus, now: Long)

    @Query("UPDATE topics SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: Long, now: Long)
}