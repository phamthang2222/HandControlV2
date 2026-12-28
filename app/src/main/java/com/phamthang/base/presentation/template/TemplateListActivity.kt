package com.phamthang.base.presentation.template

import android.content.Context
import android.content.Intent
import com.phamthang.base.core.base.BaseActivity
import com.phamthang.base.core.extension.collectLifecycleFlow
import com.phamthang.base.databinding.ActivityFeatureListBinding
import com.phamthang.base.domain.template.TemplateKind
import com.phamthang.base.presentation.feature.FeatureAdapter
import com.phamthang.base.presentation.feature.FeatureItem
import com.phamthang.base.presentation.feature.ListUiState
import com.phamthang.base.presentation.feature.nameIn
import com.phamthang.base.presentation.feature.showProgress
import dagger.hilt.android.AndroidEntryPoint

/** The effects of Hand Tracking or of Reverse Effects. */
@AndroidEntryPoint
class TemplateListActivity : BaseActivity<TemplateListVM, ActivityFeatureListBinding>() {

    private val adapter = FeatureAdapter(ratio = "156:120") { item ->
        startActivity(TemplatePreviewActivity.newIntent(this, viewModel.kind, item.id))
    }

    override fun createViewModel(): Class<TemplateListVM> = TemplateListVM::class.java

    override fun inflateBinding(): ActivityFeatureListBinding =
        ActivityFeatureListBinding.inflate(layoutInflater)

    override fun initView() {
        binding.toolbar.tvTitle.setText(viewModel.kind.title)
        binding.rvItems.adapter = adapter
    }

    override fun bindViewModel() {
        collectLifecycleFlow(viewModel.uiState) { state ->
            binding.showProgress(state, onRetry = viewModel::load)
            if (state is ListUiState.Ready) {
                adapter.submitList(state.items.map { FeatureItem(it.code, it.nameIn(this), it.thumbnail) })
            }
        }
    }

    /** The effects that were downloaded work offline, so losing the connection must not cover them. */
    override fun onNetworkChanged(isConnected: Boolean) = Unit

    companion object {
        fun newIntent(context: Context, kind: TemplateKind): Intent =
            Intent(context, TemplateListActivity::class.java)
                .putExtra(TemplateListVM.KEY_KIND, kind.name)
    }
}
