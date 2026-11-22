package com.studycompanion.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.studycompanion.data.local.entities.SubjectEntity
import com.studycompanion.data.local.entities.SubjectWithCounts
import kotlinx.coroutines.flow.Flow

@Dao
abstract class SubjectDao {

    // status = 2 means COMPLETED (see TopicStatus.code)
    @Query(
        """
        SELECT s.*,
            (SELECT COUNT(*) FROM topics t
                WHERE t.subjectId = s.id AND t.isDeleted = 0) AS totalTopics,
            (SELECT COUNT(*) FROM topics t
                WHERE t.subjectId = s.id AND t.isDeleted = 0 AND t.status = 2) AS completedTopics
        FROM subjects s
        WHERE s.isDeleted = 0
        ORDER BY s.name COLLATE NOCASE
        """
    )
    abstract fun observeAllWithCounts(): Flow<List<SubjectWithCounts>>

    @Query("SELECT * FROM subjects WHERE id = :id AND isDeleted = 0")
    abstract fun observeById(id: Long): Flow<SubjectEntity?>

    @Insert
    abstract suspend fun insert(subject: SubjectEntity): Long

    @Update
    abstract suspend fun update(subject: SubjectEntity)

    @Query("UPDATE subjects SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    abstract suspend fun softDeleteSubject(id: Long, now: Long)

    @Query("UPDATE topics SET isDeleted = 1, updatedAt = :now WHERE subjectId = :subjectId")
    abstract suspend fun softDeleteTopicsOf(subjectId: Long, now: Long)

    /** Deletes a subject and its topics together, or not at all. */
    @Transaction
    open suspend fun softDeleteWithTopics(id: Long, now: Long) {
        softDeleteTopicsOf(id, now)
        softDeleteSubject(id, now)
    }
}