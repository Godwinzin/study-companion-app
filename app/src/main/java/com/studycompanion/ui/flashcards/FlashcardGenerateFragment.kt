package com.studycompanion.ui.flashcards

import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.studycompanion.R
import com.studycompanion.data.local.entities.NoteEntity
import com.studycompanion.data.local.entities.SubjectEntity
import com.studycompanion.databinding.FragmentQuizGenerateBinding
import com.studycompanion.ui.common.canRetry
import com.studycompanion.ui.common.toMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/**
 * Generate flashcards with the AI, check them, then save them.
 * It shares its layout with the quiz generator; the texts are swapped in code.
 */
@AndroidEntryPoint
class FlashcardGenerateFragment : Fragment(R.layout.fragment_quiz_generate) {

    private var _binding: FragmentQuizGenerateBinding? = null
    private val binding get() = _binding!!

    private val viewModel: FlashcardGenerateViewModel by viewModels()
    private var subjects: List<SubjectEntity> = emptyList()
    private var pulse: ObjectAnimator? = null

    private val loaderColors = intArrayOf(
        R.color.sc_loader_1, R.color.sc_loader_2, R.color.sc_loader_3, R.color.sc_loader_4
    )

    private val discardGuard = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.card_generate_discard_title)
                .setMessage(R.string.quiz_generate_discard_message)
                .setPositiveButton(R.string.quiz_generate_discard) { _, _ ->
                    isEnabled = false
                    findNavController().navigateUp()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentQuizGenerateBinding.bind(view)

        // Swap the quiz wording for flashcard wording.
        binding.toolbar.title = getString(R.string.card_generate_title)
        binding.introText.setText(R.string.card_generate_intro)
        binding.countLabel.setText(R.string.card_generate_count_label)
        binding.generateButton.setText(R.string.card_generate_button)
        binding.reviewHint.setText(R.string.card_generate_review_hint)
        binding.emptyPreview.setText(R.string.card_generate_none_left)
        binding.titleLayout.isVisible = false      // cards have no quiz name

        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, discardGuard)
        binding.toolbar.setNavigationOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }

        setUpSubjects()

        val adapter = GeneratedCardAdapter(
            onEdit = { showEdit(it) },
            onDelete = { viewModel.deleteDraft(it.id) }
        )
        binding.previewRecycler.adapter = adapter

        binding.generateButton.setOnClickListener { startGenerating() }
        binding.retryButton.setOnClickListener { startGenerating() }
        binding.editRequestButton.setOnClickListener { viewModel.backToInput() }
        binding.againButton.setOnClickListener { viewModel.backToInput() }
        binding.saveButton.setOnClickListener { save() }
        binding.pickNoteButton.setOnClickListener { pickNote() }
        letNotesScrollInside()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.state.collect { render(it, adapter) } }
                launch { viewModel.online.collect { onOnlineChanged(it) } }
                launch { viewModel.saved.collect { onSaved(it) } }
            }
        }
    }

    private fun setUpSubjects() {
        viewLifecycleOwner.lifecycleScope.launch {
            subjects = viewModel.loadSubjects()
            val labels = listOf(getString(R.string.no_subject)) + subjects.map { it.name }
            binding.subjectInput.setAdapter(
                ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, labels)
            )
            if (binding.subjectInput.text.isNullOrEmpty()) {
                // Start on the subject that was selected on the Cards tab.
                val index = subjects.indexOfFirst { it.id == viewModel.initialSubjectId } + 1
                binding.subjectInput.setText(labels[index], false)
            }
        }
    }

    private fun startGenerating() {
        val topic = binding.topicInput.text?.toString()?.trim().orEmpty()
        val notes = binding.notesInput.text?.toString()?.trim().orEmpty()
        if (topic.isEmpty() && notes.isEmpty()) {
            binding.topicLayout.error = getString(R.string.quiz_generate_need_material)
            return
        }
        binding.topicLayout.error = null

        val imm = requireContext().getSystemService(InputMethodManager::class.java)
        imm.hideSoftInputFromWindow(binding.root.windowToken, 0)

        val count = when (binding.countGroup.checkedChipId) {
            R.id.chipCount5 -> 5
            R.id.chipCount15 -> 15
            else -> 10
        }
        val steps = resources.getStringArray(R.array.ai_progress_flashcards).size
        viewModel.generate(topic, notes, count, steps)
    }

    private fun save() {
        val chosen = binding.subjectInput.text?.toString()
        val subjectId = subjects.firstOrNull { it.name == chosen }?.id
        viewModel.save(subjectId)
    }

    private fun onSaved(count: Int) {
        discardGuard.isEnabled = false
        Toast.makeText(
            requireContext(),
            resources.getQuantityString(R.plurals.card_generate_saved, count, count),
            Toast.LENGTH_SHORT
        ).show()
        findNavController().navigateUp()
    }

    private fun render(state: CardGenerateUiState, adapter: GeneratedCardAdapter) {
        binding.inputGroup.isVisible = state is CardGenerateUiState.Input
        binding.loadingGroup.isVisible = state is CardGenerateUiState.Loading
        binding.errorGroup.isVisible = state is CardGenerateUiState.Failed
        binding.previewGroup.isVisible = state is CardGenerateUiState.Preview
        discardGuard.isEnabled = state is CardGenerateUiState.Preview && state.drafts.isNotEmpty()
        setSkeletonPulsing(state is CardGenerateUiState.Loading)

        when (state) {
            CardGenerateUiState.Input -> {
                binding.progressText.text = ""
                binding.progressText.alpha = 1f
            }
            is CardGenerateUiState.Loading -> {
                val lines = resources.getStringArray(R.array.ai_progress_flashcards)
                setProgressText(lines[minOf(state.step, lines.lastIndex)], state.step)
            }
            is CardGenerateUiState.Failed -> {
                binding.errorText.text = state.error.toMessage(requireContext())
                binding.retryButton.isVisible = state.error.canRetry
            }
            is CardGenerateUiState.Preview -> {
                val count = state.drafts.size
                adapter.submitList(state.drafts)
                binding.emptyPreview.isVisible = count == 0
                binding.saveButton.text =
                    resources.getQuantityString(R.plurals.card_generate_save, count, count)
                binding.saveButton.isEnabled = count > 0
            }
        }
    }

    private fun onOnlineChanged(online: Boolean) {
        binding.bannerOffline.isVisible = !online
        binding.generateButton.isEnabled = online
        binding.retryButton.isEnabled = online
    }

    private fun setProgressText(text: String, step: Int) {
        val color = ContextCompat.getColor(requireContext(), loaderColors[step % loaderColors.size])
        val view = binding.progressText
        if (view.text.toString() == text) return
        if (view.text.isEmpty()) {
            applyProgress(text, color)
            return
        }
        view.animate().alpha(0f).setDuration(150).withEndAction {
            if (_binding == null) return@withEndAction
            applyProgress(text, color)
            view.animate().alpha(1f).setDuration(150).start()
        }.start()
    }

    private fun applyProgress(text: String, color: Int) {
        binding.progressText.text = text
        binding.progressText.setTextColor(color)
        binding.progressIcon.imageTintList = ColorStateList.valueOf(color)
    }

    private fun setSkeletonPulsing(active: Boolean) {
        if (active) {
            if (pulse == null) {
                pulse = ObjectAnimator.ofFloat(binding.skeletonContainer, View.ALPHA, 1f, 0.45f).apply {
                    duration = 800
                    repeatMode = ValueAnimator.REVERSE
                    repeatCount = ValueAnimator.INFINITE
                    interpolator = AccelerateDecelerateInterpolator()
                    start()
                }
            }
        } else {
            pulse?.cancel()
            pulse = null
            binding.skeletonContainer.alpha = 1f
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun letNotesScrollInside() {
        binding.notesInput.setOnTouchListener { v, event ->
            if (v.canScrollVertically(1) || v.canScrollVertically(-1)) {
                v.parent.requestDisallowInterceptTouchEvent(true)
                if (event.action == MotionEvent.ACTION_UP) {
                    v.parent.requestDisallowInterceptTouchEvent(false)
                }
            }
            false
        }
    }

    private fun pickNote() {
        viewLifecycleOwner.lifecycleScope.launch {
            val notes = viewModel.loadNotes()
            if (notes.isEmpty()) {
                Snackbar.make(binding.root, R.string.quiz_generate_no_notes, Snackbar.LENGTH_SHORT).show()
                return@launch
            }
            val untitled = getString(R.string.quiz_generate_note_untitled)
            val labels = notes.map { item ->
                val title = item.note.title.ifBlank { untitled }
                item.subjectName?.let { "$title  ($it)" } ?: title
            }.toTypedArray()

            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.quiz_generate_pick_note)
                .setItems(labels) { _, which -> useNote(notes[which].note) }
                .show()
        }
    }

    /** Selects the note's subject in the dropdown, if the note has one. */
    private fun selectSubjectOf(note: NoteEntity) {
        val subject = subjects.firstOrNull { it.id == note.subjectId } ?: return
        binding.subjectInput.setText(subject.name, false)
    }

    private fun useNote(note: NoteEntity) {
        val limit = 12_000
        val body = note.body.trim()
        binding.notesInput.setText(body.take(limit))
        if (body.length > limit) {
            Snackbar.make(
                binding.root,
                getString(R.string.quiz_generate_note_truncated, limit),
                Snackbar.LENGTH_LONG
            ).show()
        }
        if (binding.topicInput.text.isNullOrBlank() && note.title.isNotBlank()) {
            binding.topicInput.setText(note.title.take(200))
        }
        binding.topicLayout.error = null
        selectSubjectOf(note)
    }

    private fun showEdit(draft: DraftCard) {
        FlashcardDialogs.showDraftForm(
            context = requireContext(),
            inflater = layoutInflater,
            initialFront = draft.front,
            initialBack = draft.back
        ) { front, back -> viewModel.updateDraft(draft.id, front, back) }
    }

    override fun onStop() {
        super.onStop()
        pulse?.cancel()
        pulse = null
    }

    override fun onDestroyView() {
        pulse?.cancel()
        pulse = null
        binding.previewRecycler.adapter = null
        super.onDestroyView()
        _binding = null
    }
}