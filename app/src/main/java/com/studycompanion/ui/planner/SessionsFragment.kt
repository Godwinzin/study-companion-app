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
import com.studycompanion.data.local.entities.SessionWithSubject
import com.studycompanion.databinding.DialogSessionFormBinding
import com.studycompanion.databinding.FragmentSessionsBinding
import com.studycompanion.domain.models.SessionStatus
import com.studycompanion.ui.common.Dialogs
import com.studycompanion.ui.common.DateTimePickers
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.time.Instant

/** Pre-filled values for the add dialog, used by the quick suggestions. */
private data class SessionDraft(
    val title: String,
    val subjectId: Long?,
    val date: LocalDate,
    val time: LocalTime,
    val minutes: Int
)

@AndroidEntryPoint
class SessionsFragment : Fragment(R.layout.fragment_sessions) {

    private var _binding: FragmentSessionsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: SessionsViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentSessionsBinding.bind(view)

        val adapter = SessionAdapter { data -> showSessionOptions(data) }
        binding.sessionsRecycler.adapter = adapter
        binding.addSessionFab.setOnClickListener { showSessionDialog(null) }
        setUpSuggestions()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.items.collect { items ->
                    if (items == null) return@collect
                    adapter.submitList(items)
                    binding.emptyState.isVisible = items.isEmpty()
                    binding.sessionsRecycler.isVisible = items.isNotEmpty()
                }
            }
        }
    }

    private fun showSessionDialog(existing: SessionWithSubject?, draft: SessionDraft? = null) {
        viewLifecycleOwner.lifecycleScope.launch {
            val subjects = viewModel.loadSubjects()
            val context = requireContext()
            val zone = ZoneId.systemDefault()
            val form = DialogSessionFormBinding.inflate(layoutInflater)

            // Subject dropdown: the first entry means "no subject".
            val labels = listOf(getString(R.string.no_subject)) + subjects.map { it.name }
            var selectedIndex = (existing?.session?.subjectId ?: draft?.subjectId)
                ?.let { id -> subjects.indexOfFirst { it.id == id } + 1 } ?: 0
            form.subjectInput.setAdapter(
                ArrayAdapter(context, android.R.layout.simple_dropdown_item_1line, labels)
            )
            form.subjectInput.setText(labels[selectedIndex], false)
            form.subjectInput.setOnItemClickListener { _, _, position, _ -> selectedIndex = position }

            // Starting values: the existing session, or the next full hour for a new one.
            val initial = existing
                ?.let { Instant.ofEpochMilli(it.session.startAt).atZone(zone).toLocalDateTime() }
                ?: LocalDateTime.now().plusHours(1).truncatedTo(ChronoUnit.HOURS)
            var date: LocalDate = initial.toLocalDate()
            var time: LocalTime = initial.toLocalTime()
            if (draft != null) {
                date = draft.date
                time = draft.time
                form.titleInput.setText(draft.title)
                form.durationGroup.check(
                    when (draft.minutes) {
                        30 -> R.id.chip30
                        45 -> R.id.chip45
                        90 -> R.id.chip90
                        120 -> R.id.chip120
                        else -> R.id.chip60
                    }
                )
            }

            if (existing != null) {
                form.titleInput.setText(existing.session.title)
                form.durationGroup.check(
                    when (existing.session.durationMinutes) {
                        30 -> R.id.chip30
                        45 -> R.id.chip45
                        90 -> R.id.chip90
                        120 -> R.id.chip120
                        else -> R.id.chip60
                    }
                )
            }
            form.remindSwitch.isChecked = existing == null || existing.session.reminderId != null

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
                .setTitle(if (existing == null) R.string.add_session else R.string.edit_session)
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
                    val startAt = LocalDateTime.of(date, time).atZone(zone).toInstant().toEpochMilli()

                    // The time must be in the future, unless an existing session keeps its time.
                    val timeChanged = existing == null || startAt != existing.session.startAt
                    if (timeChanged && startAt <= System.currentTimeMillis()) {
                        form.errorText.isVisible = true
                        return@setOnClickListener
                    }

                    val duration = when (form.durationGroup.checkedChipId) {
                        R.id.chip30 -> 30
                        R.id.chip45 -> 45
                        R.id.chip90 -> 90
                        R.id.chip120 -> 120
                        else -> 60
                    }
                    val subjectId = if (selectedIndex == 0) null else subjects[selectedIndex - 1].id
                    val remind = form.remindSwitch.isChecked

                    if (existing == null) {
                        viewModel.addSession(title, subjectId, startAt, duration, remind)
                    } else {
                        viewModel.updateSession(existing.session, title, subjectId, startAt, duration, remind)
                    }
                    dialog.dismiss()
                }
            }
            dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
            dialog.show()
        }
    }

    /** Two ready-made ideas for the empty state; tapping one opens the add dialog pre-filled. */
    private fun setUpSuggestions() {
        viewLifecycleOwner.lifecycleScope.launch {
            val subjects = viewModel.loadSubjects()
            val first = subjects.getOrNull(0)
            val second = subjects.getOrNull(1) ?: first
            val today = LocalDate.now()
            val evening = LocalTime.of(19, 0)
            val morning = LocalTime.of(9, 0)
            // Today's slot would be in the past late in the evening, so move it to tomorrow then.
            val firstDate = if (LocalDateTime.of(today, evening).isAfter(LocalDateTime.now())) today else today.plusDays(1)
            val firstWhen = if (firstDate == today) R.string.suggestion_today else R.string.suggestion_tomorrow

            val firstTitle = first?.let { getString(R.string.suggestion_revision, it.name) }
                ?: getString(R.string.suggestion_revision_generic)
            val secondTitle = second?.let { getString(R.string.suggestion_practice, it.name) }
                ?: getString(R.string.suggestion_practice_generic)

            if (_binding == null) return@launch
            binding.suggestionOneTitle.text = getString(R.string.suggestion_45m, firstTitle)
            binding.suggestionOneWhen.setText(firstWhen)
            binding.suggestionTwoTitle.text = getString(R.string.suggestion_1h, secondTitle)
            binding.suggestionTwoWhen.setText(R.string.suggestion_tomorrow)

            binding.suggestionOne.setOnClickListener {
                showSessionDialog(null, SessionDraft(firstTitle, first?.id, firstDate, evening, 45))
            }
            binding.suggestionTwo.setOnClickListener {
                showSessionDialog(null, SessionDraft(secondTitle, second?.id, today.plusDays(1), morning, 60))
            }
        }
    }

    private fun showSessionOptions(data: SessionWithSubject) {
        val session = data.session
        val options = mutableListOf<Pair<String, () -> Unit>>()

        if (session.status == SessionStatus.PLANNED) {
            options.add(getString(R.string.mark_completed) to { viewModel.markCompleted(session) })
            options.add(getString(R.string.mark_missed) to { viewModel.markMissed(session) })
        }
        if (session.status != SessionStatus.COMPLETED) {
            options.add(getString(R.string.edit_session) to { showSessionDialog(data) })
        }
        options.add(getString(R.string.delete_session) to {
            Dialogs.showConfirmDelete(
                context = requireContext(),
                title = getString(R.string.delete_session),
                message = getString(R.string.delete_session_message)
            ) { viewModel.delete(session) }
        })

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(session.title)
            .setItems(options.map { it.first }.toTypedArray()) { _, which -> options[which].second() }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}