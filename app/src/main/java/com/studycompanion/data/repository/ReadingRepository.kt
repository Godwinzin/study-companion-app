package com.studycompanion.data.repository

import com.studycompanion.data.local.dao.BookDao
import com.studycompanion.data.local.dao.ReadingLogDao
import com.studycompanion.data.local.entities.BookEntity
import com.studycompanion.data.local.entities.ReadingLogEntity
import com.studycompanion.domain.models.BookStatus
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ReadingRepository @Inject constructor(
    private val books: BookDao,
    private val logs: ReadingLogDao
) {

    fun observeBooks(): Flow<List<BookEntity>> = books.observeAll()

    fun observeLogsSince(since: Long): Flow<List<ReadingLogEntity>> = logs.observeLogsSince(since)

    fun observePagesSince(since: Long): Flow<Int> = logs.observePagesSince(since)

    suspend fun addBook(title: String, author: String, totalPages: Int, currentPage: Int) {
        books.insert(
            BookEntity(
                title = title.trim(),
                author = author.trim(),
                totalPages = totalPages,
                currentPage = currentPage,
                status = if (currentPage >= totalPages) BookStatus.FINISHED else BookStatus.READING
            )
        )
    }

    suspend fun updateBook(book: BookEntity, title: String, author: String, totalPages: Int, currentPage: Int) {
        books.update(
            book.copy(
                title = title.trim(),
                author = author.trim(),
                totalPages = totalPages,
                currentPage = currentPage,
                status = if (currentPage >= totalPages) BookStatus.FINISHED else BookStatus.READING,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    /** Moves the current page forward and records the session. Reaching the end finishes the book. */
    suspend fun logReading(book: BookEntity, pages: Int, minutes: Int) {
        val newPage = (book.currentPage + pages).coerceAtMost(book.totalPages)
        val counted = newPage - book.currentPage
        if (counted > 0 || minutes > 0) {
            logs.insert(ReadingLogEntity(bookId = book.id, pagesRead = counted, minutes = minutes))
        }
        books.update(
            book.copy(
                currentPage = newPage,
                status = if (newPage >= book.totalPages) BookStatus.FINISHED else BookStatus.READING,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun markFinished(book: BookEntity) {
        books.update(
            book.copy(
                currentPage = book.totalPages,
                status = BookStatus.FINISHED,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteBook(book: BookEntity) {
        books.softDelete(book.id, System.currentTimeMillis())
    }
}