package com.studycompanion.ui.notes

import android.os.Bundle
import android.view.View
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.core.widget.doOnTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.studycompanion.R
import com.studycompanion.databinding.FragmentNotesBinding
import com.studycompanion.ui.common.Dialogs
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class NotesFragment : Fragment(R.layout.fragment_notes) {

    private var _binding: FragmentNotesBinding? = null
    private val binding get() = _binding!!

    private val viewModel: NotesViewModel by viewModels()

    /** The tag chips currently on screen, so they are only rebuilt when the tags change. */
    private var shownTags: List<String>? = null
    private var scrollToTop = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentNotesBinding.bind(view)

        val adapter = NoteAdapter(
            onClick = { item -> openEditor(item.note.note.id) },
            onPinToggle = { item ->
                val note = item.note.note
                // A newly pinned note jumps to the top, so scroll there to keep it visible.
                scrollToTop = !note.isPinned
                viewModel.setPinned(note.id, !note.isPinned)
            },
            onMenu = { item -> showOptions(item) }
        )
        binding.notesRecycler.adapter = adapter
        binding.addNoteFab.setOnClickListener { openEditor(0L) }
        binding.sortButton.setOnClickListener { showSortMenu() }
        binding.searchInput.doOnTextChanged { text, _, _, _ ->
            scrollToTop = true
            viewModel.setQuery(text?.toString().orEmpty())
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state ->
                        if (state == null) return@collect
                        adapter.submitList(state.items) {
                            if (scrollToTop && _binding != null) {
                                binding.notesRecycler.scrollToPosition(0)
                                scrollToTop = false
                            }
                        }
                        binding.countText.text = if (state.items.size == state.total) {
                            resources.getQuantityString(R.plurals.notes_count, state.total, state.total)
                        } else {
                            resources.getQuantityString(
                                R.plurals.notes_filtered_count, state.items.size, state.items.size
                            )
                        }
                        binding.notesRecycler.isVisible = state.items.isNotEmpty()
                        binding.emptyState.isVisible = state.items.isEmpty()
                        if (state.total == 0) {
                            binding.emptyTitle.setText(R.string.notes_empty_title)
                            binding.emptyMessage.setText(R.string.notes_empty_message)
                        } else {
                            binding.emptyTitle.setText(R.string.notes_no_results_title)
                            binding.emptyMessage.setText(R.string.notes_no_results_message)
                        }
                    }
                }
                launch {
                    viewModel.sort.collect { sort ->
                        binding.sortButton.setText(
                            when (sort) {
                                NoteSort.RECENT -> R.string.sort_recent
                                NoteSort.OLDEST -> R.string.sort_oldest
                                NoteSort.TITLE -> R.string.sort_title
                            }
                        )
                    }
                }
                launch {
                    combineTagState().collect { (tags, selected) -> renderTags(tags, selected) }
                }
            }
        }
    }

    private fun combineTagState() =
        kotlinx.coroutines.flow.combine(viewModel.usedTags, viewModel.selectedTag) { tags, selected ->
            tags to selected
        }

    /** Builds the filter chips and keeps the checked chip in step with the chosen tag. */
    private fun renderTags(tags: List<String>, selected: String?) {
        val group = binding.tagGroup
        binding.tagScroll.isVisible = tags.isNotEmpty()

        // A tag that no longer exists cannot stay selected.
        if (selected != null && selected !in tags) {
            viewModel.selectTag(null)
            return
        }

        if (tags != shownTags) {
            shownTags = tags
            group.setOnCheckedStateChangeListener(null)
            group.removeAllViews()
            tags.forEach { name ->
                val chip = layoutInflater.inflate(R.layout.chip_filter, group, false) as Chip
                chip.id = View.generateViewId()
                chip.text = "#$name"
                chip.tag = name
                group.addView(chip)
            }
            group.setOnCheckedStateChangeListener { g, checkedIds ->
                val name = checkedIds.firstOrNull()?.let { id -> g.findViewById<Chip>(id)?.tag as? String }
                scrollToTop = true
                viewModel.selectTag(name)
            }
        }

        val target = (0 until group.childCount)
            .map { group.getChildAt(it) as Chip }
            .firstOrNull { it.tag == selected }
        if (target != null) {
            if (!target.isChecked) target.isChecked = true
        } else {
            group.clearCheck()
        }
    }

    private fun showOptions(item: NoteItem) {
        val note = item.note.note
        val options = listOf<Pair<String, () -> Unit>>(
            getString(if (note.isPinned) R.string.note_unpin else R.string.note_pin) to {
                scrollToTop = !note.isPinned
                viewModel.setPinned(note.id, !note.isPinned)
            },
            getString(R.string.note_delete) to {
                Dialogs.showConfirmDelete(
                    context = requireContext(),
                    title = getString(R.string.note_delete),
                    message = getString(R.string.note_delete_message)
                ) {
                    viewModel.delete(note.id)
                    Snackbar.make(binding.root, R.string.note_deleted, Snackbar.LENGTH_LONG)
                        .setAction(R.string.note_undo) { viewModel.restore(note.id) }
                        .show()
                }
            }
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(note.title.ifBlank { getString(R.string.note_untitled) })
            .setItems(options.map { it.first }.toTypedArray()) { _, which -> options[which].second() }
            .show()
    }

    private fun showSortMenu() {
        val menu = androidx.appcompat.widget.PopupMenu(requireContext(), binding.sortButton)
        menu.menu.add(0, 0, 0, R.string.sort_recent)
        menu.menu.add(0, 1, 1, R.string.sort_oldest)
        menu.menu.add(0, 2, 2, R.string.sort_title)
        menu.setOnMenuItemClickListener { entry ->
            scrollToTop = true
            viewModel.setSort(NoteSort.values()[entry.itemId])
            true
        }
        menu.show()
    }

    private fun openEditor(noteId: Long) {
        findNavController().navigate(R.id.noteEditorFragment, bundleOf("noteId" to noteId))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        shownTags = null
        _binding = null
    }
}