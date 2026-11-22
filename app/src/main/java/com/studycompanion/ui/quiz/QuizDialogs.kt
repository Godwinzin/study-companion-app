package com.studycompanion.ui.quiz

import android.content.Context
import android.view.LayoutInflater
import android.view.WindowManager
import android.widget.ArrayAdapter
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.studycompanion.R
import com.studycompanion.data.local.entities.QuizQuestionEntity
import com.studycompanion.data.local.entities.SubjectEntity
import com.studycompanion.databinding.DialogQuestionFormBinding
import com.studycompanion.databinding.DialogQuizFormBinding

/** The add/edit forms for a quiz and for a single question. */
object QuizDialogs {

    fun showQuizForm(
        context: Context,
        inflater: LayoutInflater,
        subjects: List<SubjectEntity>,
        titleRes: Int,
        initialTitle: String,
        initialSubjectId: Long?,
        onSave: (title: String, subjectId: Long?) -> Unit
    ) {
        val form = DialogQuizFormBinding.inflate(inflater)

        val labels = listOf(context.getString(R.string.no_subject)) + subjects.map { it.name }
        var selectedIndex = initialSubjectId
            ?.let { id -> subjects.indexOfFirst { it.id == id } + 1 } ?: 0
        form.subjectInput.setAdapter(
            ArrayAdapter(context, android.R.layout.simple_dropdown_item_1line, labels)
        )
        form.subjectInput.setText(labels[selectedIndex], false)
        form.subjectInput.setOnItemClickListener { _, _, position, _ -> selectedIndex = position }
        form.titleInput.setText(initialTitle)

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

    fun showQuestionForm(
        context: Context,
        inflater: LayoutInflater,
        titleRes: Int,
        existing: QuizQuestionEntity?,
        onSave: (question: String, options: List<String>, correctIndex: Int, explanation: String) -> Unit
    ) {
        val form = DialogQuestionFormBinding.inflate(inflater)
        val inputs = listOf(form.optionAInput, form.optionBInput, form.optionCInput, form.optionDInput)
        val chips = listOf(R.id.chipA, R.id.chipB, R.id.chipC, R.id.chipD)

        if (existing != null) {
            form.questionInput.setText(existing.question)
            existing.slots.forEachIndexed { i, text -> inputs[i].setText(text) }
            form.correctGroup.check(chips[existing.correctIndex])
            form.explanationInput.setText(existing.explanation)
        }

        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle(titleRes)
            .setView(form.root)
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            if (existing == null) form.questionInput.requestFocus()
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val question = form.questionInput.text?.toString()?.trim().orEmpty()
                val options = inputs.map { it.text?.toString()?.trim().orEmpty() }
                val correct = chips.indexOf(form.correctGroup.checkedChipId).coerceAtLeast(0)

                form.questionLayout.error =
                    if (question.isEmpty()) context.getString(R.string.quiz_question_required) else null
                form.optionALayout.error =
                    if (options[0].isEmpty()) context.getString(R.string.quiz_option_required) else null
                form.optionBLayout.error =
                    if (options[1].isEmpty()) context.getString(R.string.quiz_option_required) else null
                form.correctError.visibility =
                    if (options[correct].isEmpty()) android.view.View.VISIBLE else android.view.View.GONE

                if (question.isEmpty() || options[0].isEmpty() || options[1].isEmpty() || options[correct].isEmpty()) {
                    return@setOnClickListener
                }
                onSave(question, options, correct, form.explanationInput.text?.toString().orEmpty())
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
