package com.studycompanion.ui.learn

import android.content.res.ColorStateList
import androidx.core.graphics.ColorUtils
import com.studycompanion.R
import android.graphics.Paint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.studycompanion.data.local.entities.TopicEntity
import com.studycompanion.databinding.ItemTopicBinding
import com.studycompanion.domain.models.TopicStatus
import com.studycompanion.ui.common.accentRes
import com.studycompanion.ui.common.labelRes

class TopicAdapter(
    private val onTopicClick: (TopicEntity) -> Unit,
    private val onStatusClick: (TopicEntity) -> Unit
) : ListAdapter<TopicEntity, TopicAdapter.ViewHolder>(Diff) {

    class ViewHolder(val binding: ItemTopicBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemTopicBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val topic = getItem(position)
        val context = holder.itemView.context
        with(holder.binding) {
            titleText.text = topic.title
            val done = topic.status == TopicStatus.COMPLETED
            titleText.paintFlags = if (done) {
                titleText.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            } else {
                titleText.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            }
            titleText.alpha = if (done) 0.6f else 1f

            statusChip.setText(topic.status.labelRes())
            val accent = context.getColor(topic.status.accentRes())
            val soft = ColorStateList.valueOf(ColorUtils.setAlphaComponent(accent, 38))
            statusChip.backgroundTintList = soft
            statusChip.setTextColor(accent)

            statusIcon.setImageResource(
                when (topic.status) {
                    TopicStatus.NOT_STARTED -> R.drawable.ic_circle_outline
                    TopicStatus.IN_PROGRESS -> R.drawable.ic_clock_small
                    TopicStatus.COMPLETED -> R.drawable.ic_check
                }
            )
            statusIcon.imageTintList = ColorStateList.valueOf(accent)
            statusIcon.backgroundTintList = soft

            root.setOnClickListener { onTopicClick(topic) }
            statusChip.setOnClickListener { onStatusClick(topic) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<TopicEntity>() {
        override fun areItemsTheSame(a: TopicEntity, b: TopicEntity) = a.id == b.id
        override fun areContentsTheSame(a: TopicEntity, b: TopicEntity) = a == b
    }
}