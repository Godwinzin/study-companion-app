package com.studycompanion.ui.notes

import android.text.format.DateUtils
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.studycompanion.R
import com.studycompanion.databinding.ItemNoteBinding
import com.studycompanion.ui.common.SubjectColors

class NoteAdapter(
    private val onClick: (NoteItem) -> Unit,
    private val onPinToggle: (NoteItem) -> Unit,
    private val onMenu: (NoteItem) -> Unit
) : ListAdapter<NoteItem, NoteAdapter.ViewHolder>(Diff) {

    class ViewHolder(val binding: ItemNoteBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemNoteBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        val note = item.note.note
        val context = holder.itemView.context

        val age = System.currentTimeMillis() - note.updatedAt
        val updated = if (age < DateUtils.MINUTE_IN_MILLIS) {
            context.getString(R.string.note_just_now)
        } else {
            DateUtils.getRelativeTimeSpanString(
                note.updatedAt, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS
            ).toString()
        }
        val color = SubjectColors.forId(note.subjectId)

        with(holder.binding) {
            accentBar.setBackgroundColor(color)
            titleText.text = note.title.ifBlank { context.getString(R.string.note_untitled) }
            val preview = note.body.toPlainPreview()
            previewText.text = preview
            previewText.isVisible = preview.isNotEmpty()
            tagsText.text = item.tags.joinToString("  ") { "#$it" }
            tagsText.isVisible = item.tags.isNotEmpty()

            subjectText.text = item.note.subjectName ?: context.getString(R.string.note_no_subject)
            subjectText.setTextColor(color)
            timeText.text = updated

            if (note.isPinned) {
                pinButton.setImageResource(R.drawable.ic_star)
                pinButton.setColorFilter(context.getColor(R.color.sc_chip_amber_text))
                pinButton.contentDescription = context.getString(R.string.note_unpin)
            } else {
                pinButton.setImageResource(R.drawable.ic_star_outline)
                pinButton.setColorFilter(context.getColor(R.color.sc_star_off))
                pinButton.contentDescription = context.getString(R.string.note_pin)
            }

            pinButton.setOnClickListener { onPinToggle(item) }
            menuButton.setOnClickListener { onMenu(item) }
            root.setOnClickListener { onClick(item) }
            root.setOnLongClickListener {
                onMenu(item)
                true
            }
        }
    }

    private object Diff : DiffUtil.ItemCallback<NoteItem>() {
        override fun areItemsTheSame(a: NoteItem, b: NoteItem) = a.note.note.id == b.note.note.id
        override fun areContentsTheSame(a: NoteItem, b: NoteItem) = a == b
    }
}

private fun String.toPlainPreview(): String = lineSequence()
    .map { it.trim() }
    .filter { it.isNotBlank() }
    .take(3)
    .joinToString("\n")
