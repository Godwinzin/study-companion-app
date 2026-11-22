package com.studycompanion.ui.reading

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.studycompanion.data.local.entities.BookEntity
import com.studycompanion.data.preferences.UserPreferences
import com.studycompanion.data.repository.ReadingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import com.studycompanion.data.preferences.ActiveReading

data class ReadingToday(val pages: Int, val target: Int)

@HiltViewModel
class ReadingViewModel @Inject constructor(
    private val repository: ReadingRepository,
    private val prefs: UserPreferences
) : ViewModel() {

    /** null means "still loading". */
    val books: StateFlow<List<BookEntity>?> = repository.observeBooks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    /** The reading session currently running, or null. */
    val active: StateFlow<ActiveReading?> = prefs.activeReading
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun startReading(bookId: Long) {
        viewModelScope.launch { prefs.startActiveReading(bookId, System.currentTimeMillis()) }
    }

    fun cancelReading() {
        viewModelScope.launch { prefs.clearActiveReading() }
    }

    /** Start of today, re-checked every minute so the count resets after midnight. */
    private val dayStart = flow {
        while (true) {
            emit(LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli())
            delay(60_000)
        }
    }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    val today: StateFlow<ReadingToday> = combine(
        dayStart.flatMapLatest { repository.observePagesSince(it) },
        prefs.dailyReadingPages
    ) { pages, target -> ReadingToday(pages, target) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            ReadingToday(0, UserPreferences.DEFAULT_READING_PAGES)
        )

    fun setTarget(pages: Int) {
        viewModelScope.launch { prefs.setDailyReadingPages(pages) }
    }

    fun addBook(title: String, author: String, totalPages: Int, currentPage: Int) {
        viewModelScope.launch { repository.addBook(title, author, totalPages, currentPage) }
    }

    fun updateBook(book: BookEntity, title: String, author: String, totalPages: Int, currentPage: Int) {
        viewModelScope.launch { repository.updateBook(book, title, author, totalPages, currentPage) }
    }

    fun logReading(book: BookEntity, pages: Int, minutes: Int, endTimer: Boolean = false) {
        viewModelScope.launch {
            repository.logReading(book, pages, minutes)
            if (endTimer) prefs.clearActiveReading()
        }
    }

    fun markFinished(book: BookEntity) {
        viewModelScope.launch { repository.markFinished(book) }
    }

    fun deleteBook(book: BookEntity) {
        viewModelScope.launch { repository.deleteBook(book) }
    }
}