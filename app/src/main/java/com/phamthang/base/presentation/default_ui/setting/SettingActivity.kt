package com.phamthang.base.presentation.default_ui.setting

import androidx.lifecycle.lifecycleScope
import com.phamthang.base.R
import com.phamthang.base.core.base.BaseBindingActivity
import com.phamthang.base.core.util.Constants
import com.phamthang.base.databinding.ActivitySettingBinding
import com.vifarmer.ads.lib.Utils.EventTrackingHelper
import com.vifarmer.ads.lib.ads.app_open_ads.AppOpenManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@AndroidEntryPoint
class SettingActivity : BaseBindingActivity<ActivitySettingBinding>(){

    override fun inflateBinding(): ActivitySettingBinding = ActivitySettingBinding.inflate(layoutInflater)

    override fun initView() {
        EventTrackingHelper.logEvent(this, Constants.TrackingKeys.setting_view)
        binding.toolbar.tvTitle.setText(R.string.setting)
        binding.content.setUp(this, appPreferences)
    }

    override fun onResume() {
        super.onResume()

        lifecycleScope.launch {
            delay(500L)
            AppOpenManager.getInstance().enableAppResumeWithActivity(SettingActivity::class.java)
        }
    }
}
