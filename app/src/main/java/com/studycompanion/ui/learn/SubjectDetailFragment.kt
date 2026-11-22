package com.studycompanion.ui.learn

import android.os.Bundle
import android.view.View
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
import com.studycompanion.data.local.entities.TopicEntity
import com.studycompanion.databinding.FragmentSubjectDetailBinding
import com.studycompanion.domain.models.TopicStatus
import com.studycompanion.ui.common.Dialogs
import com.studycompanion.ui.common.labelRes
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SubjectDetailFragment : Fragment(R.layout.fragment_subject_detail) {

    private var _binding: FragmentSubjectDetailBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SubjectDetailViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentSubjectDetailBinding.bind(view)

        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }
        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_edit_subject -> { editSubject(); true }
                R.id.action_delete_subject -> { confirmDeleteSubject(); true }
                else -> false
            }
        }

        val adapter = TopicAdapter(
            onTopicClick = ::showTopicOptions,
            onStatusClick = ::showStatusPicker
        )
        binding.topicsRecycler.adapter = adapter

        binding.addTopicFab.setOnClickListener {
            Dialogs.showTextInput(
                context = requireContext(),
                title = getString(R.string.add_topic),
                hint = getString(R.string.topic_title),
                initialText = ""
            ) { title -> viewModel.addTopic(title) }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.subject.collect { subject -> subject?.let(::bindSubject) } }
                launch {
                    viewModel.topics.collect { topics ->
                        if (topics != null) bindTopics(topics, adapter)
                    }
                }
            }
        }
    }

    private fun bindSubject(subject: SubjectEntity) {
        binding.toolbar.title = subject.name
        binding.codeChip.text = subject.code
        binding.codeChip.isVisible = subject.code.isNotBlank()
        binding.creditText.text = resources.getQuantityString(
            R.plurals.credit_hours_count, subject.creditHours, subject.creditHours
        )
        binding.creditText.isVisible = subject.creditHours > 0
        binding.descriptionText.text = subject.description
        binding.descriptionText.isVisible = subject.description.isNotBlank()
    }

    private fun bindTopics(topics: List<TopicEntity>, adapter: TopicAdapter) {
        adapter.submitList(topics)
        binding.emptyState.isVisible = topics.isEmpty()
        binding.topicsRecycler.isVisible = topics.isNotEmpty()

        val total = topics.size
        val completed = topics.count { it.status == TopicStatus.COMPLETED }
        val percent = if (total == 0) 0 else completed * 100 / total
        binding.progressBar.progress = percent
        binding.percentText.text = getString(R.string.book_percent_format, percent)
        binding.summaryText.text = if (total == 0) {
            getString(R.string.no_topics)
        } else {
            getString(R.string.topics_progress_format, completed, total)
        }
    }

    private fun editSubject() {
        val subject = viewModel.subject.value ?: return
        Dialogs.showSubjectForm(
            context = requireContext(),
            title = getString(R.string.edit_subject),
            initialName = subject.name,
            initialDescription = subject.description,
            initialCode = subject.code,
            initialCreditHours = subject.creditHours
        ) { name, description, code, hours -> viewModel.updateSubject(name, description, code, hours) }
    }

    private fun confirmDeleteSubject() {
        Dialogs.showConfirmDelete(
            context = requireContext(),
            title = getString(R.string.delete_subject),
            message = getString(R.string.delete_subject_message)
        ) {
            viewModel.deleteSubject { findNavController().navigateUp() }
        }
    }

    private fun showStatusPicker(topic: TopicEntity) {
        val statuses = TopicStatus.entries
        val labels = statuses.map { getString(it.labelRes()) }.toTypedArray()
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.change_status)
            .setSingleChoiceItems(labels, statuses.indexOf(topic.status)) { dialog, which ->
                viewModel.setStatus(topic, statuses[which])
                dialog.dismiss()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showTopicOptions(topic: TopicEntity) {
        val options = arrayOf(getString(R.string.rename_topic), getString(R.string.delete_topic))
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(topic.title)
            .setItems(options) { _, which ->
                when (which) {
                    0 -> Dialogs.showTextInput(
                        context = requireContext(),
                        title = getString(R.string.rename_topic),
                        hint = getString(R.string.topic_title),
                        initialText = topic.title
                    ) { newTitle -> viewModel.renameTopic(topic, newTitle) }

                    1 -> Dialogs.showConfirmDelete(
                        context = requireContext(),
                        title = getString(R.string.delete_topic),
                        message = getString(R.string.delete_topic_message)
                    ) { viewModel.deleteTopic(topic) }
                }
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}