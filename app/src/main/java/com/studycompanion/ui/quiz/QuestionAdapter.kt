package com.studycompanion.ui.quiz

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.studycompanion.R
import com.studycompanion.data.local.entities.QuizQuestionEntity
import com.studycompanion.databinding.ItemQuestionBinding

class QuestionAdapter(
    private val onClick: (QuizQuestionEntity) -> Unit
) : ListAdapter<QuizQuestionEntity, QuestionAdapter.ViewHolder>(Diff) {

    class ViewHolder(val binding: ItemQuestionBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemQuestionBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val q = getItem(position)
        val context = holder.itemView.context
        with(holder.binding) {
            questionText.text = q.question
            answerText.text = context.getString(R.string.quiz_answer_line, "ABCD"[q.correctIndex], q.correctText)
            root.setOnClickListener { onClick(q) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<QuizQuestionEntity>() {
        override fun areItemsTheSame(a: QuizQuestionEntity, b: QuizQuestionEntity) = a.id == b.id
        override fun areContentsTheSame(a: QuizQuestionEntity, b: QuizQuestionEntity) = a == b
    }
}
