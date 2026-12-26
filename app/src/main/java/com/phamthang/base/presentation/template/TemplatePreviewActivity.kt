package com.phamthang.base.presentation.template

import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.bumptech.glide.Glide
import com.phamthang.base.R
import com.phamthang.base.core.base.BaseActivity
import com.phamthang.base.core.extension.collectLifecycleFlow
import com.phamthang.base.core.extension.tap
import com.phamthang.base.databinding.ActivityTemplatePreviewBinding
import com.phamthang.base.domain.template.TemplateKind
import com.phamthang.base.presentation.camera.PlainCameraActivity
import dagger.hilt.android.AndroidEntryPoint

/** Shows what an effect looks like before the camera opens. */
@AndroidEntryPoint
class TemplatePreviewActivity : BaseActivity<TemplatePreviewVM, ActivityTemplatePreviewBinding>() {

    private val adapter = TemplateAdapter { viewModel.onTemplateClick(it) }
    private var hasScrolledToChosen = false

    override fun createViewModel(): Class<TemplatePreviewVM> = TemplatePreviewVM::class.java

    override fun inflateBinding(): ActivityTemplatePreviewBinding =
        ActivityTemplatePreviewBinding.inflate(layoutInflater)

    override fun initView() {
        binding.toolbar.tvTitle.setText(R.string.preview_effect)
        binding.rvFilters.adapter = adapter
        binding.btnTry.tap {
            viewModel.uiState.value.chosen?.let { template ->
                startActivity(PlainCameraActivity.newIntent(this, template.thumbnail))
            }
        }
    }

    override fun bindViewModel() {
        collectLifecycleFlow(viewModel.uiState, action = ::render)
    }

    private fun render(state: TemplatePreviewUiState) {
        if (state.hasFailed) Toast.makeText(this, R.string.load_failed, Toast.LENGTH_LONG).show()
        adapter.submitList(state.templates.map { TemplateItem(it, isChosen = it == state.chosen) })
        val chosen = state.chosen ?: return
        Glide.with(this).load(chosen.preview).into(binding.imgPreview)
        if (!hasScrolledToChosen) {
            hasScrolledToChosen = true
            binding.rvFilters.scrollToPosition(state.templates.indexOf(chosen))
        }
    }

    companion object {
        fun newIntent(context: Context, kind: TemplateKind, templateId: String): Intent =
            Intent(context, TemplatePreviewActivity::class.java)
                .putExtra(TemplatePreviewVM.KEY_KIND, kind.name)
                .putExtra(TemplatePreviewVM.KEY_TEMPLATE, templateId)
    }
}
