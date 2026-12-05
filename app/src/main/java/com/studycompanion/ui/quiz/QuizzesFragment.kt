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
import com.studycompanion.databinding.FragmentQuizzesBinding
import com.studycompanion.ui.common.Dialogs
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/** The Quizzes tab: your quizzes, with the last score on each. */
@AndroidEntryPoint
class QuizzesFragment : Fragment(R.layout.fragment_quizzes) {

    private var _binding: FragmentQuizzesBinding? = null
    private val binding get() = _binding!!

    private val viewModel: QuizzesViewModel by viewModels()
    private var lastCount = -1

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentQuizzesBinding.bind(view)

        val adapter = QuizAdapter(
            onOpen = { item ->
                findNavController().navigate(R.id.quizDetailFragment, bundleOf("quizId" to item.quiz.id))
            },
            onMore = { item -> showOptions(item) }
        )
        binding.quizRecycler.adapter = adapter
        binding.addQuizFab.setOnClickListener { showNewQuizChoice() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.items.collect { list ->
                    if (list == null) return@collect
                    binding.emptyState.isVisible = list.isEmpty()
                    binding.quizRecycler.isVisible = list.isNotEmpty()
                    val grew = lastCount >= 0 && list.size > lastCount
                    lastCount = list.size
                    adapter.submitList(list) {
                        if (grew && _binding != null) binding.quizRecycler.scrollToPosition(0)
                    }
                }
            }
        }
    }

    private fun showForm(existing: QuizItem?) {
        viewLifecycleOwner.lifecycleScope.launch {
            val subjects = viewModel.loadSubjects()
            QuizDialogs.showQuizForm(
                context = requireContext(),
                inflater = layoutInflater,
                subjects = subjects,
                titleRes = if (existing == null) R.string.quiz_new else R.string.quiz_edit,
                initialTitle = existing?.quiz?.title.orEmpty(),
                initialSubjectId = existing?.quiz?.subjectId
            ) { title, subjectId ->
                if (existing == null) viewModel.add(title, subjectId)
                else viewModel.update(existing.quiz, title, subjectId)
            }
        }
    }

    private fun showNewQuizChoice() {
        val labels = arrayOf(
            getString(R.string.quiz_new_choice_empty),
            getString(R.string.quiz_new_choice_ai)
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.quiz_new)
            .setItems(labels) { _, which ->
                if (which == 0) showForm(null)
                else findNavController().navigate(R.id.quizGenerateFragment, bundleOf("quizId" to 0L))
            }
            .show()
    }

    private fun showOptions(item: QuizItem) {
        val options = listOf<Pair<String, () -> Unit>>(
            getString(R.string.quiz_edit) to { showForm(item) },
            getString(R.string.quiz_delete) to {
                Dialogs.showConfirmDelete(
                    context = requireContext(),
                    title = getString(R.string.quiz_delete),
                    message = getString(R.string.quiz_delete_message)
                ) { viewModel.delete(item.quiz.id) }
            }
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(item.quiz.title)
            .setItems(options.map { it.first }.toTypedArray()) { _, which -> options[which].second() }
            .show()
    }

    override fun onDestroyView() {
        binding.quizRecycler.adapter = null
        super.onDestroyView()
        _binding = null
        lastCount = -1
    }
}
