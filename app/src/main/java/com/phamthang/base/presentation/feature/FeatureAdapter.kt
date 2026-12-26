package com.phamthang.base.presentation.feature

import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.view.updateLayoutParams
import com.bumptech.glide.Glide
import com.phamthang.base.core.base.BaseAdapter
import com.phamthang.base.databinding.ItemFeatureBinding

/** One card of a list screen. [image] is a drawable resource or the address of a picture. */
data class FeatureItem(val id: String, val name: String, val image: Any)

/** The cards of a list screen. [ratio] is the width and height of a picture, such as "156:120". */
class FeatureAdapter(
    private val ratio: String,
    private val onClick: (FeatureItem) -> Unit
) : BaseAdapter<ItemFeatureBinding, FeatureItem>(ItemFeatureBinding::inflate) {

    override fun onBindData(binding: ItemFeatureBinding, item: FeatureItem, position: Int) {
        binding.imgItem.updateLayoutParams<ConstraintLayout.LayoutParams> { dimensionRatio = ratio }
        Glide.with(binding.imgItem).load(item.image).into(binding.imgItem)
        binding.tvItem.text = item.name
    }

    override fun onItemClickListener(item: FeatureItem) = onClick(item)

    override fun areItemsTheSame(oldItem: FeatureItem, newItem: FeatureItem) = oldItem.id == newItem.id

    override fun areContentsTheSame(oldItem: FeatureItem, newItem: FeatureItem) = oldItem == newItem
}
