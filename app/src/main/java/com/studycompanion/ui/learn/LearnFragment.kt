package com.studycompanion.ui.learn

import android.os.Bundle
import android.view.View
import android.widget.PopupMenu
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.core.widget.doOnTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.studycompanion.R
import com.studycompanion.data.local.entities.SubjectWithCounts
import com.studycompanion.databinding.FragmentLearnBinding
import com.studycompanion.ui.common.Dialogs
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class LearnFragment : Fragment(R.layout.fragment_learn) {

    private var _binding: FragmentLearnBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SubjectListViewModel by viewModels()

    private lateinit var adapter: SubjectAdapter
    private var allSubjects: List<SubjectWithCounts> = emptyList()
    private var loaded = false
    private var query = ""

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentLearnBinding.bind(view)

        adapter = SubjectAdapter(
            onClick = { item ->
                findNavController().navigate(
                    R.id.subjectDetailFragment,
                    bundleOf("subjectId" to item.subject.id)
                )
            },
            onMenuClick = ::showMenu
        )
        binding.subjectsRecycler.adapter = adapter

        binding.addSubjectFab.setOnClickListener {
            Dialogs.showSubjectForm(
                context = requireContext(),
                title = getString(R.string.add_subject),
                initialName = "",
                initialDescription = ""
            ) { name, description, code, hours -> viewModel.addSubject(name, description, code, hours) }
        }

        // The search field opens from the magnifier and closes again, clearing the filter.
        binding.searchButton.setOnClickListener {
            val show = !binding.searchLayout.isVisible
            binding.searchLayout.isVisible = show
            if (show) {
                binding.searchInput.requestFocus()
            } else {
                binding.searchInput.setText("")
            }
        }
        binding.searchInput.doOnTextChanged { text, _, _, _ ->
            query = text?.toString().orEmpty().trim()
            render()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.subjects.collect { list ->
                    if (list == null) return@collect
                    allSubjects = list
                    loaded = true
                    render()
                }
            }
        }
    }

    private fun render() {
        if (_binding == null || !loaded) return
        val shown = if (query.isEmpty()) allSubjects else allSubjects.filter {
            it.subject.name.contains(query, ignoreCase = true) ||
                    it.subject.code.contains(query, ignoreCase = true)
        }
        adapter.submitList(shown)

        binding.subjectCountChip.text = allSubjects.size.toString()
        binding.subjectCountChip.isVisible = allSubjects.isNotEmpty()
        val total = allSubjects.sumOf { it.totalTopics }
        val done = allSubjects.sumOf { it.completedTopics }
        binding.subtitleText.text = if (total == 0) {
            getString(R.string.subjects_subtitle_empty)
        } else {
            getString(R.string.subjects_subtitle_progress, done, total)
        }

        binding.emptyState.isVisible = shown.isEmpty()
        binding.subjectsRecycler.isVisible = shown.isNotEmpty()
        if (allSubjects.isEmpty()) {
            binding.emptyTitle.setText(R.string.no_subjects_title)
            binding.emptyMessage.setText(R.string.no_subjects_message)
        } else {
            binding.emptyTitle.setText(R.string.subjects_no_match_title)
            binding.emptyMessage.setText(R.string.subjects_no_match_message)
        }
    }

    private fun showMenu(item: SubjectWithCounts, anchor: View) {
        val menu = PopupMenu(requireContext(), anchor)
        menu.menu.add(0, MENU_EDIT, 0, R.string.edit_subject)
        menu.menu.add(0, MENU_DELETE, 1, R.string.delete_subject)
        menu.setOnMenuItemClickListener { entry ->
            when (entry.itemId) {
                MENU_EDIT -> {
                    val subject = item.subject
                    Dialogs.showSubjectForm(
                        context = requireContext(),
                        title = getString(R.string.edit_subject),
                        initialName = subject.name,
                        initialDescription = subject.description,
                        initialCode = subject.code,
                        initialCreditHours = subject.creditHours
                    ) { name, description, code, hours ->
                        viewModel.updateSubject(subject, name, description, code, hours)
                    }
                    true
                }
                MENU_DELETE -> {
                    Dialogs.showConfirmDelete(
                        context = requireContext(),
                        title = getString(R.string.delete_subject),
                        message = getString(R.string.delete_subject_message)
                    ) { viewModel.deleteSubject(item.subject.id) }
                    true
                }
                else -> false
            }
        }
        menu.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private companion object {
        const val MENU_EDIT = 1
        const val MENU_DELETE = 2
    }
}
