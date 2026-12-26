package com.phamthang.base.presentation.template

import com.bumptech.glide.Glide
import com.phamthang.base.core.base.BaseAdapter
import com.phamthang.base.core.extension.visibleOrGone
import com.phamthang.base.databinding.ItemFilterBinding
import com.phamthang.base.domain.template.Template

data class TemplateItem(val template: Template, val isChosen: Boolean)

/** The row of templates under the preview. */
class TemplateAdapter(
    private val onClick: (Template) -> Unit
) : BaseAdapter<ItemFilterBinding, TemplateItem>(ItemFilterBinding::inflate) {

    override fun onBindData(binding: ItemFilterBinding, item: TemplateItem, position: Int) {
        Glide.with(binding.imgFilter).load(item.template.thumbnail).into(binding.imgFilter)
        binding.imgFilter.isSelected = item.isChosen
        binding.imgCheck.visibleOrGone(item.isChosen)
        binding.tvFilter.text = item.template.name
    }

    override fun onItemClickListener(item: TemplateItem) = onClick(item.template)

    override fun areItemsTheSame(oldItem: TemplateItem, newItem: TemplateItem) =
        oldItem.template.id == newItem.template.id

    override fun areContentsTheSame(oldItem: TemplateItem, newItem: TemplateItem) = oldItem == newItem
}
