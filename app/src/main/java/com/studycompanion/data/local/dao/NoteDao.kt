package com.studycompanion.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.studycompanion.data.local.entities.NoteEntity
import com.studycompanion.data.local.entities.NoteWithSubject
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteDao {

    @Query(
        """
        SELECT n.*, su.name AS subjectName
        FROM notes n
        LEFT JOIN subjects su ON su.id = n.subjectId
        WHERE n.isDeleted = 0
        ORDER BY n.isPinned DESC, n.updatedAt DESC
        """
    )
    fun observeAll(): Flow<List<NoteWithSubject>>

    @Query("SELECT * FROM notes WHERE id = :id AND isDeleted = 0")
    suspend fun getById(id: Long): NoteEntity?

    @Insert
    suspend fun insert(note: NoteEntity): Long

    @Query("UPDATE notes SET title = :title, body = :body, spans = :spans, subjectId = :subjectId, updatedAt = :now WHERE id = :id")
    suspend fun updateContent(id: Long, title: String, body: String, spans: String, subjectId: Long?, now: Long)

    @Query("UPDATE notes SET isDeleted = 1 WHERE id = :id")
    suspend fun softDelete(id: Long)

    @Query("UPDATE notes SET isDeleted = 0 WHERE id = :id")
    suspend fun restore(id: Long)

    @Query("UPDATE notes SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)
}