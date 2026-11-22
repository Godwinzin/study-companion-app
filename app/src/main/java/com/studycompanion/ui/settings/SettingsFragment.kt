package com.studycompanion.ui.settings

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.studycompanion.R
import com.studycompanion.data.preferences.ThemeMode
import com.studycompanion.data.preferences.UserPreferences
import com.studycompanion.databinding.FragmentSettingsBinding
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import com.studycompanion.data.repository.AssessmentRepository
import com.studycompanion.ui.common.DateTimePickers
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
@AndroidEntryPoint

class SettingsFragment : Fragment(R.layout.fragment_settings) {

    @Inject lateinit var prefs: UserPreferences
    @Inject lateinit var assessments: AssessmentRepository

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentSettingsBinding.bind(view)

        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }

        viewLifecycleOwner.lifecycleScope.launch {
            // Show the saved values first, then start listening for changes.
            binding.themeGroup.check(
                when (prefs.themeMode.first()) {
                    ThemeMode.SYSTEM -> R.id.radioSystem
                    ThemeMode.LIGHT -> R.id.radioLight
                    ThemeMode.DARK -> R.id.radioDark
                }
            )
            binding.nameInput.setText(prefs.userName.first())
            binding.goalInput.setText(prefs.dailyGoalMinutes.first().toString())

            binding.themeGroup.setOnCheckedChangeListener { _, checkedId ->
                val mode = when (checkedId) {
                    R.id.radioLight -> ThemeMode.LIGHT
                    R.id.radioDark -> ThemeMode.DARK
                    else -> ThemeMode.SYSTEM
                }
                viewLifecycleOwner.lifecycleScope.launch {
                    prefs.setThemeMode(mode)                       // save first...
                    AppCompatDelegate.setDefaultNightMode(mode.nightMode) // ...then apply (recreates the activity)
                }
            }
        }

        binding.saveNameButton.setOnClickListener {
            val name = binding.nameInput.text?.toString()?.trim().orEmpty()
            if (name.isEmpty()) {
                binding.nameLayout.error = getString(R.string.name_required)
                return@setOnClickListener
            }
            binding.nameLayout.error = null
            viewLifecycleOwner.lifecycleScope.launch {
                prefs.setUserName(name)
                Toast.makeText(requireContext(), R.string.saved, Toast.LENGTH_SHORT).show()
            }
        }
        binding.saveGoalButton.setOnClickListener {
            val minutes = binding.goalInput.text?.toString()?.trim()?.toIntOrNull()
            if (minutes == null || minutes !in 10..600) {
                binding.goalLayout.error = getString(R.string.goal_invalid)
                return@setOnClickListener
            }
            binding.goalLayout.error = null
            viewLifecycleOwner.lifecycleScope.launch {
                prefs.setDailyGoalMinutes(minutes)
                Toast.makeText(requireContext(), R.string.saved, Toast.LENGTH_SHORT).show()
            }
        }
        val timeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())

        fun showMorningTime(minutes: Int) {
            binding.morningTimeButton.text = getString(
                R.string.morning_time_button,
                LocalTime.of(minutes / 60, minutes % 60).format(timeFormatter)
            )
        }

        viewLifecycleOwner.lifecycleScope.launch {
            showMorningTime(prefs.morningReminderMinutes.first())
        }

        binding.morningTimeButton.setOnClickListener {
            viewLifecycleOwner.lifecycleScope.launch {
                val current = prefs.morningReminderMinutes.first()
                DateTimePickers.pickTime(
                    requireContext(),
                    childFragmentManager,
                    LocalTime.of(current / 60, current % 60)
                ) { picked ->
                    val minutes = picked.hour * 60 + picked.minute
                    viewLifecycleOwner.lifecycleScope.launch {
                        prefs.setMorningReminderMinutes(minutes)
                        assessments.rebuildUpcomingReminders() // existing CATs follow the new time
                        showMorningTime(minutes)
                        Toast.makeText(requireContext(), R.string.morning_time_saved, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}