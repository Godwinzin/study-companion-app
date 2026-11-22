package com.studycompanion.ui.quiz

import android.content.res.ColorStateList
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.graphics.ColorUtils
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.studycompanion.R
import com.studycompanion.databinding.ItemQuizBinding
import com.studycompanion.ui.common.SubjectColors

class QuizAdapter(
    private val onOpen: (QuizItem) -> Unit,
    private val onMore: (QuizItem) -> Unit
) : ListAdapter<QuizItem, QuizAdapter.ViewHolder>(Diff) {

    class ViewHolder(val binding: ItemQuizBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemQuizBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        val context = holder.itemView.context
        val subjectColor = SubjectColors.forId(item.quiz.subjectId)

        with(holder.binding) {
            accentBar.setBackgroundColor(subjectColor)
            titleText.text = item.quiz.title
            subjectText.text = item.subjectName ?: context.getString(R.string.no_subject)
            subjectText.setTextColor(subjectColor)
            countText.text = context.resources.getQuantityString(
                R.plurals.quiz_question_count, item.questionCount, item.questionCount
            )

            val percent = item.lastPercent
            scoreChip.isVisible = percent != null
            if (percent != null) {
                val color = when {
                    percent >= 70 -> context.getColor(R.color.sc_chip_green_text)
                    percent >= 40 -> context.getColor(R.color.sc_chip_amber_text)
                    else -> context.getColor(R.color.sc_error)
                }
                scoreChip.text = context.getString(R.string.quiz_last_score, percent)
                scoreChip.backgroundTintList = ColorStateList.valueOf(ColorUtils.setAlphaComponent(color, 38))
                scoreChip.setTextColor(color)
            }

            root.setOnClickListener { onOpen(item) }
            moreButton.setOnClickListener { onMore(item) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<QuizItem>() {
        override fun areItemsTheSame(a: QuizItem, b: QuizItem) = a.quiz.id == b.quiz.id
        override fun areContentsTheSame(a: QuizItem, b: QuizItem) = a == b
    }
}
