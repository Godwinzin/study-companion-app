package com.studycompanion.ui.flashcards

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.studycompanion.databinding.ItemGeneratedCardBinding

class GeneratedCardAdapter(
    private val onEdit: (DraftCard) -> Unit,
    private val onDelete: (DraftCard) -> Unit
) : ListAdapter<DraftCard, GeneratedCardAdapter.ViewHolder>(Diff) {

    class ViewHolder(val binding: ItemGeneratedCardBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemGeneratedCardBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val card = getItem(position)
        with(holder.binding) {
            frontText.text = card.front
            backText.text = card.back
            root.setOnClickListener { onEdit(card) }
            deleteButton.setOnClickListener { onDelete(card) }
        }
    }

    private object Diff : DiffUtil.ItemCallback<DraftCard>() {
        override fun areItemsTheSame(a: DraftCard, b: DraftCard) = a.id == b.id
        override fun areContentsTheSame(a: DraftCard, b: DraftCard) = a == b
    }
}