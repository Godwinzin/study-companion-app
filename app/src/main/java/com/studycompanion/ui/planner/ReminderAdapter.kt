package com.studycompanion.ui.planner

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.studycompanion.R
import com.studycompanion.data.local.entities.ReminderEntity
import com.studycompanion.databinding.ItemReminderBinding
import com.studycompanion.domain.models.ReminderStatus
import com.studycompanion.domain.models.RepeatRule
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class ReminderAdapter(
    private val onClick: (ReminderEntity) -> Unit
) : ListAdapter<ReminderEntity, ReminderAdapter.ViewHolder>(Diff) {

    class ViewHolder(val binding: ItemReminderBinding) : RecyclerView.ViewHolder(binding.root)

    private val formatter = DateTimeFormatter.ofPattern("EEE d MMM, h:mm a", Locale.getDefault())

    private fun format(millis: Long): String =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(formatter)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemReminderBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val reminder = getItem(position)
        val context = holder.itemView.context

        val repeat = when (reminder.repeatRule) {
            RepeatRule.NONE -> context.getString(R.string.repeat_once)
            RepeatRule.DAILY -> context.getString(R.string.repeat_daily)
            RepeatRule.WEEKLY -> context.getString(R.string.repeat_weekly)
        }
        val status = when {
            reminder.snoozedUntil != null ->
                context.getString(R.string.reminder_snoozed_until, format(reminder.snoozedUntil))
            else -> context.getString(
                when (reminder.status) {
                    ReminderStatus.SCHEDULED -> R.string.reminder_status_scheduled
                    ReminderStatus.FIRED -> R.string.reminder_status_notified
                    ReminderStatus.COMPLETED -> R.string.reminder_status_done
                    ReminderStatus.SKIPPED -> R.string.reminder_status_skipped
                }
            )
        }

        with(holder.binding) {
            titleText.text = reminder.title
            timeText.text = format(reminder.triggerAt)
            detailText.text = "$repeat · $status"
            root.setOnClickListener { onClick(reminder) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<ReminderEntity>() {
        override fun areItemsTheSame(a: ReminderEntity, b: ReminderEntity) = a.id == b.id
        override fun areContentsTheSame(a: ReminderEntity, b: ReminderEntity) = a == b
    }
}