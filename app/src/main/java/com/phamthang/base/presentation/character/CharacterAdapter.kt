package com.phamthang.base.presentation.character

import com.bumptech.glide.Glide
import com.phamthang.base.core.base.BaseAdapter
import com.phamthang.base.core.extension.visibleOrGone
import com.phamthang.base.databinding.ItemCharacterBinding
import com.phamthang.base.domain.character.FingerCharacter

data class CharacterItem(val character: FingerCharacter, val isPlaced: Boolean)

class CharacterAdapter(
    private val onClick: (FingerCharacter) -> Unit
) : BaseAdapter<ItemCharacterBinding, CharacterItem>(ItemCharacterBinding::inflate) {

    override fun onBindData(binding: ItemCharacterBinding, item: CharacterItem, position: Int) {
        Glide.with(binding.imgCharacter).load(item.character.image).into(binding.imgCharacter)
        binding.imgCharacter.isSelected = item.isPlaced
        binding.imgCheck.visibleOrGone(item.isPlaced)
    }

    override fun onItemClickListener(item: CharacterItem) = onClick(item.character)

    override fun areItemsTheSame(oldItem: CharacterItem, newItem: CharacterItem) =
        oldItem.character.id == newItem.character.id

    override fun areContentsTheSame(oldItem: CharacterItem, newItem: CharacterItem) = oldItem == newItem
}
