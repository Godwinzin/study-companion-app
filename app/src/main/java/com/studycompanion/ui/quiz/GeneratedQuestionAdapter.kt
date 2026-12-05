package com.studycompanion.ui.quiz

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.studycompanion.R
import com.studycompanion.databinding.ItemGeneratedQuestionBinding

class GeneratedQuestionAdapter(
    private val onEdit: (DraftQuestion) -> Unit,
    private val onDelete: (DraftQuestion) -> Unit
) : ListAdapter<DraftQuestion, GeneratedQuestionAdapter.ViewHolder>(Diff) {

    class ViewHolder(val binding: ItemGeneratedQuestionBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemGeneratedQuestionBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val q = getItem(position)
        val context = holder.itemView.context
        with(holder.binding) {
            questionText.text = q.question
            optionsText.text = q.options
                .mapIndexedNotNull { i, text ->
                    if (text.isBlank()) null else context.getString(R.string.quiz_option_line, "ABCD"[i], text)
                }
                .joinToString("\n")
            answerText.text = context.getString(
                R.string.quiz_answer_line, "ABCD"[q.correctIndex], q.options[q.correctIndex]
            )
            explanationText.text = q.explanation
            explanationText.isVisible = q.explanation.isNotBlank()
            root.setOnClickListener { onEdit(q) }
            deleteButton.setOnClickListener { onDelete(q) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<DraftQuestion>() {
        override fun areItemsTheSame(a: DraftQuestion, b: DraftQuestion) = a.id == b.id
        override fun areContentsTheSame(a: DraftQuestion, b: DraftQuestion) = a == b
    }
}