package com.studycompanion.ui.countdown

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.studycompanion.R
import com.studycompanion.data.local.entities.CountdownEntity
import com.studycompanion.databinding.ItemCountdownBinding
import com.studycompanion.ui.common.CountdownFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class CountdownAdapter(
    private val onClick: (CountdownEntity) -> Unit
) : ListAdapter<CountdownEntity, CountdownAdapter.ViewHolder>(Diff) {

    class ViewHolder(val binding: ItemCountdownBinding) : RecyclerView.ViewHolder(binding.root)

    private val dueFormatter = DateTimeFormatter.ofPattern("EEE d MMM yyyy, h:mm a", Locale.getDefault())

    /** Redraws only the ticking time on every visible item. */
    fun tick() {
        if (itemCount > 0) notifyItemRangeChanged(0, itemCount, TICK)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemCountdownBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int, payloads: MutableList<Any>) {
        if (payloads.isNotEmpty()) bindTime(holder, getItem(position)) else onBindViewHolder(holder, position)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        val context = holder.itemView.context
        with(holder.binding) {
            titleText.text = item.title
            noteText.text = item.note
            noteText.isVisible = item.note.isNotBlank()
            val due = Instant.ofEpochMilli(item.dueAt).atZone(ZoneId.systemDefault())
            dueText.text = context.getString(R.string.due_label, due.format(dueFormatter))
            root.setOnClickListener { onClick(item) }
        }
        bindTime(holder, item)
    }

    private fun bindTime(holder: ViewHolder, item: CountdownEntity) {
        val context = holder.itemView.context
        val live = CountdownFormat.live(context, item.dueAt)
        with(holder.binding) {
            if (live != null) {
                timeText.text = live
                timeText.setTextColor(context.getColor(R.color.sc_primary))
                accentBar.setBackgroundColor(context.getColor(R.color.sc_primary))
            } else {
                timeText.text = context.getString(R.string.countdown_time_up)
                timeText.setTextColor(context.getColor(R.color.sc_error))
                accentBar.setBackgroundColor(context.getColor(R.color.sc_error))
            }
        }
    }

    private object Diff : DiffUtil.ItemCallback<CountdownEntity>() {
        override fun areItemsTheSame(a: CountdownEntity, b: CountdownEntity) = a.id == b.id
        override fun areContentsTheSame(a: CountdownEntity, b: CountdownEntity) = a == b
    }

    private companion object {
        const val TICK = "tick"
    }
}
