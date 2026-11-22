package com.studycompanion.ui.dashboard

import android.content.Context
import androidx.core.graphics.ColorUtils
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.studycompanion.R
import com.studycompanion.databinding.ItemHomeCatBinding
import com.studycompanion.domain.models.AssessmentType
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/**
 * Shows the assessments as an endless loop: with two or more items the pager gets a large virtual
 * length and every position maps back onto a real item with a modulo.
 */
class HomeAssessmentAdapter(
    private val onClick: (HomeAssessment) -> Unit
) : RecyclerView.Adapter<HomeAssessmentAdapter.ViewHolder>() {

    class ViewHolder(val binding: ItemHomeCatBinding) : RecyclerView.ViewHolder(binding.root)

    /** How near an assessment is decides its countdown text, gradient and accent color. */
    private class Stage(
        val countdown: String,
        @DrawableRes val background: Int,
        @ColorRes val accent: Int
    )

    private var items: List<HomeAssessment> = emptyList()

    private val dueFormatter = DateTimeFormatter.ofPattern("EEE d MMM, h:mm a", Locale.getDefault())

    /** Number of real assessments. */
    val realCount: Int get() = items.size

    /** A starting position in the middle of the virtual list that lands on the first item. */
    fun startPosition(): Int = if (items.size > 1) items.size * (LOOP_FACTOR / 2) else 0

    /** The accent color of the card at [position], used to tint the active dot. */
    fun accentColorAt(context: Context, position: Int): Int {
        if (items.isEmpty()) return context.getColor(R.color.cat_far)
        return context.getColor(stageOf(context, items[position % items.size]).accent)
    }

    /** Returns true if the list actually changed. */
    fun submit(newItems: List<HomeAssessment>): Boolean {
        if (newItems == items) return false
        items = newItems
        notifyDataSetChanged()
        return true
    }

    /**
     * Re-binds the visible cards in place so countdowns and colors are current. A payload is used
     * so the cards are updated where they are instead of being thrown away and re-created, which
     * would disturb the pager's position.
     */
    fun refresh() {
        if (itemCount > 0) notifyItemRangeChanged(0, itemCount, REFRESH_PAYLOAD)
    }

    override fun getItemCount(): Int = if (items.size > 1) items.size * LOOP_FACTOR else items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemHomeCatBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    private fun stageOf(context: Context, item: HomeAssessment): Stage {
        val zone = ZoneId.systemDefault()
        val due = Instant.ofEpochMilli(item.dueAt).atZone(zone)
        val daysLeft = ChronoUnit.DAYS.between(LocalDate.now(zone), due.toLocalDate())
        return when {
            item.dueAt < System.currentTimeMillis() ->
                Stage(context.getString(R.string.countdown_overdue), R.drawable.bg_cat_urgent, R.color.cat_urgent)
            daysLeft == 0L ->
                Stage(context.getString(R.string.countdown_today), R.drawable.bg_cat_urgent, R.color.cat_urgent)
            daysLeft == 1L ->
                Stage(context.getString(R.string.countdown_tomorrow), R.drawable.bg_cat_urgent, R.color.cat_urgent)
            daysLeft <= 3L ->
                Stage(context.getString(R.string.countdown_days, daysLeft.toInt()), R.drawable.bg_cat_soon, R.color.cat_soon)
            daysLeft <= 7L ->
                Stage(context.getString(R.string.countdown_days, daysLeft.toInt()), R.drawable.bg_cat_mid, R.color.cat_mid)
            else ->
                Stage(context.getString(R.string.countdown_days, daysLeft.toInt()), R.drawable.bg_cat_far, R.color.cat_far)
        }
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position % items.size]
        val context = holder.itemView.context
        val due = Instant.ofEpochMilli(item.dueAt).atZone(ZoneId.systemDefault())
        val stage = stageOf(context, item)

        val typeLabel = context.getString(
            when (item.type) {
                AssessmentType.CAT -> R.string.type_cat
                AssessmentType.EXAM -> R.string.type_exam
                AssessmentType.ASSIGNMENT -> R.string.type_assignment
                AssessmentType.OTHER -> R.string.type_other
            }
        )

        with(holder.binding) {
            cardContent.setBackgroundResource(stage.background)
            typeText.text = typeLabel.uppercase(Locale.getDefault())
            // A white pill with the type in a darker shade of the card color, so it stands out.
            typeText.setTextColor(
                ColorUtils.blendARGB(context.getColor(stage.accent), android.graphics.Color.BLACK, 0.3f)
            )
            titleText.text = item.title
            metaText.text = item.subjectName.orEmpty()
            subjectRow.isVisible = item.subjectName != null
            countdownText.text = stage.countdown
            dueText.text = context.getString(R.string.due_label, due.format(dueFormatter))

            root.setOnClickListener { onClick(item) }
        }
    }

    private companion object {
        const val LOOP_FACTOR = 1000
        private const val REFRESH_PAYLOAD = "refresh"
    }
}
