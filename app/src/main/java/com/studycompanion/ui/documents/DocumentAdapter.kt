package com.studycompanion.ui.documents

import android.content.res.ColorStateList
import android.text.format.Formatter
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.graphics.ColorUtils
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.studycompanion.R
import com.studycompanion.databinding.ItemDocumentBinding
import com.studycompanion.ui.common.SubjectColors
import java.text.DateFormat
import java.util.Date

class DocumentAdapter(
    private val onOpen: (DocumentItem) -> Unit,
    private val onMore: (DocumentItem) -> Unit
) : ListAdapter<DocumentItem, DocumentAdapter.ViewHolder>(Diff) {

    class ViewHolder(val binding: ItemDocumentBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemDocumentBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        val doc = item.doc
        val context = holder.itemView.context
        val subjectColor = SubjectColors.forId(doc.subjectId)

        with(holder.binding) {
            accentBar.setBackgroundColor(subjectColor)
            titleText.text = doc.title
            subjectText.text = item.subjectName ?: context.getString(R.string.no_subject)
            subjectText.setTextColor(subjectColor)

            val badgeColor = context.getColor(
                if (doc.isPdf) R.color.sc_error else R.color.sc_chip_indigo_text
            )
            typeBadge.text = if (doc.isPdf) "PDF" else "DOCX"
            typeBadge.setTextColor(badgeColor)
            typeBadge.backgroundTintList =
                ColorStateList.valueOf(ColorUtils.setAlphaComponent(badgeColor, 38))

            metaText.text = context.getString(
                R.string.doc_meta,
                Formatter.formatShortFileSize(context, doc.sizeBytes),
                DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(doc.createdAt))
            )

            root.setOnClickListener { onOpen(item) }
            moreButton.setOnClickListener { onMore(item) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<DocumentItem>() {
        override fun areItemsTheSame(a: DocumentItem, b: DocumentItem) = a.doc.id == b.doc.id
        override fun areContentsTheSame(a: DocumentItem, b: DocumentItem) = a == b
    }
}