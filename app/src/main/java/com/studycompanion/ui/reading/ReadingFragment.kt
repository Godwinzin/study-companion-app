package com.studycompanion.ui.reading

import android.os.Bundle
import android.text.Spannable
import android.text.SpannableString
import android.text.style.AbsoluteSizeSpan
import android.text.style.ForegroundColorSpan
import android.view.View
import android.view.WindowManager
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.studycompanion.R
import com.studycompanion.data.local.entities.BookEntity
import com.studycompanion.databinding.DialogBookFormBinding
import com.studycompanion.databinding.DialogLogReadingBinding
import com.studycompanion.databinding.DialogSingleNumberBinding
import com.studycompanion.databinding.FragmentReadingBinding
import com.studycompanion.domain.models.BookStatus
import com.studycompanion.ui.common.Dialogs
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.max

@AndroidEntryPoint
class ReadingFragment : Fragment(R.layout.fragment_reading) {

    private var _binding: FragmentReadingBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ReadingViewModel by viewModels()

    private lateinit var adapter: BookAdapter
    private var allBooks: List<BookEntity> = emptyList()
    private var showArchive = false

    private var activeBook: BookEntity? = null
    private var activeStartedAt = 0L

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentReadingBinding.bind(view)

        adapter = BookAdapter(
            onClick = { book -> showOptions(book) },
            onUpdate = { book -> showLogDialog(book) }
        )
        binding.booksRecycler.adapter = adapter
        binding.booksRecycler.isNestedScrollingEnabled = false
        binding.addBookTitle.setText(R.string.reading_add_card_title)

        binding.addBookFab.setOnClickListener { showBookDialog(null) }
        binding.addBookCard.setOnClickListener { showBookDialog(null) }
        binding.todayCard.setOnClickListener { showTargetDialog(viewModel.today.value.target) }
        binding.goalSettingsButton.setOnClickListener { showTargetDialog(viewModel.today.value.target) }
        binding.archiveToggle.setOnClickListener {
            showArchive = !showArchive
            renderBooks()
        }
        binding.stopReadingButton.setOnClickListener {
            val book = activeBook ?: return@setOnClickListener
            val minutes = max(1, ((System.currentTimeMillis() - activeStartedAt) / 60_000).toInt())
            showLogDialog(book, prefillMinutes = minutes, endTimer = true)
        }
        binding.discardReadingButton.setOnClickListener { viewModel.cancelReading() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.books.collect { books ->
                        if (books == null) return@collect
                        allBooks = books
                        renderBooks()
                    }
                }
                launch {
                    viewModel.today.collect { today ->
                        val percent =
                            if (today.target <= 0) 0 else (today.pages * 100 / today.target).coerceIn(0, 100)
                        binding.todayValueText.text = emphasizeFirstWord(
                            getString(R.string.reading_today_slash, today.pages, today.target)
                        )
                        binding.todayProgress.progress = percent
                        binding.todayPercentText.text = getString(R.string.book_percent_format, percent)
                        binding.goalStatusText.setText(
                            if (today.pages >= today.target) R.string.reading_status_done
                            else R.string.reading_status_in_progress
                        )
                    }
                }
                launch {
                    combine(viewModel.books, viewModel.active) { books, active -> books to active }
                        .collect { (books, active) ->
                            val book = books?.firstOrNull { it.id == active?.bookId }
                            // The book was deleted while the timer ran.
                            if (active != null && books != null && book == null) {
                                viewModel.cancelReading()
                            }
                            activeBook = book
                            activeStartedAt = active?.startedAt ?: 0L
                            binding.readingBanner.isVisible = book != null
                            binding.bannerTitle.text = book?.title.orEmpty()
                            updateTimer()
                        }
                }
                launch {
                    while (true) {
                        updateTimer()
                        delay(1_000)
                    }
                }
            }
        }
    }

    /** Shows either the books being read or the archive of finished ones. */
    private fun renderBooks() {
        if (_binding == null) return
        val current = allBooks.filter { it.status != BookStatus.FINISHED }
        val finished = allBooks.filter { it.status == BookStatus.FINISHED }
        val shown = if (showArchive) finished else current

        adapter.submitList(shown)
        binding.sectionTitle.setText(
            if (showArchive) R.string.reading_archive_title else R.string.reading_current_title
        )
        binding.sectionCount.text = shown.size.toString()
        binding.archiveToggle.setText(
            if (showArchive) R.string.reading_back_to_current else R.string.reading_view_archive
        )
        binding.archiveToggle.isVisible = showArchive || finished.isNotEmpty()
        binding.booksRecycler.isVisible = shown.isNotEmpty()
        binding.archiveEmptyText.isVisible = showArchive && finished.isEmpty()
        binding.addBookCard.isVisible = !showArchive
    }

    /** Large number first, then the rest in a smaller, softer style: "0" then "/ 50 pages". */
    private fun emphasizeFirstWord(text: String): CharSequence {
        val end = text.indexOf(' ').let { if (it < 0) text.length else it }
        return SpannableString(text).apply {
            setSpan(AbsoluteSizeSpan(36, true), 0, end, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (end < text.length) {
                setSpan(
                    ForegroundColorSpan(requireContext().getColor(R.color.sc_text_secondary)),
                    end, text.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
        }
    }

    private fun updateTimer() {
        if (_binding == null || activeBook == null) return
        val seconds = ((System.currentTimeMillis() - activeStartedAt) / 1000).coerceAtLeast(0)
        binding.bannerTimer.text =
            "%02d:%02d:%02d".format(seconds / 3600, (seconds % 3600) / 60, seconds % 60)
    }

    private fun showOptions(book: BookEntity) {
        val options = mutableListOf<Pair<String, () -> Unit>>()
        if (book.status != BookStatus.FINISHED && viewModel.active.value == null) {
            options += getString(R.string.reading_timer_start) to { viewModel.startReading(book.id) }
        }
        if (book.status != BookStatus.FINISHED) {
            options += getString(R.string.log_reading) to { showLogDialog(book) }
        }
        options += getString(R.string.edit_book) to { showBookDialog(book) }
        if (book.status != BookStatus.FINISHED) {
            options += getString(R.string.mark_book_finished) to { viewModel.markFinished(book) }
        }
        options += getString(R.string.delete_book) to {
            Dialogs.showConfirmDelete(
                context = requireContext(),
                title = getString(R.string.delete_book),
                message = getString(R.string.delete_book_message)
            ) { viewModel.deleteBook(book) }
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(book.title)
            .setItems(options.map { it.first }.toTypedArray()) { _, which -> options[which].second() }
            .show()
    }

    private fun showBookDialog(existing: BookEntity?) {
        val form = DialogBookFormBinding.inflate(layoutInflater)
        if (existing != null) {
            form.titleInput.setText(existing.title)
            form.authorInput.setText(existing.author)
            form.totalInput.setText(existing.totalPages.toString())
            form.currentInput.setText(existing.currentPage.toString())
        } else {
            form.currentInput.setText("0")
        }

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(if (existing == null) R.string.add_book else R.string.edit_book)
            .setView(form.root)
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            form.titleInput.requestFocus()
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                form.titleLayout.error = null
                form.totalLayout.error = null
                form.currentLayout.error = null

                val title = form.titleInput.text?.toString()?.trim().orEmpty()
                val total = form.totalInput.text?.toString()?.toIntOrNull()
                val current = form.currentInput.text?.toString()?.toIntOrNull() ?: 0

                var valid = true
                if (title.isEmpty()) {
                    form.titleLayout.error = getString(R.string.title_required)
                    valid = false
                }
                if (total == null || total < 1) {
                    form.totalLayout.error = getString(R.string.enter_valid_number)
                    valid = false
                } else if (current > total) {
                    form.currentLayout.error = getString(R.string.page_beyond_total)
                    valid = false
                }
                if (!valid || total == null) return@setOnClickListener

                val author = form.authorInput.text?.toString().orEmpty()
                if (existing == null) {
                    viewModel.addBook(title, author, total, current)
                } else {
                    viewModel.updateBook(existing, title, author, total, current)
                }
                dialog.dismiss()
            }
        }
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        dialog.show()
    }

    private fun showLogDialog(book: BookEntity, prefillMinutes: Int = 0, endTimer: Boolean = false) {
        val form = DialogLogReadingBinding.inflate(layoutInflater)
        form.remainingText.text =
            getString(R.string.log_remaining_format, book.totalPages - book.currentPage)
        if (prefillMinutes > 0) form.minutesInput.setText(prefillMinutes.toString())

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(book.title)
            .setView(form.root)
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            form.pagesInput.requestFocus()
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val pages = form.pagesInput.text?.toString()?.toIntOrNull()
                if (pages == null || pages < 1) {
                    form.pagesLayout.error = getString(R.string.enter_valid_number)
                    return@setOnClickListener
                }
                val minutes = form.minutesInput.text?.toString()?.toIntOrNull() ?: 0
                viewModel.logReading(book, pages, minutes, endTimer)
                dialog.dismiss()
            }
        }
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        dialog.show()
    }
    private fun showTargetDialog(current: Int) {
        val form = DialogSingleNumberBinding.inflate(layoutInflater)
        form.numberLayout.hint = getString(R.string.daily_reading_target_hint)
        form.numberInput.setText(current.toString())

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.daily_reading_target)
            .setView(form.root)
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val value = form.numberInput.text?.toString()?.toIntOrNull()
                if (value == null || value < 1) {
                    form.numberLayout.error = getString(R.string.enter_valid_number)
                    return@setOnClickListener
                }
                viewModel.setTarget(value)
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}