package com.studycompanion.ui.focus

import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import android.content.res.ColorStateList
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.core.widget.doOnTextChanged
import com.google.android.material.color.MaterialColors
import com.studycompanion.databinding.DialogSingleNumberBinding
import com.studycompanion.databinding.ItemFocusDurationBinding
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.studycompanion.R
import com.studycompanion.data.local.entities.FocusSessionEntity
import com.studycompanion.data.local.entities.SubjectEntity
import com.studycompanion.databinding.FragmentFocusBinding
import com.studycompanion.domain.models.FocusStatus
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@AndroidEntryPoint
class FocusFragment : Fragment(R.layout.fragment_focus) {

    private var _binding: FragmentFocusBinding? = null
    private val binding get() = _binding!!

    private val viewModel: FocusViewModel by viewModels()

    private var subjects: List<SubjectEntity> = emptyList()
    private var selectedIndex = 0
    private var active: FocusSessionEntity? = null
    private var finishRequestedFor = -1L
    private var selectedMinutes = 25
    private val durationCards = mutableMapOf<Int, ItemFocusDurationBinding>()
    private var goalMinutes = 60

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentFocusBinding.bind(view)

        viewLifecycleOwner.lifecycleScope.launch {
            subjects = viewModel.loadSubjects()
            val currentBinding = _binding ?: return@launch
            val labels = listOf(getString(R.string.no_subject)) + subjects.map { it.name }
            currentBinding.subjectInput.setAdapter(
                ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, labels)
            )
            currentBinding.subjectInput.setText(labels[0], false)
            currentBinding.subjectInput.setOnItemClickListener { _, _, position, _ ->
                selectedIndex = position
            }
            active?.let { bindSubjectLabel(it) }
        }

        buildDurationCards()
        binding.customInput.doOnTextChanged { _, _, _, _ ->
            binding.customLayout.error = null
            renderCountdown()
        }
        binding.goalButton.setOnClickListener { showGoalDialog() }
        binding.startButton.setOnClickListener { startFocus() }
        binding.pauseResumeButton.setOnClickListener {
            val session = active ?: return@setOnClickListener
            if (session.status == FocusStatus.PAUSED) viewModel.resume(session.id) else viewModel.pause(session.id)
        }
        binding.stopButton.setOnClickListener { confirmStop() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { state -> state?.let(::bindState) } }
                launch {
                    // Redraw the countdown several times a second while the screen is visible.
                    while (isActive) {
                        renderCountdown()
                        delay(250)
                    }
                }
            }
        }
    }

    private fun startFocus() {
        val custom = binding.customInput.text?.toString()?.trim().orEmpty()
        val minutes = if (custom.isNotEmpty()) {
            val value = custom.toIntOrNull()
            if (value == null || value !in 1..240) {
                binding.customLayout.error = getString(R.string.custom_minutes_invalid)
                return
            }
            value
        } else {
            selectedMinutes
        }
        binding.customLayout.error = null
        val subjectId = if (selectedIndex == 0) null else subjects.getOrNull(selectedIndex - 1)?.id
        viewModel.start(subjectId, minutes)
    }

    private fun confirmStop() {
        val session = active ?: return
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.stop_focus_title)
            .setMessage(R.string.stop_focus_message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.stop) { _, _ -> viewModel.stop(session.id) }
            .show()
    }

    private fun bindState(state: FocusUiState) {
        val session = state.active
        active = session
        val running = session != null

        binding.idleGroup.isVisible = !running
        binding.runningGroup.isVisible = running
        // Keep the screen on only while the timer is actually counting down.
        binding.root.keepScreenOn = session?.status == FocusStatus.RUNNING

        goalMinutes = state.goalMinutes
        binding.subjectGroup.isVisible = !running
        binding.streakChip.text =
            resources.getQuantityString(R.plurals.streak_days, state.streakDays, state.streakDays)
        val percent = if (state.goalMinutes <= 0) 0 else (state.todayMinutes * 100 / state.goalMinutes).coerceIn(0, 100)
        binding.todayPercentText.text = getString(R.string.book_percent_format, percent)
        binding.todayProgress.progress = percent
        binding.goalText.text = getString(R.string.focus_goal_text, state.goalMinutes)
        binding.todaySummaryText.text = getString(
            R.string.focus_today_summary,
            state.todayMinutes,
            resources.getQuantityString(R.plurals.focus_sessions_count, state.todaySessions, state.todaySessions)
        )

        if (session != null) {
            val paused = session.status == FocusStatus.PAUSED
            binding.pauseResumeButton.setText(if (paused) R.string.resume else R.string.pause)
            binding.statusText.setText(if (paused) R.string.focus_paused_label else R.string.focus_running_label)
            bindSubjectLabel(session)
        } else {
            binding.statusText.setText(R.string.focus_ready_label)
        }
        renderCountdown()
    }

    private fun bindSubjectLabel(session: FocusSessionEntity) {
        val name = subjects.firstOrNull { it.id == session.subjectId }?.name
        binding.subjectLabel.text = name.orEmpty()
        binding.subjectLabel.isVisible = name != null
    }

    private fun renderCountdown() {
        val currentBinding = _binding ?: return
        val session = active
        if (session == null) {
            // Idle: show the length that Start will use, with a full ring.
            val custom = currentBinding.customInput.text?.toString()?.toIntOrNull()
            val minutes = if (custom != null && custom in 1..240) custom else selectedMinutes
            currentBinding.countdownText.text = formatTime(minutes * 60L)
            currentBinding.focusRing.fraction = 1f
            return
        }
        val totalMs = session.plannedMinutes * 60_000L

        val remainingMs = if (session.status == FocusStatus.PAUSED) {
            session.remainingMs ?: 0L
        } else {
            session.endAt - System.currentTimeMillis()
        }

        if (remainingMs <= 0 && session.status == FocusStatus.RUNNING) {
            currentBinding.countdownText.text = formatTime(0)
            currentBinding.focusRing.fraction = 0f
            if (finishRequestedFor != session.id) {
                finishRequestedFor = session.id
                viewModel.finishIfDue(session.id)
                Snackbar.make(currentBinding.root, R.string.focus_complete_snackbar, Snackbar.LENGTH_LONG).show()
            }
            return
        }

        val remainingSeconds = (remainingMs + 999) / 1000 // round up so it never shows 00:00 early
        currentBinding.countdownText.text = formatTime(remainingSeconds)
        currentBinding.focusRing.fraction = (remainingMs.toFloat() / totalMs).coerceIn(0f, 1f)
    }

    private fun buildDurationCards() {
        binding.durationRow.removeAllViews()
        durationCards.clear()
        listOf(15, 25, 45, 60).forEach { minutes ->
            val card = ItemFocusDurationBinding.inflate(layoutInflater, binding.durationRow, false)
            card.durationValue.text = minutes.toString()
            card.root.setOnClickListener {
                selectedMinutes = minutes
                binding.customInput.setText("")
                updateDurationSelection()
                renderCountdown()
            }
            durationCards[minutes] = card
            binding.durationRow.addView(card.root)
        }
        updateDurationSelection()
    }

    private fun updateDurationSelection() {
        val density = resources.displayMetrics.density
        val primary = MaterialColors.getColor(binding.root, androidx.appcompat.R.attr.colorPrimary)
        durationCards.forEach { (minutes, card) ->
            val selected = minutes == selectedMinutes
            card.durationCheck.isVisible = selected
            card.root.strokeWidth = ((if (selected) 2 else 1) * density).toInt()
            if (selected) card.root.setStrokeColor(ColorStateList.valueOf(primary))
            else card.root.setStrokeColor(
                ColorStateList.valueOf(
                    MaterialColors.getColor(binding.root, com.google.android.material.R.attr.colorOutlineVariant)
                )
            )
        }
    }

    private fun showGoalDialog() {
        val form = DialogSingleNumberBinding.inflate(layoutInflater)
        form.numberLayout.hint = getString(R.string.daily_goal_hint)
        form.numberInput.setText(goalMinutes.toString())

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.study_goal_title)
            .setView(form.root)
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val value = form.numberInput.text?.toString()?.toIntOrNull()
                if (value == null || value < 1) {
                    form.numberLayout.error = getString(R.string.goal_invalid)
                    return@setOnClickListener
                }
                viewModel.setGoal(value)
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    private fun formatTime(totalSeconds: Long): String {
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return "%02d:%02d".format(minutes, seconds)
    }

    override fun onDestroyView() {
        _binding?.root?.keepScreenOn = false
        super.onDestroyView()
        _binding = null
    }
}