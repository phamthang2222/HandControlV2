package com.phamthang.base.presentation.character

import com.phamthang.base.R
import com.phamthang.base.core.base.BaseAdapter
import com.phamthang.base.databinding.ItemCharacterCategoryBinding

/** [category] is null for the item that shows every category. */
data class CategoryItem(val category: String?, val isChosen: Boolean)

class CategoryAdapter(
    private val onClick: (String?) -> Unit
) : BaseAdapter<ItemCharacterCategoryBinding, CategoryItem>(ItemCharacterCategoryBinding::inflate) {

    override fun onBindData(binding: ItemCharacterCategoryBinding, item: CategoryItem, position: Int) {
        binding.tvCategory.text = item.category ?: context.getString(R.string.all)
        binding.tvCategory.isSelected = item.isChosen
    }

    override fun onItemClickListener(item: CategoryItem) = onClick(item.category)

    override fun areItemsTheSame(oldItem: CategoryItem, newItem: CategoryItem) =
        oldItem.category == newItem.category

    override fun areContentsTheSame(oldItem: CategoryItem, newItem: CategoryItem) = oldItem == newItem
}
