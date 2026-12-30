package com.phamthang.base.presentation.character

import com.phamthang.base.R
import com.phamthang.base.core.base.BaseActivity
import com.phamthang.base.core.extension.collectLifecycleFlow
import com.phamthang.base.databinding.ActivityFeatureListBinding
import com.phamthang.base.domain.character.CharacterSet
import com.phamthang.base.presentation.camera.CharacterCameraActivity
import com.phamthang.base.presentation.feature.FeatureAdapter
import com.phamthang.base.presentation.feature.FeatureItem
import com.phamthang.base.presentation.feature.ListUiState
import com.phamthang.base.presentation.feature.showProgress
import dagger.hilt.android.AndroidEntryPoint

/** The sets of Finger Character. The first card is for choosing a character for each finger. */
@AndroidEntryPoint
class CharacterListActivity : BaseActivity<CharacterListVM, ActivityFeatureListBinding>() {

    private val adapter = FeatureAdapter(ratio = "156:160") { item ->
        if (item.id == ADD_CHARACTER) {
            showActivity(AddCharacterActivity::class.java, null)
        } else {
            startActivity(CharacterCameraActivity.newIntent(this, viewModel.castOf(item.id), item.image.toString()))
        }
    }

    override fun createViewModel(): Class<CharacterListVM> = CharacterListVM::class.java

    override fun inflateBinding(): ActivityFeatureListBinding =
        ActivityFeatureListBinding.inflate(layoutInflater)

    override fun initView() {
        binding.toolbar.tvTitle.setText(R.string.finger_character)
        binding.rvItems.adapter = adapter
    }

    override fun bindViewModel() {
        collectLifecycleFlow(viewModel.uiState, action = ::render)
    }

    private fun render(state: ListUiState<CharacterSet>) {
        binding.showProgress(state, onRetry = viewModel::load)
        if (state !is ListUiState.Ready) return
        val addCharacter =
            FeatureItem(ADD_CHARACTER, getString(R.string.add_character), R.drawable.img_add_character)
        adapter.submitList(listOf(addCharacter) + state.items.map { FeatureItem(it.id, it.name, it.image) })
    }

    /** The list from last time works offline, so losing the connection must not cover it. */
    override fun onNetworkChanged(isConnected: Boolean) = Unit

    private companion object {
        const val ADD_CHARACTER = "add_character"
    }
}
