package com.studycompanion.ui.notifications

import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.studycompanion.R
import com.studycompanion.data.local.entities.AppNotificationEntity
import com.studycompanion.databinding.ItemNotificationBinding

class NotificationAdapter(
    private val onClick: (AppNotificationEntity) -> Unit
) : ListAdapter<AppNotificationEntity, NotificationAdapter.ViewHolder>(Diff) {

    class ViewHolder(val binding: ItemNotificationBinding) : RecyclerView.ViewHolder(binding.root)

    fun itemAt(position: Int): AppNotificationEntity = getItem(position)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemNotificationBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        val context = holder.itemView.context
        with(holder.binding) {
            titleText.text = item.title
            bodyText.text = item.body
            timeText.text = DateUtils.getRelativeTimeSpanString(
                item.createdAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS
            )
            iconView.setImageResource(if (item.kind == "focus") R.drawable.ic_focus else R.drawable.ic_planner)
            unreadDot.isVisible = !item.isRead
            // Unread items get a soft tint; read ones sit on the plain card.
            root.setCardBackgroundColor(
                context.getColor(if (item.isRead) R.color.sc_surface else R.color.sc_primary_container)
            )
            root.setOnClickListener { onClick(item) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<AppNotificationEntity>() {
        override fun areItemsTheSame(a: AppNotificationEntity, b: AppNotificationEntity) = a.id == b.id
        override fun areContentsTheSame(a: AppNotificationEntity, b: AppNotificationEntity) = a == b
    }
}
