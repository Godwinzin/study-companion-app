package com.studycompanion.ui.planner

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.graphics.ColorUtils
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.studycompanion.R
import com.studycompanion.data.local.entities.AssessmentWithSubject
import com.studycompanion.databinding.ItemAssessmentBinding
import com.studycompanion.domain.models.AssessmentType
import com.studycompanion.ui.common.CountdownFormat
import com.studycompanion.ui.common.SubjectColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

class AssessmentAdapter(
    private val onClick: (AssessmentWithSubject) -> Unit,
    private val onDone: (AssessmentWithSubject) -> Unit
) : ListAdapter<AssessmentWithSubject, AssessmentAdapter.ViewHolder>(Diff) {

    class ViewHolder(val binding: ItemAssessmentBinding) : RecyclerView.ViewHolder(binding.root) {
        var baseColor: ColorStateList? = null
        var baseStroke: Int = 0
        var baseStrokeColor: ColorStateList? = null
    }

    private var highlightedId: Long? = null

    /** Highlights one item; pass null to clear it. */
    fun setHighlight(id: Long?) {
        val old = highlightedId
        highlightedId = id
        currentList.forEachIndexed { index, item ->
            if (item.assessment.id == old || item.assessment.id == id) notifyItemChanged(index)
        }
    }

    /** Redraws only the live countdown line on items that have one. */
    fun tick() {
        if (itemCount > 0) notifyItemRangeChanged(0, itemCount, TICK)
    }

    private fun bindLive(holder: ViewHolder, item: AssessmentWithSubject) {
        val assessment = item.assessment
        val context = holder.itemView.context
        val live = if (assessment.showCountdown) CountdownFormat.live(context, assessment.dueAt) else null
        holder.binding.liveCountdown.visibility = if (live != null) View.VISIBLE else View.GONE
        if (live != null) holder.binding.liveCountdown.text = live
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int, payloads: MutableList<Any>) {
        if (payloads.isNotEmpty()) bindLive(holder, getItem(position)) else onBindViewHolder(holder, position)
    }

    private val dueFormatter = DateTimeFormatter.ofPattern("EEE d MMM yyyy, h:mm a", Locale.getDefault())

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemAssessmentBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    /** Tints a white pill background with a soft version of [color] and uses [color] for its text. */
    private fun android.widget.TextView.pill(color: Int) {
        backgroundTintList = ColorStateList.valueOf(ColorUtils.setAlphaComponent(color, 38))
        setTextColor(color)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        val assessment = item.assessment
        val context = holder.itemView.context
        val zone = ZoneId.systemDefault()
        val due = Instant.ofEpochMilli(assessment.dueAt).atZone(zone)

        val typeLabel = context.getString(
            when (assessment.type) {
                AssessmentType.CAT -> R.string.type_cat
                AssessmentType.EXAM -> R.string.type_exam
                AssessmentType.ASSIGNMENT -> R.string.type_assignment
                AssessmentType.OTHER -> R.string.type_other
            }
        )
        val typeColor = when (assessment.type) {
            AssessmentType.CAT -> Color.parseColor("#0F9F6E")
            AssessmentType.EXAM -> Color.parseColor("#4F46E5")
            AssessmentType.ASSIGNMENT -> Color.parseColor("#7C3AED")
            AssessmentType.OTHER -> Color.parseColor("#64748B")
        }

        // Urgency grows as the date gets closer.
        val daysLeft = ChronoUnit.DAYS.between(LocalDate.now(zone), due.toLocalDate())
        val overdue = assessment.dueAt < System.currentTimeMillis()
        val red = context.getColor(R.color.sc_error)
        val amber = Color.parseColor("#D97706")
        val indigo = Color.parseColor("#4F46E5")
        val gray = Color.parseColor("#64748B")
        val (countdownText, countdownColor) = when {
            overdue -> context.getString(R.string.countdown_overdue) to red
            daysLeft == 0L -> context.getString(R.string.countdown_today) to red
            daysLeft == 1L -> context.getString(R.string.countdown_tomorrow) to red
            daysLeft <= 3L -> context.getString(R.string.countdown_days, daysLeft.toInt()) to amber
            daysLeft <= 14L -> context.getString(R.string.countdown_days, daysLeft.toInt()) to indigo
            else -> context.getString(R.string.countdown_days, daysLeft.toInt()) to gray
        }

        // Cards are reused while scrolling, so remember the normal look and restore it each time.
        val card = holder.binding.root
        if (holder.baseColor == null) {
            holder.baseColor = card.cardBackgroundColor
            holder.baseStroke = card.strokeWidth
            holder.baseStrokeColor = card.strokeColorStateList
        }
        if (assessment.id == highlightedId) {
            card.setCardBackgroundColor(context.getColor(R.color.sc_tint_amber))
            card.strokeWidth = (2 * context.resources.displayMetrics.density).toInt()
            card.setStrokeColor(ColorStateList.valueOf(amber))
        } else {
            card.setCardBackgroundColor(holder.baseColor)
            card.strokeWidth = holder.baseStroke
            holder.baseStrokeColor?.let { card.setStrokeColor(it) }
        }

        with(holder.binding) {
            titleText.text = assessment.title
            countdownChip.text = countdownText
            countdownChip.pill(countdownColor)
            typeChip.text = typeLabel
            typeChip.pill(typeColor)

            subjectText.text = item.subjectName ?: context.getString(R.string.no_subject)
            subjectText.setTextColor(SubjectColors.forId(assessment.subjectId))
            dueText.text = context.getString(R.string.due_label, due.format(dueFormatter))

            // A coloured edge only for the ones that need attention soon.
            if (overdue || daysLeft <= 3L) {
                accentBar.visibility = View.VISIBLE
                accentBar.setBackgroundColor(countdownColor)
            } else {
                accentBar.visibility = View.INVISIBLE
            }

            doneButton.setOnClickListener { onDone(item) }
            liveCountdown.pill(countdownColor)
            bindLive(holder, item)
            root.setOnClickListener { onClick(item) }
        }
    }

    private companion object {
        const val TICK = "tick"
    }

    private object Diff : DiffUtil.ItemCallback<AssessmentWithSubject>() {
        override fun areItemsTheSame(a: AssessmentWithSubject, b: AssessmentWithSubject) =
            a.assessment.id == b.assessment.id

        override fun areContentsTheSame(a: AssessmentWithSubject, b: AssessmentWithSubject) = a == b
    }
}
