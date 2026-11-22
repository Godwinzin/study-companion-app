package com.studycompanion.ui.flashcards

import android.os.Bundle
import android.view.View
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
import com.studycompanion.R
import com.studycompanion.data.local.entities.FlashcardEntity
import com.studycompanion.databinding.FragmentFlashcardReviewBinding
import com.studycompanion.domain.usecases.Grade
import com.studycompanion.domain.usecases.Sm2
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/** Shows one card at a time: question, reveal, then four answer buttons. */
@AndroidEntryPoint
class ReviewFragment : Fragment(R.layout.fragment_flashcard_review) {

    private var _binding: FragmentFlashcardReviewBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ReviewViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentFlashcardReviewBinding.bind(view)

        // The bottom bar is hidden here, so keep the buttons above the navigation bar.
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.updatePadding(bottom = bars.bottom)
            insets
        }

        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }
        binding.doneButton.setOnClickListener { findNavController().navigateUp() }
        binding.cardArea.setOnClickListener { viewModel.reveal() }
        binding.showAnswerButton.setOnClickListener { viewModel.reveal() }
        binding.gradeAgain.setOnClickListener { viewModel.answer(Grade.AGAIN) }
        binding.gradeHard.setOnClickListener { viewModel.answer(Grade.HARD) }
        binding.gradeGood.setOnClickListener { viewModel.answer(Grade.GOOD) }
        binding.gradeEasy.setOnClickListener { viewModel.answer(Grade.EASY) }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect(::render)
            }
        }
    }

    private fun render(state: ReviewUiState) {
        if (state.loading) {
            binding.reviewGroup.isVisible = false
            binding.finishedGroup.isVisible = false
            return
        }

        val card = state.current
        if (card == null) {
            binding.reviewGroup.isVisible = false
            binding.finishedGroup.isVisible = true
            if (state.reviewed == 0) {
                binding.finishedTitle.setText(R.string.review_nothing_title)
                binding.finishedMessage.setText(R.string.review_nothing_message)
            } else {
                binding.finishedTitle.setText(R.string.review_done_title)
                binding.finishedMessage.text = resources.getQuantityString(
                    R.plurals.review_done_message, state.reviewed, state.reviewed
                )
            }
            return
        }

        binding.finishedGroup.isVisible = false
        binding.reviewGroup.isVisible = true

        binding.counterText.text = getString(R.string.review_counter, state.reviewed + 1, state.total)
        binding.reviewProgress.progress =
            if (state.total == 0) 0 else state.reviewed * 100 / state.total

        binding.sideLabel.setText(if (state.revealed) R.string.review_answer else R.string.review_question)
        binding.cardText.text = if (state.revealed) card.back else card.front
        binding.hintText.isVisible = !state.revealed
        binding.showAnswerButton.isVisible = !state.revealed
        binding.gradeRow.isVisible = state.revealed

        if (state.revealed) bindGradeButtons(card)
    }

    /** Each button shows how long until the card returns if it is chosen. */
    private fun bindGradeButtons(card: FlashcardEntity) {
        fun label(nameRes: Int, grade: Grade): String =
            getString(nameRes) + "\n" + intervalLabel(Sm2.nextIntervalDays(card, grade))

        binding.gradeAgain.text = label(R.string.grade_again, Grade.AGAIN)
        binding.gradeHard.text = label(R.string.grade_hard, Grade.HARD)
        binding.gradeGood.text = label(R.string.grade_good, Grade.GOOD)
        binding.gradeEasy.text = label(R.string.grade_easy, Grade.EASY)
    }

    private fun intervalLabel(days: Int): String = when {
        days <= 0 -> getString(R.string.interval_minutes, Sm2.LEARNING_MINUTES)
        days < 30 -> resources.getQuantityString(R.plurals.interval_days, days, days)
        days < 365 -> resources.getQuantityString(R.plurals.interval_months, days / 30, days / 30)
        else -> getString(R.string.interval_year)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
