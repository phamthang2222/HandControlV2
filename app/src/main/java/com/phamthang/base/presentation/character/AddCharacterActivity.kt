package com.phamthang.base.presentation.character

import android.widget.ImageView
import android.widget.Toast
import com.bumptech.glide.Glide
import com.phamthang.base.R
import com.phamthang.base.core.base.BaseActivity
import com.phamthang.base.core.extension.collectLifecycleFlow
import com.phamthang.base.core.extension.tap
import com.phamthang.base.databinding.ActivityAddCharacterBinding
import com.phamthang.base.domain.character.Finger
import com.phamthang.base.domain.character.FingerSlot
import com.phamthang.base.domain.character.Hand
import com.phamthang.base.presentation.camera.activity.CharacterCameraActivity
import dagger.hilt.android.AndroidEntryPoint

/** Puts a character on each finger of both hands. */
@AndroidEntryPoint
class AddCharacterActivity : BaseActivity<AddCharacterVM, ActivityAddCharacterBinding>() {

    private val categoryAdapter = CategoryAdapter { viewModel.onCategoryClick(it) }
    private val characterAdapter = CharacterAdapter { viewModel.onCharacterClick(it) }

    private val fingers: Map<FingerSlot, ImageView> by lazy {
        with(binding) {
            mapOf(
                FingerSlot(Hand.LEFT, Finger.LITTLE) to fingerLeftLittle,
                FingerSlot(Hand.LEFT, Finger.RING) to fingerLeftRing,
                FingerSlot(Hand.LEFT, Finger.MIDDLE) to fingerLeftMiddle,
                FingerSlot(Hand.LEFT, Finger.INDEX) to fingerLeftIndex,
                FingerSlot(Hand.LEFT, Finger.THUMB) to fingerLeftThumb,
                FingerSlot(Hand.RIGHT, Finger.THUMB) to fingerRightThumb,
                FingerSlot(Hand.RIGHT, Finger.INDEX) to fingerRightIndex,
                FingerSlot(Hand.RIGHT, Finger.MIDDLE) to fingerRightMiddle,
                FingerSlot(Hand.RIGHT, Finger.RING) to fingerRightRing,
                FingerSlot(Hand.RIGHT, Finger.LITTLE) to fingerRightLittle
            )
        }
    }

    override fun createViewModel(): Class<AddCharacterVM> = AddCharacterVM::class.java

    override fun inflateBinding(): ActivityAddCharacterBinding =
        ActivityAddCharacterBinding.inflate(layoutInflater)

    override fun initView() {
        binding.rvCategories.adapter = categoryAdapter
        binding.rvCharacters.adapter = characterAdapter
        fingers.forEach { (slot, view) -> view.tap { viewModel.onFingerClick(slot) } }
        binding.btnNext.tap {
            val cast = viewModel.uiState.value.placed
            startActivity(CharacterCameraActivity.newIntent(this, cast, R.drawable.img_add_character))
        }
    }

    override fun bindViewModel() {
        collectLifecycleFlow(viewModel.uiState, action = ::render)
    }

    private fun render(state: AddCharacterUiState) {
        if (state.hasFailed) Toast.makeText(this, R.string.load_failed, Toast.LENGTH_LONG).show()
        binding.btnNext.isEnabled = state.canContinue
        categoryAdapter.submitList(
            (listOf(null) + state.categories).map { CategoryItem(it, isChosen = it == state.category) }
        )
        val placed = state.placed.values.toSet()
        characterAdapter.submitList(
            state.shownCharacters.map { CharacterItem(it, isPlaced = it in placed) }
        )
        fingers.forEach { (slot, view) ->
            Glide.with(view)
                .load(state.placed[slot]?.image ?: R.drawable.ic_finger_empty)
                .into(view)
            val scale = if (slot == state.target) TARGET_SCALE else 1f
            view.animate().scaleX(scale).scaleY(scale)
        }
    }

    private companion object {
        /** The finger that gets the next character stands out a little. */
        const val TARGET_SCALE = 1.2f
    }
}
