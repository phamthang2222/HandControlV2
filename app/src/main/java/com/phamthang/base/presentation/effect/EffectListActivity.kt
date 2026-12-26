package com.phamthang.base.presentation.effect

import com.phamthang.base.R
import com.phamthang.base.core.base.BaseBindingActivity
import com.phamthang.base.databinding.ActivityFeatureListBinding
import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.presentation.camera.CameraActivity
import com.phamthang.base.presentation.feature.FeatureAdapter
import com.phamthang.base.presentation.feature.FeatureItem
import dagger.hilt.android.AndroidEntryPoint

/** The effects of Effect Control. Choosing one opens the camera with it. */
@AndroidEntryPoint
class EffectListActivity : BaseBindingActivity<ActivityFeatureListBinding>() {

    override fun inflateBinding(): ActivityFeatureListBinding =
        ActivityFeatureListBinding.inflate(layoutInflater)

    override fun initView() {
        binding.toolbar.tvTitle.setText(R.string.effect_control)
        val adapter = FeatureAdapter(ratio = "156:240") { item ->
            startActivity(CameraActivity.newIntent(this, Effect.valueOf(item.id)))
        }
        binding.rvItems.adapter = adapter
        adapter.submitList(
            Effect.entries.map { FeatureItem(it.name, getString(it.title), it.image) }
        )
    }
}
