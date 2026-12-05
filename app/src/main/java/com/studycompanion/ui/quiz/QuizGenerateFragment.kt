package com.studycompanion.ui.quiz

import android.os.Bundle
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import androidx.activity.OnBackPressedCallback
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.studycompanion.data.local.entities.NoteEntity
import com.studycompanion.R
import com.studycompanion.data.local.entities.QuizQuestionEntity
import com.studycompanion.data.local.entities.SubjectEntity
import com.studycompanion.databinding.FragmentQuizGenerateBinding
import com.studycompanion.ui.common.canRetry
import com.studycompanion.ui.common.toMessage
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import android.annotation.SuppressLint
import android.view.MotionEvent
import android.animation.ObjectAnimator
import android.animation.ValueAnimator
import android.content.res.ColorStateList
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.core.content.ContextCompat

/** Generate quiz questions with the AI, check them, then save them. */
@AndroidEntryPoint
class QuizGenerateFragment : Fragment(R.layout.fragment_quiz_generate) {

    private var _binding: FragmentQuizGenerateBinding? = null
    private val binding get() = _binding!!

    private val viewModel: QuizGenerateViewModel by viewModels()
    private var subjects: List<SubjectEntity> = emptyList()

    /** Lets the notes box scroll its own text instead of the whole page taking over. */
    @SuppressLint("ClickableViewAccessibility")
    private fun letNotesScrollInside() {
        binding.notesInput.setOnTouchListener { v, event ->
            if (v.canScrollVertically(1) || v.canScrollVertically(-1)) {
                v.parent.requestDisallowInterceptTouchEvent(true)
                if (event.action == MotionEvent.ACTION_UP) {
                    v.parent.requestDisallowInterceptTouchEvent(false)
                }
            }
            false // we only borrow the touch, the box still handles it normally
        }
    }

    /** Active only while there are unsaved questions on screen. */
    private val discardGuard = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.quiz_generate_discard_title)
                .setMessage(R.string.quiz_generate_discard_message)
                .setPositiveButton(R.string.quiz_generate_discard) { _, _ ->
                    isEnabled = false
                    findNavController().navigateUp()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
    }

    private var pulse: ObjectAnimator? = null

    /** The message colours, in order. They repeat if there are more lines than colours. */
    private val loaderColors = intArrayOf(
        R.color.sc_loader_1, R.color.sc_loader_2, R.color.sc_loader_3, R.color.sc_loader_4
    )

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentQuizGenerateBinding.bind(view)

        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, discardGuard)
        binding.toolbar.setNavigationOnClickListener {
            requireActivity().onBackPressedDispatcher.onBackPressed()
        }

        val newQuiz = viewModel.quizId == 0L
        binding.titleLayout.isVisible = newQuiz
        binding.subjectLayout.isVisible = newQuiz
        if (newQuiz) setUpSubjects()

        val adapter = GeneratedQuestionAdapter(
            onEdit = { showEdit(it) },
            onDelete = { viewModel.deleteDraft(it.id) }
        )
        binding.previewRecycler.adapter = adapter

        binding.generateButton.setOnClickListener { startGenerating() }
        letNotesScrollInside()
        binding.retryButton.setOnClickListener { startGenerating() }
        binding.editRequestButton.setOnClickListener { viewModel.backToInput() }
        binding.againButton.setOnClickListener { viewModel.backToInput() }
        binding.saveButton.setOnClickListener { save() }
        binding.pickNoteButton.setOnClickListener { pickNote() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.state.collect { render(it, adapter) } }
                launch { viewModel.online.collect { onOnlineChanged(it) } }
                launch { viewModel.saved.collect { openSaved(it) } }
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
                binding.subjectInput.setText(labels[0], false)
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
        val steps = resources.getStringArray(R.array.ai_progress_quiz).size
        viewModel.generate(topic, notes, count, steps)
    }

    private fun save() {
        val topic = binding.topicInput.text?.toString()?.trim().orEmpty()
        val notes = binding.notesInput.text?.toString()?.trim().orEmpty()
        val title = binding.titleInput.text?.toString()?.trim().orEmpty()
            .ifEmpty { topic }
            .ifEmpty { notes.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(40).orEmpty() }
            .ifEmpty { getString(R.string.quiz_generate_default_title) }
        val chosen = binding.subjectInput.text?.toString()
        val subjectId = subjects.firstOrNull { it.name == chosen }?.id
        viewModel.save(title, subjectId)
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
        // The note's title gives the AI some context, and names the quiz if you leave the name empty.
        if (binding.topicInput.text.isNullOrBlank() && note.title.isNotBlank()) {
            binding.topicInput.setText(note.title.take(200))
        }
        binding.topicLayout.error = null
        if (viewModel.quizId == 0L) selectSubjectOf(note)
    }

    private fun render(state: GenerateUiState, adapter: GeneratedQuestionAdapter) {
        binding.inputGroup.isVisible = state is GenerateUiState.Input
        binding.loadingGroup.isVisible = state is GenerateUiState.Loading
        binding.errorGroup.isVisible = state is GenerateUiState.Failed
        binding.previewGroup.isVisible = state is GenerateUiState.Preview
        discardGuard.isEnabled = state is GenerateUiState.Preview && state.drafts.isNotEmpty()
        setSkeletonPulsing(state is GenerateUiState.Loading)

        when (state) {
            GenerateUiState.Input -> {
                binding.progressText.text = ""
                binding.progressText.alpha = 1f
            }
            is GenerateUiState.Loading -> {
                val lines = resources.getStringArray(R.array.ai_progress_quiz)
                setProgressText(lines[minOf(state.step, lines.lastIndex)], state.step)
            }
            is GenerateUiState.Failed -> {
                binding.errorText.text = state.error.toMessage(requireContext())
                binding.retryButton.isVisible = state.error.canRetry
            }
            is GenerateUiState.Preview -> {
                val count = state.drafts.size
                adapter.submitList(state.drafts)
                binding.emptyPreview.isVisible = count == 0
                binding.saveButton.text =
                    resources.getQuantityString(R.plurals.quiz_generate_save, count, count)
                binding.saveButton.isEnabled = count > 0
            }
        }
    }

    private fun onOnlineChanged(online: Boolean) {
        binding.bannerOffline.isVisible = !online
        binding.generateButton.isEnabled = online
        binding.retryButton.isEnabled = online
    }

    /** Fades the old line out and the new one in, so changes feel smooth. */
    /** Fades to the next line and changes its colour. The icon follows the same colour. */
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

    /** A slow fade in and out on the placeholder cards, only while loading. */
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

    private fun showEdit(draft: DraftQuestion) {
        // The existing question form works on a database entity, so wrap the draft in one.
        val asEntity = QuizQuestionEntity(
            quizId = 0,
            question = draft.question,
            optionA = draft.options[0],
            optionB = draft.options[1],
            optionC = draft.options[2],
            optionD = draft.options[3],
            correctIndex = draft.correctIndex,
            explanation = draft.explanation
        )
        QuizDialogs.showQuestionForm(
            context = requireContext(),
            inflater = layoutInflater,
            titleRes = R.string.quiz_edit_question,
            existing = asEntity
        ) { question, options, correct, explanation ->
            viewModel.updateDraft(draft.id, question, options, correct, explanation)
        }
    }

    private fun openSaved(quizId: Long) {
        discardGuard.isEnabled = false
        if (viewModel.quizId == 0L) {
            // A new quiz: replace this screen with the quiz, so Back goes to the list.
            val options = NavOptions.Builder()
                .setPopUpTo(R.id.quizGenerateFragment, true)
                .build()
            findNavController().navigate(R.id.quizDetailFragment, bundleOf("quizId" to quizId), options)
        } else {
            findNavController().navigateUp()
        }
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