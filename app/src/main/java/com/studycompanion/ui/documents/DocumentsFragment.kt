package com.studycompanion.ui.documents

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.studycompanion.R
import com.studycompanion.data.local.entities.DocumentEntity
import com.studycompanion.data.local.entities.SubjectEntity
import com.studycompanion.data.repository.PickResult
import com.studycompanion.databinding.FragmentDocumentsBinding
import com.studycompanion.ui.common.Dialogs
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch

/** The Documents tab: your PDF and Word files, filed by subject. */
@AndroidEntryPoint
class DocumentsFragment : Fragment(R.layout.fragment_documents) {

    private var _binding: FragmentDocumentsBinding? = null
    private val binding get() = _binding!!

    private val viewModel: DocumentsViewModel by viewModels()

    private var subjects: List<SubjectEntity> = emptyList()
    private var shownSubjects: List<SubjectEntity>? = null
    private var selectedSubjectId: Long? = null
    private var lastCount = -1

    /** Android's own file picker. Nothing is read until the user chooses a file. */
    private val pickDocument =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) onPicked(uri)
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        _binding = FragmentDocumentsBinding.bind(view)

        val adapter = DocumentAdapter(
            onOpen = { openDocument(it.doc) },
            onMore = { showOptions(it) }
        )
        binding.docsRecycler.adapter = adapter
        binding.addDocumentFab.setOnClickListener {
            pickDocument.launch(arrayOf(DocumentEntity.MIME_PDF, DocumentEntity.MIME_DOCX))
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect { state -> state?.let { bind(it, adapter) } } }
                launch {
                    viewModel.events.collect { event ->
                        when (event) {
                            DocumentEvent.Added -> showMessage(R.string.doc_added)
                            DocumentEvent.TooLarge -> showMessage(R.string.doc_error_too_large)
                            DocumentEvent.Failed -> showMessage(R.string.doc_error_failed)
                        }
                    }
                }
            }
        }
    }

    private fun bind(state: DocumentsUiState, adapter: DocumentAdapter) {
        subjects = state.subjects
        selectedSubjectId = state.selectedSubjectId
        renderSubjectFilter(state)

        val hasDocuments = state.totalAll > 0
        binding.filterLayout.isVisible = hasDocuments
        binding.emptyState.isVisible = !hasDocuments
        binding.docsRecycler.isVisible = state.items.isNotEmpty()
        binding.noMatchText.isVisible = hasDocuments && state.items.isEmpty()

        // A new document is added at the top; scroll up so it is fully visible.
        val grew = lastCount >= 0 && state.items.size > lastCount
        lastCount = state.items.size
        adapter.submitList(state.items) {
            if (grew && _binding != null) binding.docsRecycler.scrollToPosition(0)
        }
    }

    /** The first entry is "All subjects"; it is rebuilt only when the subjects change. */
    private fun renderSubjectFilter(state: DocumentsUiState) {
        val labels = listOf(getString(R.string.cards_all_subjects)) + state.subjects.map { it.name }
        if (shownSubjects != state.subjects) {
            shownSubjects = state.subjects
            binding.filterInput.setAdapter(
                ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, labels)
            )
            binding.filterInput.setOnItemClickListener { _, _, position, _ ->
                viewModel.selectSubject(if (position == 0) null else subjects[position - 1].id)
            }
        }
        val index = state.subjects.indexOfFirst { it.id == state.selectedSubjectId } + 1
        binding.filterInput.setText(labels[index], false)
    }

    /** Checks the chosen file first, so the user is never asked for a name for a file we cannot use. */
    private fun onPicked(uri: Uri) {
        viewLifecycleOwner.lifecycleScope.launch {
            when (val result = viewModel.inspect(uri)) {
                is PickResult.Ok -> showAddForm(uri, result)
                PickResult.Unsupported -> showMessage(R.string.doc_error_unsupported)
                PickResult.TooLarge -> showMessage(R.string.doc_error_too_large)
                PickResult.Unreadable -> showMessage(R.string.doc_error_failed)
            }
        }
    }

    private fun showAddForm(uri: Uri, info: PickResult.Ok) {
        viewLifecycleOwner.lifecycleScope.launch {
            val all = viewModel.loadSubjects()
            DocumentDialogs.showForm(
                context = requireContext(),
                inflater = layoutInflater,
                subjects = all,
                titleRes = R.string.doc_add_title,
                initialTitle = info.name.substringBeforeLast('.'),
                // A new document starts in the subject that is being filtered.
                initialSubjectId = selectedSubjectId
            ) { title, subjectId -> viewModel.add(uri, info, title, subjectId) }
        }
    }

    private fun showEditForm(doc: DocumentEntity) {
        viewLifecycleOwner.lifecycleScope.launch {
            val all = viewModel.loadSubjects()
            DocumentDialogs.showForm(
                context = requireContext(),
                inflater = layoutInflater,
                subjects = all,
                titleRes = R.string.doc_edit,
                initialTitle = doc.title,
                initialSubjectId = doc.subjectId
            ) { title, subjectId -> viewModel.update(doc, title, subjectId) }
        }
    }

    private fun openDocument(doc: DocumentEntity) {
        val uri = viewModel.uriFor(doc)
        if (uri == null) {
            showMessage(R.string.doc_error_missing)
            return
        }
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, doc.mimeType)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            showMessage(R.string.doc_error_no_app)
        }
    }

    private fun showOptions(item: DocumentItem) {
        val doc = item.doc
        val options = listOf<Pair<String, () -> Unit>>(
            getString(R.string.doc_open) to { openDocument(doc) },
            getString(R.string.doc_edit) to { showEditForm(doc) },
            getString(R.string.doc_delete) to {
                Dialogs.showConfirmDelete(
                    context = requireContext(),
                    title = getString(R.string.doc_delete),
                    message = getString(R.string.doc_delete_message)
                ) { viewModel.delete(doc) }
            }
        )
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(doc.title)
            .setItems(options.map { it.first }.toTypedArray()) { _, which -> options[which].second() }
            .show()
    }

    private fun showMessage(@StringRes message: Int) {
        if (_binding == null) return
        Snackbar.make(binding.root, message, Snackbar.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        binding.docsRecycler.adapter = null
        super.onDestroyView()
        shownSubjects = null
        lastCount = -1
        _binding = null
    }
}