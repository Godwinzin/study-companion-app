package com.studycompanion.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.studycompanion.data.local.entities.BookEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {

    // status 0 = READING comes first, finished books sink to the bottom.
    @Query("SELECT * FROM books WHERE isDeleted = 0 ORDER BY status, updatedAt DESC")
    fun observeAll(): Flow<List<BookEntity>>

    @Insert
    suspend fun insert(book: BookEntity): Long

    @Update
    suspend fun update(book: BookEntity)

    @Query("UPDATE books SET isDeleted = 1, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: Long, now: Long)
}