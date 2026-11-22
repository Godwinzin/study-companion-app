package com.studycompanion.ui.countdown

import android.os.Bundle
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
import com.studycompanion.data.local.entities.CountdownEntity
import com.studycompanion.databinding.DialogCountdownFormBinding
import com.studycompanion.databinding.FragmentCountdownsBinding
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

/** The Countdowns tab in the Planner: your own titled countdowns, ticking live. */
@AndroidEntryPoint
class CountdownsFragment : Fragment(R.layout.fragment_countdowns) {

    private var _binding: FragmentCountdownsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: CountdownsViewModel by viewModels()
    private var lastCount = -1

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentCountdownsBinding.bind(view)

        val adapter = CountdownAdapter { item -> showOptions(item) }
        binding.countdownsRecycler.adapter = adapter
        binding.addCountdownFab.setOnClickListener { showForm(null) }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.countdowns.collect { list ->
                        if (list == null) return@collect
                        binding.emptyState.isVisible = list.isEmpty()
                        binding.countdownsRecycler.isVisible = list.isNotEmpty()
                        val grew = lastCount >= 0 && list.size > lastCount
                        lastCount = list.size
                        adapter.submitList(list) {
                            if (grew) binding.countdownsRecycler.scrollToPosition(0)
                        }
                    }
                }
                // One tick per second while this screen is visible.
                launch {
                    while (true) {
                        delay(1_000)
                        adapter.tick()
                    }
                }
            }
        }
    }

    private fun showOptions(item: CountdownEntity) {
        val options = listOf<Pair<String, () -> Unit>>(
            getString(R.string.countdown_edit) to { showForm(item) },
            getString(R.string.countdown_delete) to {
                Dialogs.showConfirmDelete(
                    context = requireContext(),
                    title = getString(R.string.countdown_delete),
                    message = getString(R.string.countdown_delete_message)
                ) { viewModel.delete(item.id) }
            }
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(item.title)
            .setItems(options.map { it.first }.toTypedArray()) { _, which -> options[which].second() }
            .show()
    }

    private fun showForm(existing: CountdownEntity?) {
        val context = requireContext()
        val zone = ZoneId.systemDefault()
        val form = DialogCountdownFormBinding.inflate(layoutInflater)

        val initial = existing
            ?.let { Instant.ofEpochMilli(it.dueAt).atZone(zone).toLocalDateTime() }
            ?: LocalDate.now().plusDays(7).atTime(9, 0)
        var date: LocalDate = initial.toLocalDate()
        var time: LocalTime = initial.toLocalTime()

        if (existing != null) {
            form.titleInput.setText(existing.title)
            form.noteInput.setText(existing.note)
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
            .setTitle(if (existing == null) R.string.countdown_add else R.string.countdown_edit)
            .setView(form.root)
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val title = form.titleInput.text?.toString()?.trim().orEmpty()
                if (title.isEmpty()) {
                    form.titleLayout.error = getString(R.string.title_required)
                    return@setOnClickListener
                }
                val dueAt = LocalDateTime.of(date, time).atZone(zone).toInstant().toEpochMilli()
                val dateChanged = existing == null || dueAt != existing.dueAt
                if (dateChanged && dueAt <= System.currentTimeMillis()) {
                    form.errorText.isVisible = true
                    return@setOnClickListener
                }
                val note = form.noteInput.text?.toString().orEmpty()
                if (existing == null) viewModel.add(title, note, dueAt)
                else viewModel.update(existing, title, note, dueAt)
                dialog.dismiss()
            }
        }
        dialog.window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
        )
        dialog.show()
    }

    override fun onDestroyView() {
        binding.countdownsRecycler.adapter = null
        super.onDestroyView()
        _binding = null
        lastCount = -1
    }
}
