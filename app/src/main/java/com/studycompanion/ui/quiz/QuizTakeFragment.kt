package com.studycompanion.ui.quiz

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.View
import androidx.core.graphics.ColorUtils
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import com.studycompanion.R
import com.studycompanion.databinding.FragmentQuizTakeBinding
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/** Runs a quiz: one question at a time, instant feedback, then a score. */
@AndroidEntryPoint
class QuizTakeFragment : Fragment(R.layout.fragment_quiz_take) {

    private var _binding: FragmentQuizTakeBinding? = null
    private val binding get() = _binding!!

    private val viewModel: QuizTakeViewModel by viewModels()

    private val optionButtons: List<MaterialButton>
        get() = listOf(binding.optionA, binding.optionB, binding.optionC, binding.optionD)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentQuizTakeBinding.bind(view)

        // The bottom bar is hidden here, so keep the buttons above the navigation bar.
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.updatePadding(bottom = bars.bottom)
            insets
        }

        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }
        binding.doneButton.setOnClickListener { findNavController().navigateUp() }
        binding.retryButton.setOnClickListener { viewModel.start() }
        binding.nextButton.setOnClickListener { viewModel.next() }
        optionButtons.forEachIndexed { slot, button -> button.setOnClickListener { viewModel.choose(slot) } }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect(::render)
            }
        }
    }

    private fun render(state: QuizTakeUiState) {
        if (state.loading) {
            binding.quizGroup.isVisible = false
            binding.resultGroup.isVisible = false
            return
        }
        if (state.finished) {
            renderResult(state)
            return
        }
        val q = state.current
        if (q == null) {
            // A quiz with no questions: nothing to run.
            findNavController().navigateUp()
            return
        }

        binding.resultGroup.isVisible = false
        binding.quizGroup.isVisible = true

        binding.counterText.text = getString(R.string.quiz_counter, state.index + 1, state.total)
        binding.quizProgress.progress = state.index * 100 / state.total
        binding.questionText.text = q.question

        val answered = state.selected != null
        val green = requireContext().getColor(R.color.sc_chip_green_text)
        val red = requireContext().getColor(R.color.sc_error)
        val neutralStroke = MaterialColors.getColor(binding.root, com.google.android.material.R.attr.colorOutline)
        val neutralText = MaterialColors.getColor(binding.root, com.google.android.material.R.attr.colorOnSurface)

        optionButtons.forEachIndexed { slot, button ->
            val text = q.slots[slot]
            button.isVisible = text.isNotBlank()
            button.text = getString(R.string.quiz_option_line, "ABCD"[slot], text)

            var stroke = neutralStroke
            var textColor = neutralText
            var fill = Color.TRANSPARENT
            if (answered) {
                when {
                    slot == q.correctIndex -> { stroke = green; textColor = green; fill = ColorUtils.setAlphaComponent(green, 38) }
                    slot == state.selected -> { stroke = red; textColor = red; fill = ColorUtils.setAlphaComponent(red, 38) }
                }
            }
            button.backgroundTintList = ColorStateList.valueOf(fill)
            button.strokeColor = ColorStateList.valueOf(stroke)
            button.setTextColor(textColor)
            // Keep the coloured states readable even though the buttons are disabled after answering.
            button.isClickable = !answered
        }

        binding.feedbackText.isVisible = answered
        if (answered) {
            val correct = state.selected == q.correctIndex
            binding.feedbackText.text = if (correct) {
                getString(R.string.quiz_correct)
            } else {
                getString(R.string.quiz_wrong, "ABCD"[q.correctIndex])
            }
            binding.feedbackText.setTextColor(if (correct) green else red)
        }
        binding.explanationText.isVisible = answered && q.explanation.isNotBlank()
        binding.explanationText.text = q.explanation

        binding.nextButton.isVisible = answered
        binding.nextButton.setText(if (state.index + 1 < state.total) R.string.quiz_next else R.string.quiz_finish)
    }

    private fun renderResult(state: QuizTakeUiState) {
        binding.quizGroup.isVisible = false
        binding.resultGroup.isVisible = true

        val percent = if (state.total == 0) 0 else state.score * 100 / state.total
        binding.scoreValue.text = getString(R.string.quiz_score_value, state.score, state.total)
        binding.percentText.text = getString(R.string.quiz_percent, percent)
        binding.resultMessage.setText(
            when {
                percent == 100 -> R.string.quiz_result_perfect
                percent >= 70 -> R.string.quiz_result_good
                percent >= 40 -> R.string.quiz_result_ok
                else -> R.string.quiz_result_low
            }
        )

        binding.missedGroup.isVisible = state.missed.isNotEmpty()
        binding.missedText.text = state.missed.joinToString("\n\n") {
            getString(R.string.quiz_missed_line, it.question, it.correctText)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
