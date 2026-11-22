package com.studycompanion.ui.notes

import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.SpannableString
import android.text.TextWatcher
import android.text.style.StrikethroughSpan
import android.text.style.UnderlineSpan
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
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
import com.studycompanion.data.local.entities.SubjectEntity
import com.studycompanion.databinding.FragmentNoteEditorBinding
import com.studycompanion.ui.common.Dialogs
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import android.view.inputmethod.EditorInfo
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.google.android.material.chip.Chip
import com.google.android.material.snackbar.Snackbar
import com.studycompanion.ui.flashcards.FlashcardDialogs
import com.studycompanion.ui.flashcards.FlashcardsViewModel

@AndroidEntryPoint
class NoteEditorFragment : Fragment(R.layout.fragment_note_editor) {

    private var _binding: FragmentNoteEditorBinding? = null
    private val binding get() = _binding!!

    private val viewModel: NoteEditorViewModel by viewModels()
    private val cardViewModel: FlashcardsViewModel by viewModels()
    private lateinit var controller: RichTextController

    private var subjects: List<SubjectEntity> = emptyList()
    private var subjectLabels: List<String> = emptyList()
    private var subjectsReady = false
    private var populated = false
    private var suppressEdits = false

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentNoteEditorBinding.bind(view)

        // The bottom bar is hidden here, so keep the formatting bar above the keyboard or navigation bar.
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.updatePadding(bottom = maxOf(ime.bottom, bars.bottom))
            insets
        }

        binding.toolbar.setNavigationOnClickListener { findNavController().navigateUp() }
        binding.toolbar.inflateMenu(R.menu.menu_note_editor)
        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.action_delete_note -> {
                    confirmDelete()
                    true
                }
                R.id.action_make_flashcard -> {
                    makeFlashcard()
                    true
                }
                else -> false
            }
        }

        // The controller is attached first, so formatting is in place before each save is prepared.
        controller = RichTextController(
            edit = binding.bodyInput,
            onStateChanged = ::refreshToolbar,
            onContentChanged = ::notifyEdited
        )
        controller.attach()

        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (!suppressEdits) notifyEdited()
            }
        }
        binding.titleInput.addTextChangedListener(watcher)
        binding.bodyInput.addTextChangedListener(watcher)

        setUpToolbar()
        setUpTags()

        // After a rotation, refill from what was typed so far (this also restores the formatting).
        viewModel.latestDraft?.let { populate(it.title, it.body, it.spans) }

        viewLifecycleOwner.lifecycleScope.launch {
            subjects = viewModel.loadSubjects()
            subjectLabels = listOf(getString(R.string.no_subject)) + subjects.map { it.name }
            binding.subjectInput.setAdapter(
                ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, subjectLabels)
            )
            binding.subjectInput.setOnItemClickListener { _, _, position, _ ->
                viewModel.setSubject(if (position == 0) null else subjects[position - 1].id)
                notifyEdited()
            }
            subjectsReady = true
            refreshSubjectText()
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.loaded.collect { note ->
                    if (note != null && !populated) populate(note.title, note.body, note.spans)
                    refreshSubjectText()
                }
            }
        }

        // A brand new note opens ready to type.
        if (savedInstanceState == null && (arguments?.getLong("noteId") ?: 0L) == 0L) {
            binding.bodyInput.requestFocus()
            binding.bodyInput.post {
                requireContext().getSystemService(InputMethodManager::class.java)
                    ?.showSoftInput(binding.bodyInput, InputMethodManager.SHOW_IMPLICIT)
            }
        }
    }
    private fun setUpTags() {
        binding.tagInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                addTagFromInput()
                true
            } else {
                false
            }
        }
        binding.tagInput.setOnItemClickListener { _, _, _, _ -> addTagFromInput() }
        binding.tagInput.doAfterTextChanged { text ->
            if (text?.endsWith(",") == true) addTagFromInput()
        }

        // Existing tags are suggested while typing.
        viewLifecycleOwner.lifecycleScope.launch {
            val existing = viewModel.loadAllTags()
            binding.tagInput.setAdapter(
                ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, existing)
            )
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.tags.collect { renderTags(it) }
            }
        }
    }

    private fun addTagFromInput() {
        val raw = binding.tagInput.text?.toString().orEmpty()
        binding.tagInput.setText("")
        if (viewModel.addTag(raw)) notifyEdited()
    }

    private fun renderTags(tags: List<String>) {
        binding.tagGroup.removeAllViews()
        tags.forEach { name ->
            val chip = layoutInflater.inflate(R.layout.chip_tag_entry, binding.tagGroup, false) as Chip
            chip.text = "#$name"
            chip.setOnCloseIconClickListener {
                viewModel.removeTag(name)
                notifyEdited()
            }
            binding.tagGroup.addView(chip)
        }
        binding.tagGroup.isVisible = tags.isNotEmpty()
    }

    private fun setUpToolbar() {
        binding.fmtUnderline.text = SpannableString("U").apply {
            setSpan(UnderlineSpan(), 0, 1, 0)
        }
        binding.fmtStrike.text = SpannableString("S").apply {
            setSpan(StrikethroughSpan(), 0, 1, 0)
        }

        binding.fmtBold.setOnClickListener { controller.toggle(RichKind.BOLD) }
        binding.fmtItalic.setOnClickListener { controller.toggle(RichKind.ITALIC) }
        binding.fmtUnderline.setOnClickListener { controller.toggle(RichKind.UNDERLINE) }
        binding.fmtStrike.setOnClickListener { controller.toggle(RichKind.STRIKE) }
        binding.fmtHeading.setOnClickListener { controller.toggleHeading() }
        binding.fmtBullet.setOnClickListener { controller.toggleBullet() }
        binding.fmtColor.setOnClickListener {
            ColorPicker.show(
                requireContext(), getString(R.string.note_color_title), ColorPicker.TEXT_COLORS
            ) { color -> controller.setValue(RichKind.COLOR, color) }
        }
        binding.fmtHighlight.setOnClickListener {
            ColorPicker.show(
                requireContext(), getString(R.string.note_highlight_title), ColorPicker.HIGHLIGHT_COLORS
            ) { color -> controller.setValue(RichKind.HIGHLIGHT, color) }
        }
        binding.fmtNumber.setOnClickListener { controller.toggleNumbered() }
        binding.fmtCode.setOnClickListener { controller.toggle(RichKind.CODE) }
    }

    /** Highlights the buttons that are switched on, like Word. */
    private fun refreshToolbar() {
        if (_binding == null) return
        val activeFill = MaterialColors.getColor(
            binding.root, com.google.android.material.R.attr.colorPrimaryContainer
        )
        fun mark(button: MaterialButton, on: Boolean) {
            button.backgroundTintList =
                ColorStateList.valueOf(if (on) activeFill else Color.TRANSPARENT)
        }
        mark(binding.fmtBold, controller.isActive(RichKind.BOLD))
        mark(binding.fmtItalic, controller.isActive(RichKind.ITALIC))
        mark(binding.fmtUnderline, controller.isActive(RichKind.UNDERLINE))
        mark(binding.fmtStrike, controller.isActive(RichKind.STRIKE))
        mark(binding.fmtCode, controller.isActive(RichKind.CODE))
        mark(binding.fmtHeading, controller.isActive(RichKind.HEADING))
        mark(binding.fmtColor, controller.isActive(RichKind.COLOR))
        mark(binding.fmtHighlight, controller.isActive(RichKind.HIGHLIGHT))
    }

    private fun populate(title: String, body: String, spans: String) {
        populated = true
        suppressEdits = true
        binding.titleInput.setText(title)
        controller.load(body, spans)
        suppressEdits = false
    }

    private fun notifyEdited() {
        if (_binding == null) return
        viewModel.onEdited(
            binding.titleInput.text?.toString().orEmpty(),
            controller.plainText(),
            controller.serialize()
        )
    }

    private fun refreshSubjectText() {
        if (_binding == null || !subjectsReady) return
        val index = subjects.indexOfFirst { it.id == viewModel.subjectId } + 1 // 0 = no subject
        binding.subjectInput.setText(subjectLabels[index], false)
    }

    /** Opens the card form; selected text in the note becomes the answer. */
    private fun makeFlashcard() {
        val body = binding.bodyInput
        val start = minOf(body.selectionStart, body.selectionEnd).coerceAtLeast(0)
        val end = maxOf(body.selectionStart, body.selectionEnd).coerceAtLeast(0)
        val selected = if (end > start) body.text?.subSequence(start, end)?.toString().orEmpty().trim() else ""
        FlashcardDialogs.showForm(
            context = requireContext(),
            inflater = layoutInflater,
            subjects = subjects,
            titleRes = R.string.card_add,
            initialFront = "",
            initialBack = selected,
            initialSubjectId = viewModel.subjectId
        ) { front, back, subjectId ->
            cardViewModel.add(front, back, subjectId)
            Snackbar.make(binding.root, R.string.card_added, Snackbar.LENGTH_SHORT).show()
        }
    }

    private fun confirmDelete() {
        Dialogs.showConfirmDelete(
            context = requireContext(),
            title = getString(R.string.note_delete),
            message = getString(R.string.note_delete_message)
        ) {
            viewModel.deleteCurrent()
            findNavController().navigateUp()
        }
    }

    override fun onPause() {
        super.onPause()
        if (_binding != null) {
            viewModel.flush(
                binding.titleInput.text?.toString().orEmpty(),
                controller.plainText(),
                controller.serialize()
            )
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}