package com.phamthang.base.presentation.camera

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.phamthang.base.core.extension.tap
import com.phamthang.base.databinding.ItemEffectBinding
import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.presentation.effect.image
import com.phamthang.base.presentation.effect.title

data class EffectItem(val effect: Effect, val isChosen: Boolean)

/** The list of effects to choose from. */
class EffectAdapter(
    private val onClick: (Effect) -> Unit
) : ListAdapter<EffectItem, EffectAdapter.EffectHolder>(ItemDiff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        EffectHolder(ItemEffectBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: EffectHolder, position: Int) = holder.bind(getItem(position))

    inner class EffectHolder(private val binding: ItemEffectBinding) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: EffectItem) {
            binding.imgEffect.isSelected = item.isChosen
            binding.imgEffect.setImageResource(item.effect.image)
            binding.tvEffect.setText(item.effect.title)
            binding.root.tap { onClick(item.effect) }
        }
    }

    private object ItemDiff : DiffUtil.ItemCallback<EffectItem>() {
        override fun areItemsTheSame(oldItem: EffectItem, newItem: EffectItem) = oldItem.effect == newItem.effect
        override fun areContentsTheSame(oldItem: EffectItem, newItem: EffectItem) = oldItem == newItem

        // Any payload will do: it keeps the item from blinking when only the choice changes.
        override fun getChangePayload(oldItem: EffectItem, newItem: EffectItem) = Unit
    }
}
