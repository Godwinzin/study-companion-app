package com.studycompanion.ui.planner

import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.ArrayAdapter
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.studycompanion.R
import com.studycompanion.data.local.entities.AssessmentWithSubject
import com.studycompanion.databinding.DialogAssessmentFormBinding
import com.studycompanion.databinding.FragmentAssessmentsBinding
import com.studycompanion.domain.models.AssessmentType
import com.studycompanion.ui.common.DateTimePickers
import com.studycompanion.ui.common.Dialogs
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.studycompanion.ui.common.PlannerFocus
import javax.inject.Inject
import kotlinx.coroutines.delay

@AndroidEntryPoint
class AssessmentsFragment : Fragment(R.layout.fragment_assessments) {
    @Inject lateinit var plannerFocus: PlannerFocus

    private var _binding: FragmentAssessmentsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: AssessmentsViewModel by viewModels()
    private var scrollToTop = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentAssessmentsBinding.bind(view)

        val adapter = AssessmentAdapter(
            onClick = { item -> showOptions(item) },
            onDone = { item -> confirmDone(item) }
        )
        binding.assessmentsRecycler.adapter = adapter
        binding.addAssessmentFab.setOnClickListener { showAssessmentDialog(null) }

        binding.typeFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            scrollToTop = true
            viewModel.selectType(
                when (checkedIds.firstOrNull()) {
                    R.id.filterCat -> AssessmentType.CAT
                    R.id.filterExam -> AssessmentType.EXAM
                    R.id.filterAssignment -> AssessmentType.ASSIGNMENT
                    R.id.filterOther -> AssessmentType.OTHER
                    else -> null
                }
            )
        }

        // Live countdowns on assessments tick once a second while this tab is visible.
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    delay(1_000)
                    adapter.tick()
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    if (state == null) return@collect

                    val target = plannerFocus.assessmentId.value
                    // Coming from a Home card: make sure a filter is not hiding that item.
                    if (target != null && state.selectedType != null &&
                        state.items.none { it.assessment.id == target }
                    ) {
                        viewModel.selectType(null)
                        return@collect
                    }

                    // Keep the chips in step with the chosen type.
                    val wanted = when (state.selectedType) {
                        AssessmentType.CAT -> R.id.filterCat
                        AssessmentType.EXAM -> R.id.filterExam
                        AssessmentType.ASSIGNMENT -> R.id.filterAssignment
                        AssessmentType.OTHER -> R.id.filterOther
                        null -> View.NO_ID
                    }
                    if (binding.typeFilter.checkedChipId != wanted) {
                        if (wanted == View.NO_ID) binding.typeFilter.clearCheck()
                        else binding.typeFilter.check(wanted)
                    }

                    binding.emptyState.isVisible = state.items.isEmpty()
                    binding.assessmentsRecycler.isVisible = state.items.isNotEmpty()
                    if (state.total == 0) {
                        binding.emptyTitle.setText(R.string.no_assessments_title)
                        binding.emptyMessage.setText(R.string.no_assessments_message)
                    } else {
                        binding.emptyTitle.setText(R.string.assessments_no_match_title)
                        binding.emptyMessage.setText(R.string.assessments_no_match_message)
                    }

                    adapter.submitList(state.items) {
                        if (_binding == null) return@submitList
                        if (target != null) {
                            val position = state.items.indexOfFirst { it.assessment.id == target }
                            plannerFocus.consume()
                            if (position >= 0) {
                                binding.assessmentsRecycler.scrollToPosition(position)
                                adapter.setHighlight(target)
                                viewLifecycleOwner.lifecycleScope.launch {
                                    delay(3_000)
                                    adapter.setHighlight(null)
                                }
                            }
                        } else if (scrollToTop) {
                            binding.assessmentsRecycler.scrollToPosition(0)
                            scrollToTop = false
                        }
                    }
                }
            }
        }
    }

    private fun confirmDone(item: AssessmentWithSubject) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.mark_done)
            .setMessage(getString(R.string.assessment_done_message, item.assessment.title))
            .setPositiveButton(R.string.mark_done) { _, _ -> viewModel.markDone(item.assessment) }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showAssessmentDialog(existing: AssessmentWithSubject?) {
        viewLifecycleOwner.lifecycleScope.launch {
            val subjects = viewModel.loadSubjects()
            val context = requireContext()
            val zone = ZoneId.systemDefault()
            val form = DialogAssessmentFormBinding.inflate(layoutInflater)

            val labels = listOf(getString(R.string.no_subject)) + subjects.map { it.name }
            var selectedIndex = existing?.assessment?.subjectId
                ?.let { id -> subjects.indexOfFirst { it.id == id } + 1 } ?: 0
            form.subjectInput.setAdapter(
                ArrayAdapter(context, android.R.layout.simple_dropdown_item_1line, labels)
            )
            form.subjectInput.setText(labels[selectedIndex], false)
            form.subjectInput.setOnItemClickListener { _, _, position, _ -> selectedIndex = position }

            // New ones start a week from now at 9:00; existing ones use their saved date.
            val initial = existing
                ?.let { Instant.ofEpochMilli(it.assessment.dueAt).atZone(zone).toLocalDateTime() }
                ?: LocalDate.now().plusDays(7).atTime(9, 0)
            var date: LocalDate = initial.toLocalDate()
            var time: LocalTime = initial.toLocalTime()

            if (existing != null) {
                form.countdownSwitch.isChecked = existing.assessment.showCountdown
                form.titleInput.setText(existing.assessment.title)
                form.typeGroup.check(
                    when (existing.assessment.type) {
                        AssessmentType.CAT -> R.id.chipCat
                        AssessmentType.EXAM -> R.id.chipExam
                        AssessmentType.ASSIGNMENT -> R.id.chipAssignment
                        AssessmentType.OTHER -> R.id.chipOther
                    }
                )
            }

            val dateFormatter = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.getDefault())
            val timeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

            fun refreshButtons() {
                form.dateButton.text = date.format(dateFormatter)
                form.timeButton.text = time.format(timeFormatter)
                form.errorText.isVisible = false
            }
            refreshButtons()

            form.dateButton.setOnClickListener {
                DateTimePickers.pickDate(childFragmentManager, date) { picked ->
                    date = picked
                    refreshButtons()
                }
            }
            form.timeButton.setOnClickListener {
                DateTimePickers.pickTime(context, childFragmentManager, time) { picked ->
                    time = picked
                    refreshButtons()
                }
            }

            val dialog = MaterialAlertDialogBuilder(context)
                .setTitle(if (existing == null) R.string.add_assessment else R.string.edit_assessment)
                .setView(form.root)
                .setPositiveButton(R.string.save, null)
                .setNegativeButton(R.string.cancel, null)
                .create()

            dialog.setOnShowListener {
                form.titleInput.requestFocus()
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                    val title = form.titleInput.text?.toString()?.trim().orEmpty()
                    if (title.isEmpty()) {
                        form.titleLayout.error = getString(R.string.title_required)
                        return@setOnClickListener
                    }
                    val dueAt = LocalDateTime.of(date, time).atZone(zone).toInstant().toEpochMilli()

                    // New or changed dates must be in the future.
                    val dateChanged = existing == null || dueAt != existing.assessment.dueAt
                    if (dateChanged && dueAt <= System.currentTimeMillis()) {
                        form.errorText.isVisible = true
                        return@setOnClickListener
                    }

                    val type = when (form.typeGroup.checkedChipId) {
                        R.id.chipExam -> AssessmentType.EXAM
                        R.id.chipAssignment -> AssessmentType.ASSIGNMENT
                        R.id.chipOther -> AssessmentType.OTHER
                        else -> AssessmentType.CAT
                    }
                    val subjectId = if (selectedIndex == 0) null else subjects[selectedIndex - 1].id

                    if (existing == null) {
                        viewModel.add(title, type, subjectId, dueAt, form.countdownSwitch.isChecked)
                    } else {
                        viewModel.update(
                            existing.assessment, title, type, subjectId, dueAt, form.countdownSwitch.isChecked
                        )
                    }
                    dialog.dismiss()
                }
            }
            dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
            dialog.show()
        }
    }

    private fun showOptions(item: AssessmentWithSubject) {
        val assessment = item.assessment
        val options = listOf<Pair<String, () -> Unit>>(
            getString(R.string.mark_done) to { viewModel.markDone(assessment) },
            getString(R.string.edit_assessment) to { showAssessmentDialog(item) },
            getString(R.string.delete_assessment) to {
                Dialogs.showConfirmDelete(
                    context = requireContext(),
                    title = getString(R.string.delete_assessment),
                    message = getString(R.string.delete_assessment_message)
                ) { viewModel.delete(assessment) }
            }
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(assessment.title)
            .setItems(options.map { it.first }.toTypedArray()) { _, which -> options[which].second() }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}