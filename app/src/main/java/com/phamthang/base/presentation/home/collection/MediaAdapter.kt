package com.phamthang.base.presentation.home.collection

import androidx.core.view.isVisible
import com.bumptech.glide.Glide
import com.phamthang.base.core.base.BaseAdapter
import com.phamthang.base.databinding.ItemMediaBinding
import java.io.File

/** [isSelected] is null while nothing can be selected. */
data class MediaItem(val file: File, val isSelected: Boolean?)

class MediaAdapter(
    private val onClick: (File) -> Unit
) : BaseAdapter<ItemMediaBinding, MediaItem>(ItemMediaBinding::inflate) {

    override fun onBindData(binding: ItemMediaBinding, item: MediaItem, position: Int) {
        // For a video, this shows its first frame.
        Glide.with(binding.imgMedia).load(item.file).into(binding.imgMedia)
        binding.selectionShade.isVisible = item.isSelected != null
        binding.selectionShade.isSelected = item.isSelected == true
        binding.imgCheck.isVisible = item.isSelected != null
        binding.imgCheck.isSelected = item.isSelected == true
    }

    override fun onItemClickListener(item: MediaItem) = onClick(item.file)

    override fun areItemsTheSame(oldItem: MediaItem, newItem: MediaItem) = oldItem.file == newItem.file

    override fun areContentsTheSame(oldItem: MediaItem, newItem: MediaItem) = oldItem == newItem
}
