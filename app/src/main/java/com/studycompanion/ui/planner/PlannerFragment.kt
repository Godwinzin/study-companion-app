package com.studycompanion.ui.planner

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.format.DateFormat
import android.view.View
import android.view.WindowManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import com.studycompanion.R
import com.studycompanion.databinding.DialogReminderFormBinding
import com.studycompanion.databinding.FragmentPlannerBinding
import com.studycompanion.domain.models.RepeatRule
import com.studycompanion.notifications.NotificationHelper
import com.studycompanion.notifications.ReminderScheduler
import com.studycompanion.ui.common.Dialogs
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import com.studycompanion.data.local.entities.ReminderEntity
import com.studycompanion.domain.models.ReminderStatus

@AndroidEntryPoint
class PlannerFragment : Fragment(R.layout.fragment_planner) {

    @Inject lateinit var scheduler: ReminderScheduler
    @Inject lateinit var notificationHelper: NotificationHelper

    private var _binding: FragmentPlannerBinding? = null
    private val binding get() = _binding!!

    private val viewModel: PlannerViewModel by viewModels()

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val currentBinding = _binding ?: return@registerForActivityResult
            updatePermissionCards()
            if (!granted) {
                Snackbar.make(currentBinding.root, R.string.notifications_blocked, Snackbar.LENGTH_LONG)
                    .setAction(R.string.settings) { openNotificationSettings() }
                    .show()
            }
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentPlannerBinding.bind(view)

        val adapter = ReminderAdapter { reminder -> showReminderOptions(reminder) }
        binding.remindersRecycler.adapter = adapter

        binding.addReminderFab.setOnClickListener { showAddReminderDialog() }
        binding.allowNotificationsButton.setOnClickListener { requestNotifications() }
        binding.exactAlarmButton.setOnClickListener { openExactAlarmSettings() }
        binding.openAppSettingsButton.setOnClickListener { openAppSettings() }
        binding.dismissTipButton.setOnClickListener { viewModel.dismissReliabilityTip() }
        binding.remindersRecycler.isNestedScrollingEnabled = false

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.reminders.collect { list ->
                        if (list == null) return@collect
                        adapter.submitList(list)
                        binding.emptyState.isVisible = list.isEmpty()
                        binding.remindersRecycler.isVisible = list.isNotEmpty()
                        syncSuggestionSwitches(list)
                    }
                }
                launch {
                    viewModel.showReliabilityTip.collect { show ->
                        binding.reliabilityCard.isVisible = show
                    }
                }
            }
        }
    }

    private fun syncSuggestionSwitches(list: List<ReminderEntity>) {
        bindSuggestion(binding.dailyPromptSwitch, getString(R.string.suggest_daily_title), 20, list)
        bindSuggestion(binding.readingTargetSwitch, getString(R.string.suggest_reading_title), 21, list)
        bindSuggestion(binding.flashcardSwitch, getString(R.string.suggest_cards_title), 18, list)
    }

    /**
     * A suggestion is "on" when a daily reminder with its title exists. Turning it on creates one at
     * the next [hour]:00; turning it off removes every reminder carrying that title.
     */
    private fun bindSuggestion(
        toggle: com.google.android.material.materialswitch.MaterialSwitch,
        title: String,
        hour: Int,
        list: List<ReminderEntity>
    ) {
        val existing = list.filter { it.title == title && it.repeatRule == RepeatRule.DAILY }
        toggle.setOnCheckedChangeListener(null)
        toggle.isChecked = existing.isNotEmpty()
        toggle.setOnCheckedChangeListener { _, checked ->
            if (checked) {
                var next = LocalDateTime.of(LocalDate.now(), LocalTime.of(hour, 0))
                if (!next.isAfter(LocalDateTime.now())) next = next.plusDays(1)
                viewModel.addReminder(
                    title, next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), RepeatRule.DAILY
                )
                if (!notificationHelper.notificationsEnabled() &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ) {
                    requestNotifications()
                }
            } else {
                val current = viewModel.reminders.value.orEmpty()
                    .filter { it.title == title && it.repeatRule == RepeatRule.DAILY }
                current.forEach {
                    viewModel.deleteReminder(it.id)
                    notificationHelper.cancel(it.id)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // The user may have changed a permission in system settings and come back.
        if (_binding != null) updatePermissionCards()
    }

    private fun updatePermissionCards() {
        binding.notificationsCard.isVisible = !notificationHelper.notificationsEnabled()
        binding.exactAlarmCard.isVisible = !scheduler.canScheduleExact()
    }

    private fun requestNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            openNotificationSettings()
        }
    }

    private fun openNotificationSettings() {
        startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().packageName)
        )
    }

    private fun openExactAlarmSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            startActivity(
                Intent(
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    Uri.fromParts("package", requireContext().packageName, null)
                )
            )
        }
    }
    private fun openAppSettings() {
        startActivity(
            Intent(
                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.fromParts("package", requireContext().packageName, null)
            )
        )
    }
    private fun showReminderOptions(reminder: ReminderEntity) {
        val oneTime = reminder.repeatRule == RepeatRule.NONE
        val open = oneTime &&
                (reminder.status == ReminderStatus.SCHEDULED || reminder.status == ReminderStatus.FIRED)
        val options = mutableListOf<Pair<String, () -> Unit>>()

        if (open) {
            options.add(getString(R.string.action_done) to {
                viewModel.complete(reminder.id)
                notificationHelper.cancel(reminder.id)
            })
            if (reminder.status == ReminderStatus.FIRED || reminder.snoozedUntil != null) {
                options.add(getString(R.string.action_snooze) to {
                    viewModel.snooze(reminder.id)
                    notificationHelper.cancel(reminder.id)
                })
            }
            options.add(getString(R.string.action_skip) to {
                viewModel.skip(reminder.id)
                notificationHelper.cancel(reminder.id)
            })
        }
        options.add(getString(R.string.delete_reminder) to {
            Dialogs.showConfirmDelete(
                context = requireContext(),
                title = getString(R.string.delete_reminder),
                message = getString(R.string.delete_reminder_message)
            ) {
                viewModel.deleteReminder(reminder.id)
                notificationHelper.cancel(reminder.id)
            }
        })

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(reminder.title)
            .setItems(options.map { it.first }.toTypedArray()) { _, which -> options[which].second() }
            .show()
    }

    private fun showAddReminderDialog() {
        val context = requireContext()
        val form = DialogReminderFormBinding.inflate(layoutInflater)

        // Default to two minutes from now, which makes testing quick.
        val initial = LocalDateTime.now().plusMinutes(2)
        var date: LocalDate = initial.toLocalDate()
        var time: LocalTime = initial.toLocalTime().withSecond(0).withNano(0)

        val dateFormatter = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.getDefault())
        val timeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

        fun refreshButtons() {
            form.dateButton.text = date.format(dateFormatter)
            form.timeButton.text = time.format(timeFormatter)
            form.errorText.isVisible = false
        }
        refreshButtons()

        form.dateButton.setOnClickListener {
            val picker = MaterialDatePicker.Builder.datePicker()
                .setTitleText(R.string.select_date)
                .setSelection(date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
                .build()
            picker.addOnPositiveButtonClickListener { selection ->
                date = Instant.ofEpochMilli(selection).atZone(ZoneOffset.UTC).toLocalDate()
                refreshButtons()
            }
            picker.show(childFragmentManager, "date_picker")
        }

        form.timeButton.setOnClickListener {
            val picker = MaterialTimePicker.Builder()
                .setTimeFormat(
                    if (DateFormat.is24HourFormat(context)) TimeFormat.CLOCK_24H else TimeFormat.CLOCK_12H
                )
                .setHour(time.hour)
                .setMinute(time.minute)
                .build()
            picker.addOnPositiveButtonClickListener {
                time = LocalTime.of(picker.hour, picker.minute)
                refreshButtons()
            }
            picker.show(childFragmentManager, "time_picker")
        }

        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle(R.string.add_reminder)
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
                form.titleLayout.error = null

                val triggerAt = LocalDateTime.of(date, time)
                    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                if (triggerAt <= System.currentTimeMillis()) {
                    form.errorText.isVisible = true
                    return@setOnClickListener
                }

                val repeat = when (form.repeatGroup.checkedChipId) {
                    R.id.chipDaily -> RepeatRule.DAILY
                    R.id.chipWeekly -> RepeatRule.WEEKLY
                    else -> RepeatRule.NONE
                }
                viewModel.addReminder(title, triggerAt, repeat)
                dialog.dismiss()

                // Ask for the notification permission the first time it is needed.
                if (!notificationHelper.notificationsEnabled() &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ) {
                    requestNotifications()
                }
            }
        }
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        dialog.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}