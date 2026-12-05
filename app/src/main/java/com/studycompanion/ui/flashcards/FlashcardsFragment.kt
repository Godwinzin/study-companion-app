package com.studycompanion.ui.flashcards

import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.studycompanion.R
import com.studycompanion.data.local.entities.SubjectEntity
import com.studycompanion.databinding.FragmentFlashcardsBinding
import com.studycompanion.ui.common.Dialogs
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/** The Cards tab: today's review summary, a subject filter and the list of cards. */
@AndroidEntryPoint
class FlashcardsFragment : Fragment(R.layout.fragment_flashcards) {

    private var _binding: FragmentFlashcardsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: FlashcardsViewModel by viewModels()

    private var subjects: List<SubjectEntity> = emptyList()
    private var shownSubjects: List<SubjectEntity>? = null
    private var selectedSubjectId: Long? = null
    private var lastCount = -1

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentFlashcardsBinding.bind(view)

        val adapter = FlashcardAdapter { item -> showOptions(item) }
        binding.cardsRecycler.adapter = adapter
        binding.addCardFab.setOnClickListener { showAddChoice() }
        binding.startReviewButton.setOnClickListener { startReview() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.uiState.collect { state -> state?.let { bind(it, adapter) } }
            }
        }
    }

    private fun bind(state: FlashcardsUiState, adapter: FlashcardAdapter) {
        subjects = state.subjects
        selectedSubjectId = state.selectedSubjectId
        renderSubjectFilter(state)

        val hasCards = state.totalAll > 0
        binding.filterLayout.isVisible = hasCards
        binding.heroCard.isVisible = hasCards
        binding.emptyState.isVisible = !hasCards
        binding.cardsRecycler.isVisible = state.items.isNotEmpty()
        binding.noMatchText.isVisible = hasCards && state.items.isEmpty()

        val summary = state.summary
        binding.dueCountText.text = summary.available.toString()
        binding.dueDetailText.text = if (summary.available == 0) {
            getString(R.string.cards_all_caught_up)
        } else {
            getString(R.string.cards_due_detail, summary.due, summary.newCards)
        }
        binding.startReviewButton.isEnabled = summary.available > 0
        binding.startReviewButton.alpha = if (summary.available > 0) 1f else 0.6f

        // A new card is added at the top; scroll up so it is fully visible, not half hidden.
        val grew = lastCount >= 0 && state.items.size > lastCount
        lastCount = state.items.size
        adapter.submitList(state.items) {
            if (grew && _binding != null) binding.cardsRecycler.scrollToPosition(0)
        }
    }

    /** The first entry is "All subjects"; it is rebuilt only when the subjects change. */
    private fun renderSubjectFilter(state: FlashcardsUiState) {
        val labels = listOf(getString(R.string.cards_all_subjects)) + state.subjects.map { it.name }
        if (shownSubjects != state.subjects) {
            shownSubjects = state.subjects
            binding.filterInput.setAdapter(
                ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, labels)
            )
            binding.filterInput.setOnItemClickListener { _, _, position, _ ->
                viewModel.selectSubject(if (position == 0) null else subjects[position - 1].id)
            }
        }
        val index = state.subjects.indexOfFirst { it.id == state.selectedSubjectId } + 1
        binding.filterInput.setText(labels[index], false)
    }

    private fun startReview() {
        findNavController().navigate(
            R.id.flashcardReviewFragment,
            bundleOf("subjectId" to (selectedSubjectId ?: 0L))
        )
    }

    private fun showOptions(item: FlashcardItem) {
        val card = item.card
        val options = listOf<Pair<String, () -> Unit>>(
            getString(R.string.card_edit) to { showCardForm(item) },
            getString(R.string.card_delete) to {
                Dialogs.showConfirmDelete(
                    context = requireContext(),
                    title = getString(R.string.card_delete),
                    message = getString(R.string.card_delete_message)
                ) { viewModel.delete(card.id) }
            }
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(card.front)
            .setItems(options.map { it.first }.toTypedArray()) { _, which -> options[which].second() }
            .show()
    }

    private fun showCardForm(existing: FlashcardItem?) {
        viewLifecycleOwner.lifecycleScope.launch {
            val all = viewModel.loadSubjects()
            FlashcardDialogs.showForm(
                context = requireContext(),
                inflater = layoutInflater,
                subjects = all,
                titleRes = if (existing == null) R.string.card_add else R.string.card_edit,
                initialFront = existing?.card?.front.orEmpty(),
                initialBack = existing?.card?.back.orEmpty(),
                // A new card starts in the subject that is being filtered.
                initialSubjectId = existing?.card?.subjectId ?: selectedSubjectId
            ) { front, back, subjectId ->
                if (existing == null) viewModel.add(front, back, subjectId)
                else viewModel.update(existing.card, front, back, subjectId)
            }
        }
    }

    private fun showAddChoice() {
        val labels = arrayOf(
            getString(R.string.card_add_choice_manual),
            getString(R.string.quiz_new_choice_ai)
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.card_add)
            .setItems(labels) { _, which ->
                if (which == 0) showCardForm(null)
                else findNavController().navigate(
                    R.id.flashcardGenerateFragment,
                    bundleOf("subjectId" to (selectedSubjectId ?: 0L))
                )
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        shownSubjects = null
        lastCount = -1
        _binding = null
    }
}
