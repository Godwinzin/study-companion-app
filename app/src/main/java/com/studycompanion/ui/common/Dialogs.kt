package com.studycompanion.ui.common

import android.content.Context
import android.view.LayoutInflater
import android.view.WindowManager
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.studycompanion.R
import com.studycompanion.databinding.DialogSubjectFormBinding
import com.studycompanion.databinding.DialogTextInputBinding

object Dialogs {

    fun showSubjectForm(
        context: Context,
        title: String,
        initialName: String,
        initialDescription: String,
        initialCode: String = "",
        initialCreditHours: Int = 0,
        onSave: (name: String, description: String, code: String, creditHours: Int) -> Unit
    ) {
        val binding = DialogSubjectFormBinding.inflate(LayoutInflater.from(context))
        binding.nameInput.setText(initialName)
        binding.descriptionInput.setText(initialDescription)
        binding.codeInput.setText(initialCode)
        if (initialCreditHours > 0) binding.hoursInput.setText(initialCreditHours.toString())

        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setView(binding.root)
            .setPositiveButton(R.string.save, null) // set below so we can validate first
            .setNegativeButton(R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            binding.nameInput.requestFocus()
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = binding.nameInput.text?.toString()?.trim().orEmpty()
                if (name.isEmpty()) {
                    binding.nameLayout.error = context.getString(R.string.name_required)
                } else {
                    onSave(
                        name,
                        binding.descriptionInput.text?.toString()?.trim().orEmpty(),
                        binding.codeInput.text?.toString()?.trim().orEmpty(),
                        binding.hoursInput.text?.toString()?.toIntOrNull() ?: 0
                    )
                    dialog.dismiss()
                }
            }
        }
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        dialog.show()
    }

    fun showTextInput(
        context: Context,
        title: String,
        hint: String,
        initialText: String,
        onSave: (String) -> Unit
    ) {
        val binding = DialogTextInputBinding.inflate(LayoutInflater.from(context))
        binding.textLayout.hint = hint
        binding.textInput.setText(initialText)

        val dialog = MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setView(binding.root)
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            binding.textInput.requestFocus()
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val text = binding.textInput.text?.toString()?.trim().orEmpty()
                if (text.isEmpty()) {
                    binding.textLayout.error = context.getString(R.string.title_required)
                } else {
                    onSave(text)
                    dialog.dismiss()
                }
            }
        }
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        dialog.show()
    }

    fun showConfirmDelete(
        context: Context,
        title: String,
        message: String,
        onConfirm: () -> Unit
    ) {
        MaterialAlertDialogBuilder(context)
            .setTitle(title)
            .setMessage(message)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ -> onConfirm() }
            .show()
    }
}