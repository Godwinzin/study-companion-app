package com.studycompanion.ui.flashcards

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.graphics.ColorUtils
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.studycompanion.R
import com.studycompanion.databinding.ItemFlashcardBinding
import com.studycompanion.ui.common.SubjectColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

class FlashcardAdapter(
    private val onClick: (FlashcardItem) -> Unit
) : ListAdapter<FlashcardItem, FlashcardAdapter.ViewHolder>(Diff) {

    class ViewHolder(val binding: ItemFlashcardBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemFlashcardBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        val card = item.card
        val context = holder.itemView.context
        val zone = ZoneId.systemDefault()

        // New, due today, or due in some days.
        val daysUntilDue = ChronoUnit.DAYS.between(
            LocalDate.now(zone),
            Instant.ofEpochMilli(card.dueAt).atZone(zone).toLocalDate()
        ).toInt()
        val (statusText, statusColor) = when {
            card.isNew -> context.getString(R.string.card_status_new) to Color.parseColor("#4F46E5")
            daysUntilDue <= 0 -> context.getString(R.string.card_status_due) to context.getColor(R.color.sc_error)
            else -> context.resources.getQuantityString(R.plurals.card_due_in_days, daysUntilDue, daysUntilDue) to
                Color.parseColor("#64748B")
        }

        with(holder.binding) {
            frontText.text = card.front
            backText.text = card.back
            statusChip.text = statusText
            statusChip.setTextColor(statusColor)
            statusChip.backgroundTintList =
                ColorStateList.valueOf(ColorUtils.setAlphaComponent(statusColor, 38))

            val color = SubjectColors.forId(card.subjectId)
            accentBar.setBackgroundColor(color)
            subjectText.text = item.subjectName ?: context.getString(R.string.no_subject)
            subjectText.setTextColor(color)

            root.setOnClickListener { onClick(item) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<FlashcardItem>() {
        override fun areItemsTheSame(a: FlashcardItem, b: FlashcardItem) = a.card.id == b.card.id
        override fun areContentsTheSame(a: FlashcardItem, b: FlashcardItem) = a == b
    }
}
