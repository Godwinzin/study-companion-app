package com.studycompanion.ui.flashcards

import android.content.Context
import android.view.LayoutInflater
import android.view.WindowManager
import android.view.View
import android.widget.ArrayAdapter
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.studycompanion.R
import com.studycompanion.data.local.entities.SubjectEntity
import com.studycompanion.databinding.DialogFlashcardFormBinding


/** The add/edit form for one flashcard, shared by the Cards tab and the note editor. */
object FlashcardDialogs {

    fun showForm(
        context: Context,
        inflater: LayoutInflater,
        subjects: List<SubjectEntity>,
        titleRes: Int,
        initialFront: String,
        initialBack: String,
        initialSubjectId: Long?,
        onSave: (front: String, back: String, subjectId: Long?) -> Unit
    ) {
        val form = DialogFlashcardFormBinding.inflate(inflater)

        // First entry means "no subject".
        val labels = listOf(context.getString(R.string.no_subject)) + subjects.map { it.name }
        var selectedIndex = initialSubjectId
            ?.let { id -> subjects.indexOfFirst { it.id == id } + 1 } ?: 0
        form.subjectInput.setAdapter(
            ArrayAdapter(context, android.R.layout.simple_dropdown_item_1line, labels)
        )
        form.subjectInput.setText(labels[selectedIndex], false)
        form.subjectInput.setOnItemClickListener { _, _, position, _ -> selectedIndex = position }

        form.frontInput.setText(initialFront)
        form.backInput.setText(initialBack)

        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle(titleRes)
            .setView(form.root)
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            // Selected text coming from a note goes on the back, so the question is typed first.
            (if (initialFront.isBlank()) form.frontInput else form.backInput).requestFocus()
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val front = form.frontInput.text?.toString()?.trim().orEmpty()
                val back = form.backInput.text?.toString()?.trim().orEmpty()
                form.frontLayout.error = if (front.isEmpty()) context.getString(R.string.card_front_required) else null
                form.backLayout.error = if (back.isEmpty()) context.getString(R.string.card_back_required) else null
                if (front.isEmpty() || back.isEmpty()) return@setOnClickListener

                onSave(front, back, if (selectedIndex == 0) null else subjects[selectedIndex - 1].id)
                dialog.dismiss()
            }
        }
        // Resize for the keyboard so the form scrolls instead of being covered by it.
        dialog.window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE
        )
        dialog.show()
    }

    /** Edits a generated card before it is saved. No subject here; it is chosen on the generate screen. */
    fun showDraftForm(
        context: Context,
        inflater: LayoutInflater,
        initialFront: String,
        initialBack: String,
        onSave: (front: String, back: String) -> Unit
    ) {
        val form = DialogFlashcardFormBinding.inflate(inflater)
        form.subjectLayout.visibility = View.GONE
        form.frontInput.setText(initialFront)
        form.backInput.setText(initialBack)

        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle(R.string.card_edit)
            .setView(form.root)
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val front = form.frontInput.text?.toString()?.trim().orEmpty()
                val back = form.backInput.text?.toString()?.trim().orEmpty()
                form.frontLayout.error = if (front.isEmpty()) context.getString(R.string.card_front_required) else null
                form.backLayout.error = if (back.isEmpty()) context.getString(R.string.card_back_required) else null
                if (front.isEmpty() || back.isEmpty()) return@setOnClickListener
                onSave(front, back)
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
