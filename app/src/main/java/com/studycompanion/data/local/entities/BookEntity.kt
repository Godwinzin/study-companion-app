package com.studycompanion.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.studycompanion.domain.models.BookStatus

@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val author: String = "",
    val totalPages: Int,
    val currentPage: Int = 0,
    val status: BookStatus = BookStatus.READING,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false
) {
    val progressPercent: Int
        get() = if (totalPages <= 0) 0 else (currentPage * 100 / totalPages).coerceIn(0, 100)
}