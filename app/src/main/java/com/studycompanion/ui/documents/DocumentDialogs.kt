package com.studycompanion.ui.documents

import android.content.Context
import android.view.LayoutInflater
import android.view.WindowManager
import android.widget.ArrayAdapter
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.studycompanion.R
import com.studycompanion.data.local.entities.SubjectEntity
import com.studycompanion.databinding.DialogDocumentFormBinding
import com.studycompanion.ui.common.hideKeyboard

/** The name and subject form, used when adding a document and when editing one. */
object DocumentDialogs {

    fun showForm(
        context: Context,
        inflater: LayoutInflater,
        subjects: List<SubjectEntity>,
        titleRes: Int,
        initialTitle: String,
        initialSubjectId: Long?,
        onSave: (title: String, subjectId: Long?) -> Unit
    ) {
        val form = DialogDocumentFormBinding.inflate(inflater)

        // The first entry means "no subject"; filing a document is optional.
        val labels = listOf(context.getString(R.string.no_subject)) + subjects.map { it.name }
        var selectedIndex = initialSubjectId
            ?.let { id -> subjects.indexOfFirst { it.id == id } + 1 } ?: 0
        form.subjectInput.setAdapter(
            ArrayAdapter(context, android.R.layout.simple_dropdown_item_1line, labels)
        )
        form.subjectInput.setText(labels[selectedIndex], false)
        form.subjectInput.setOnItemClickListener { _, _, position, _ ->
            selectedIndex = position
            form.subjectInput.hideKeyboard()
        }
        form.subjectInput.setOnClickListener { it.hideKeyboard() }
        form.subjectInput.setOnFocusChangeListener { view, hasFocus ->
            if (hasFocus) view.hideKeyboard()
        }
        form.titleInput.setText(initialTitle)
        form.titleInput.setSelection(form.titleInput.text?.length ?: 0)

        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle(titleRes)
            .setView(form.root)
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            form.titleInput.requestFocus()
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val title = form.titleInput.text?.toString()?.trim().orEmpty()
                if (title.isEmpty()) {
                    form.titleLayout.error = context.getString(R.string.title_required)
                    return@setOnClickListener
                }
                onSave(title, if (selectedIndex == 0) null else subjects[selectedIndex - 1].id)
                dialog.dismiss()
            }
        }
        dialog.window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                    WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
        )
        dialog.show()
    }
}