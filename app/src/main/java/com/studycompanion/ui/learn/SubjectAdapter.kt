package com.studycompanion.ui.learn

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.studycompanion.R
import com.studycompanion.data.local.entities.SubjectWithCounts
import com.studycompanion.databinding.ItemSubjectBinding

class SubjectAdapter(
    private val onClick: (SubjectWithCounts) -> Unit,
    private val onMenuClick: (SubjectWithCounts, View) -> Unit
) : ListAdapter<SubjectWithCounts, SubjectAdapter.ViewHolder>(Diff) {

    class ViewHolder(val binding: ItemSubjectBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemSubjectBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        val subject = item.subject
        val context = holder.itemView.context
        with(holder.binding) {
            codeChip.text = subject.code
            codeChip.isVisible = subject.code.isNotBlank()
            nameText.text = subject.name
            descriptionText.text = subject.description
            descriptionText.isVisible = subject.description.isNotBlank()

            progressBar.progress = item.progressPercent
            percentText.text = context.getString(R.string.book_percent_format, item.progressPercent)
            summaryText.text = if (item.totalTopics == 0) {
                context.getString(R.string.no_topics)
            } else {
                context.getString(R.string.topics_progress_format, item.completedTopics, item.totalTopics)
            }

            val hours = subject.creditHours
            creditIcon.isVisible = hours > 0
            creditText.text = if (hours > 0) {
                context.resources.getQuantityString(R.plurals.credit_hours_count, hours, hours)
            } else {
                ""
            }

            root.setOnClickListener { onClick(item) }
            menuButton.setOnClickListener { onMenuClick(item, menuButton) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<SubjectWithCounts>() {
        override fun areItemsTheSame(a: SubjectWithCounts, b: SubjectWithCounts) =
            a.subject.id == b.subject.id

        override fun areContentsTheSame(a: SubjectWithCounts, b: SubjectWithCounts) = a == b
    }
}
