package com.studycompanion.ui.planner

import android.content.res.ColorStateList
import android.graphics.Paint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.studycompanion.R
import com.studycompanion.data.local.entities.SessionWithSubject
import com.studycompanion.databinding.ItemSessionBinding
import com.studycompanion.databinding.ItemSessionHeaderBinding
import com.studycompanion.domain.models.SessionStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class SessionAdapter(
    private val onClick: (SessionWithSubject) -> Unit
) : ListAdapter<SessionListItem, RecyclerView.ViewHolder>(Diff) {

    private class HeaderHolder(val binding: ItemSessionHeaderBinding) :
        RecyclerView.ViewHolder(binding.root)

    private class RowHolder(val binding: ItemSessionBinding) :
        RecyclerView.ViewHolder(binding.root)

    private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
    private val dayFormatter = DateTimeFormatter.ofPattern("EEEE, d MMM", Locale.getDefault())

    override fun getItemViewType(position: Int): Int = when (getItem(position)) {
        is SessionListItem.Header -> TYPE_HEADER
        is SessionListItem.Row -> TYPE_ROW
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_HEADER) {
            HeaderHolder(ItemSessionHeaderBinding.inflate(inflater, parent, false))
        } else {
            RowHolder(ItemSessionBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is SessionListItem.Header -> bindHeader(holder as HeaderHolder, item)
            is SessionListItem.Row -> bindRow(holder as RowHolder, item)
        }
    }

    private fun bindHeader(holder: HeaderHolder, item: SessionListItem.Header) {
        val context = holder.itemView.context
        val today = LocalDate.now()
        holder.binding.headerText.text = when (item.date) {
            today -> context.getString(R.string.day_today)
            today.plusDays(1) -> context.getString(R.string.day_tomorrow)
            else -> item.date.format(dayFormatter)
        }
    }

    private fun bindRow(holder: RowHolder, item: SessionListItem.Row) {
        val context = holder.itemView.context
        val data = item.data
        val session = data.session
        val zone = ZoneId.systemDefault()
        val start = Instant.ofEpochMilli(session.startAt).atZone(zone)
        val end = Instant.ofEpochMilli(session.endAt).atZone(zone)
        val overdue = session.status == SessionStatus.PLANNED && session.endAt < System.currentTimeMillis()

        val (statusRes, colorRes) = when {
            session.status == SessionStatus.COMPLETED -> R.string.session_status_completed to R.color.accent_flashcards
            session.status == SessionStatus.MISSED -> R.string.session_status_missed to R.color.sc_error
            overdue -> R.string.session_status_overdue to R.color.accent_reminders
            else -> R.string.session_status_planned to R.color.accent_planner
        }

        with(holder.binding) {
            titleText.text = session.title
            titleText.paintFlags = if (session.status == SessionStatus.COMPLETED) {
                titleText.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            } else {
                titleText.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            }
            subjectText.isVisible = data.subjectName != null
            subjectText.text = data.subjectName
            timeText.text = context.getString(
                R.string.session_time_range,
                start.format(timeFormatter), end.format(timeFormatter), session.durationMinutes
            )
            statusChip.setText(statusRes)
            statusChip.chipStrokeColor = ColorStateList.valueOf(context.getColor(colorRes))
            root.setOnClickListener { onClick(data) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<SessionListItem>() {
        override fun areItemsTheSame(a: SessionListItem, b: SessionListItem): Boolean = when {
            a is SessionListItem.Header && b is SessionListItem.Header -> a.date == b.date
            a is SessionListItem.Row && b is SessionListItem.Row -> a.data.session.id == b.data.session.id
            else -> false
        }

        override fun areContentsTheSame(a: SessionListItem, b: SessionListItem) = a == b
    }

    private companion object {
        const val TYPE_HEADER = 0
        const val TYPE_ROW = 1
    }
}