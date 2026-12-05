package com.studycompanion.ui.quiz

import android.os.Bundle
import android.view.View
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
import com.studycompanion.data.local.entities.QuizQuestionEntity
import com.studycompanion.databinding.FragmentQuizDetailBinding
import com.studycompanion.ui.common.Dialogs
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/** One quiz: its score summary, a Start button and the list of questions. */
@AndroidEntryPoint
class QuizDetailFragment : Fragment(R.layout.fragment_quiz_detail) {

    private var _binding: FragmentQuizDetailBinding? = null
    private val binding get() = _binding!!

    private val viewModel: QuizDetailViewModel by viewModels()
    private var lastCount = -1

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentQuizDetailBinding.bind(view)

        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }

        val adapter = QuestionAdapter { question -> showOptions(question) }
        binding.questionRecycler.adapter = adapter
        binding.addQuestionFab.setOnClickListener { showAddChoice() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    if (state == null) return@collect
                    // The quiz was deleted while this screen was open.
                    if (state.quiz == null) {
                        findNavController().navigateUp()
                        return@collect
                    }
                    bind(state, adapter)
                }
            }
        }
    }

    private fun bind(state: QuizDetailUiState, adapter: QuestionAdapter) {
        binding.toolbar.title = state.quiz?.title
        val count = state.questions.size
        binding.countText.text = resources.getQuantityString(R.plurals.quiz_question_count, count, count)

        binding.scoreText.text = when {
            state.attempts == 0 -> getString(R.string.quiz_not_taken)
            else -> getString(R.string.quiz_best_last, state.bestPercent ?: 0, state.lastPercent ?: 0)
        }

        binding.startButton.isEnabled = count > 0
        binding.startButton.alpha = if (count > 0) 1f else 0.6f
        binding.startButton.setOnClickListener {
            findNavController().navigate(R.id.quizTakeFragment, bundleOf("quizId" to viewModel.quizId))
        }

        binding.emptyState.isVisible = count == 0
        binding.questionRecycler.isVisible = count > 0
        binding.questionsLabel.isVisible = count > 0

        val grew = lastCount >= 0 && count > lastCount
        lastCount = count
        adapter.submitList(state.questions) {
            if (grew && _binding != null) binding.questionRecycler.scrollToPosition(0)
        }
    }

    private fun showForm(existing: QuizQuestionEntity?) {
        QuizDialogs.showQuestionForm(
            context = requireContext(),
            inflater = layoutInflater,
            titleRes = if (existing == null) R.string.quiz_add_question else R.string.quiz_edit_question,
            existing = existing
        ) { question, options, correct, explanation ->
            if (existing == null) viewModel.addQuestion(question, options, correct, explanation)
            else viewModel.updateQuestion(existing, question, options, correct, explanation)
        }
    }

    private fun showAddChoice() {
        val labels = arrayOf(
            getString(R.string.quiz_add_choice_manual),
            getString(R.string.quiz_new_choice_ai)
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.quiz_add_question)
            .setItems(labels) { _, which ->
                if (which == 0) showForm(null)
                else findNavController().navigate(
                    R.id.quizGenerateFragment,
                    bundleOf("quizId" to viewModel.quizId)
                )
            }
            .show()
    }

    private fun showOptions(question: QuizQuestionEntity) {
        val options = listOf<Pair<String, () -> Unit>>(
            getString(R.string.quiz_edit_question) to { showForm(question) },
            getString(R.string.quiz_delete_question) to {
                Dialogs.showConfirmDelete(
                    context = requireContext(),
                    title = getString(R.string.quiz_delete_question),
                    message = getString(R.string.quiz_delete_question_message)
                ) { viewModel.deleteQuestion(question.id) }
            }
        )
        MaterialAlertDialogBuilder(requireContext())
            .setItems(options.map { it.first }.toTypedArray()) { _, which -> options[which].second() }
            .show()
    }

    override fun onDestroyView() {
        binding.questionRecycler.adapter = null
        super.onDestroyView()
        _binding = null
        lastCount = -1
    }
}
