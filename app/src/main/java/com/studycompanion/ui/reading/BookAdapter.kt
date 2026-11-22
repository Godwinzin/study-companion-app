package com.studycompanion.ui.reading

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.studycompanion.R
import com.studycompanion.data.local.entities.BookEntity
import com.studycompanion.databinding.ItemBookBinding
import com.studycompanion.domain.models.BookStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

class BookAdapter(
    private val onClick: (BookEntity) -> Unit,
    private val onUpdate: (BookEntity) -> Unit
) : ListAdapter<BookEntity, BookAdapter.ViewHolder>(Diff) {

    class ViewHolder(val binding: ItemBookBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemBookBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val book = getItem(position)
        val context = holder.itemView.context
        val finished = book.status == BookStatus.FINISHED

        with(holder.binding) {
            titleText.text = book.title
            authorText.text = if (book.author.isNotBlank()) {
                context.getString(R.string.book_author_pages, book.author, book.totalPages)
            } else {
                context.getString(R.string.book_total_pages_only, book.totalPages)
            }
            bookProgress.progress = book.progressPercent
            pagesText.text = context.getString(R.string.book_pages_progress, book.currentPage, book.totalPages)
            percentText.text = if (finished) {
                context.getString(R.string.book_finished_label)
            } else {
                context.getString(R.string.book_percent_format, book.progressPercent)
            }

            // "Last read" is the last time this book was updated, which is when pages were logged.
            lastReadText.text = if (book.currentPage == 0 && !finished) {
                context.getString(R.string.book_not_started)
            } else {
                val zone = ZoneId.systemDefault()
                val days = ChronoUnit.DAYS.between(
                    Instant.ofEpochMilli(book.updatedAt).atZone(zone).toLocalDate(),
                    LocalDate.now(zone)
                ).toInt().coerceAtLeast(0)
                when (days) {
                    0 -> context.getString(R.string.book_read_today)
                    1 -> context.getString(R.string.book_read_yesterday)
                    else -> context.getString(R.string.book_read_days_ago, days)
                }
            }

            updateButton.isVisible = !finished
            updateButton.setOnClickListener { onUpdate(book) }
            menuButton.setOnClickListener { onClick(book) }
            root.setOnClickListener { onClick(book) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<BookEntity>() {
        override fun areItemsTheSame(a: BookEntity, b: BookEntity) = a.id == b.id
        override fun areContentsTheSame(a: BookEntity, b: BookEntity) = a == b
    }
}
