package com.phamthang.base.presentation.effect

import com.phamthang.base.R
import com.phamthang.base.core.base.BaseActivity
import com.phamthang.base.core.extension.collectLifecycleFlow
import com.phamthang.base.databinding.ActivityFeatureListBinding
import com.phamthang.base.domain.catalog.ControlEffect
import com.phamthang.base.presentation.camera.activity.CameraActivity
import com.phamthang.base.presentation.feature.DownloadState
import com.phamthang.base.presentation.feature.FeatureAdapter
import com.phamthang.base.presentation.feature.FeatureItem
import com.phamthang.base.presentation.feature.ListUiState
import com.phamthang.base.presentation.feature.nameIn
import com.phamthang.base.presentation.feature.percentOf
import com.phamthang.base.presentation.feature.showDownloadFailed
import com.phamthang.base.presentation.feature.showProgress
import dagger.hilt.android.AndroidEntryPoint

/** The effects of Effect Control. Choosing one opens the camera with it. */
@AndroidEntryPoint
class EffectListActivity : BaseActivity<EffectListVM, ActivityFeatureListBinding>() {

    private val adapter = FeatureAdapter(ratio = "156:240") { item ->
        effects().find { it.motion.name == item.id }?.let(viewModel::onEffectClick)
    }

    override fun createViewModel(): Class<EffectListVM> = EffectListVM::class.java

    override fun inflateBinding(): ActivityFeatureListBinding =
        ActivityFeatureListBinding.inflate(layoutInflater)

    override fun initView() {
        binding.toolbar.tvTitle.setText(R.string.effect_control)
        binding.rvItems.adapter = adapter
    }

    override fun bindViewModel() {
        collectLifecycleFlow(viewModel.uiState, action = ::render)
    }

    /** The effects that were downloaded work offline, so losing the connection must not cover them. */
    override fun onNetworkChanged(isConnected: Boolean) = Unit

    private fun effects(): List<ControlEffect> =
        (viewModel.uiState.value.list as? ListUiState.Ready)?.items.orEmpty()

    private fun render(state: EffectListUiState) {
        binding.showProgress(state.list, onRetry = viewModel::load)
        adapter.submitList(
            effects().map { (motion, details) ->
                FeatureItem(motion.name, details.nameIn(this), details.thumbnail, state.download.percentOf(details))
            }
        )
        when (val download = state.download) {
            is DownloadState.Ready -> {
                viewModel.onDownloadShown()
                effects().find { it.details.code == download.effect.code }?.let {
                    startActivity(CameraActivity.newIntent(this, it.motion))
                }
            }

            is DownloadState.Failed -> {
                viewModel.onDownloadShown()
                showDownloadFailed {
                    effects().find { it.details.code == download.effect.code }?.let(viewModel::onEffectClick)
                }
            }

            DownloadState.Idle, is DownloadState.Running -> Unit
        }
    }
}
