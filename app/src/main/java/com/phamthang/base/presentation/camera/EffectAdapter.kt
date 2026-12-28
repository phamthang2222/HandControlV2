package com.phamthang.base.presentation.camera

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.phamthang.base.core.extension.tap
import com.phamthang.base.databinding.ItemEffectBinding
import com.phamthang.base.domain.catalog.ControlEffect
import com.phamthang.base.presentation.feature.nameIn
import com.phamthang.base.presentation.feature.showPercent

/** @property percent how much of the effect is downloaded, or null if it is not being downloaded */
data class EffectItem(val effect: ControlEffect, val isChosen: Boolean, val percent: Int?)

/** The list of effects to choose from. */
class EffectAdapter(
    private val onClick: (ControlEffect) -> Unit
) : ListAdapter<EffectItem, EffectAdapter.EffectHolder>(ItemDiff) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        EffectHolder(ItemEffectBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: EffectHolder, position: Int) = holder.bind(getItem(position))

    inner class EffectHolder(private val binding: ItemEffectBinding) : RecyclerView.ViewHolder(binding.root) {

        fun bind(item: EffectItem) {
            binding.imgEffect.isSelected = item.isChosen
            Glide.with(binding.imgEffect).load(item.effect.details.thumbnail).into(binding.imgEffect)
            binding.tvEffect.text = item.effect.details.nameIn(binding.root.context)
            binding.tvPercent.showPercent(item.percent)
            binding.root.tap { onClick(item.effect) }
        }
    }

    private object ItemDiff : DiffUtil.ItemCallback<EffectItem>() {
        override fun areItemsTheSame(oldItem: EffectItem, newItem: EffectItem) = oldItem.effect.motion == newItem.effect.motion
        override fun areContentsTheSame(oldItem: EffectItem, newItem: EffectItem) = oldItem == newItem

        // Any payload will do: it keeps the item from blinking when only the choice changes.
        override fun getChangePayload(oldItem: EffectItem, newItem: EffectItem) = Unit
    }
}
