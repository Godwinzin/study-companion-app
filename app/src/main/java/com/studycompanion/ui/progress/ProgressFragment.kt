package com.studycompanion.ui.progress

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.studycompanion.R
import com.studycompanion.databinding.FragmentProgressBinding
import com.studycompanion.databinding.ItemProgressSubjectBinding
import com.studycompanion.ui.common.SubjectColors
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import java.time.format.TextStyle
import java.util.Locale

/** The Progress tab: streak, totals for the chosen period, a daily chart and time per subject. */
@AndroidEntryPoint
class ProgressFragment : Fragment(R.layout.fragment_progress) {

    private var _binding: FragmentProgressBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ProgressViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentProgressBinding.bind(view)

        binding.rangeGroup.check(if (viewModel.rangeDays.value == 30) R.id.chipMonth else R.id.chipWeek)
        binding.rangeGroup.setOnCheckedStateChangeListener { _, ids ->
            viewModel.setRange(if (ids.firstOrNull() == R.id.chipMonth) 30 else 7)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state -> state?.let(::render) }
            }
        }
    }

    private fun render(s: ProgressUiState) {
        // Streak
        binding.streakValue.text = resources.getQuantityString(R.plurals.streak_days, s.streak, s.streak)
        binding.streakBest.text = getString(R.string.progress_best_streak, s.bestStreak)
        binding.streakHint.setText(
            when {
                s.activeToday -> R.string.progress_streak_done
                s.streak > 0 -> R.string.progress_streak_keep
                else -> R.string.progress_streak_start
            }
        )

        // Totals for the period
        binding.periodLabel.setText(if (s.rangeDays == 30) R.string.progress_last_30 else R.string.progress_last_7)
        binding.studyTimeValue.text = formatDuration(s.studyMinutes)
        binding.sessionsValue.text = s.sessionsDone.toString()
        binding.pagesValue.text = s.pagesRead.toString()
        binding.quizValue.text = s.quizAverage?.let { getString(R.string.progress_percent, it) }
            ?: getString(R.string.progress_none)
        binding.quizDetail.text = resources.getQuantityString(R.plurals.progress_quizzes_taken, s.quizzesTaken, s.quizzesTaken)

        // Chart
        val points = s.days.map { day ->
            val label = if (s.rangeDays == 7) {
                day.date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(3)
            } else {
                day.date.dayOfMonth.toString()
            }
            LineChartView.Point(label, day.minutes, day.date == java.time.LocalDate.now())
        }
        binding.chart.setPoints(points, showValues = s.rangeDays == 7, labelEvery = if (s.rangeDays == 7) 1 else 5)
        binding.chartEmpty.isVisible = s.studyMinutes == 0

        // Time per subject
        binding.subjectContainer.removeAllViews()
        binding.subjectsEmpty.isVisible = s.subjects.isEmpty()
        val max = s.subjects.maxOfOrNull { it.minutes }?.coerceAtLeast(1) ?: 1
        val inflater = LayoutInflater.from(requireContext())
        s.subjects.forEach { item ->
            val row = ItemProgressSubjectBinding.inflate(inflater, binding.subjectContainer, false)
            val color = SubjectColors.forId(item.subjectId)
            row.nameText.text = item.name ?: getString(R.string.no_subject)
            row.timeText.text = formatDuration(item.minutes)
            row.bar.max = max
            row.bar.progress = item.minutes
            row.bar.setIndicatorColor(color)
            binding.subjectContainer.addView(row.root)
        }

        // Flashcards
        binding.cardsValue.text = resources.getQuantityString(R.plurals.progress_cards_total, s.cards.total, s.cards.total)
        binding.cardsDetail.text = if (s.cards.total == 0) {
            getString(R.string.home_cards_empty)
        } else {
            getString(R.string.progress_cards_due, s.cards.available)
        }
    }

    private fun formatDuration(minutes: Int): String = when {
        minutes < 60 -> getString(R.string.progress_minutes, minutes)
        minutes % 60 == 0 -> getString(R.string.progress_hours, minutes / 60)
        else -> getString(R.string.progress_hours_minutes, minutes / 60, minutes % 60)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
