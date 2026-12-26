package com.phamthang.base.presentation.home.settings

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import com.phamthang.base.R
import com.phamthang.base.core.base.BaseBindingFragment
import com.phamthang.base.core.util.Constants
import com.phamthang.base.databinding.FragmentSettingsBinding
import com.phamthang.base.presentation.default_ui.setting.setUp
import com.vifarmer.ads.lib.Utils.EventTrackingHelper

class SettingsFragment : BaseBindingFragment<FragmentSettingsBinding>() {
    override fun inflateBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentSettingsBinding = FragmentSettingsBinding.inflate(inflater, container, false)

    override fun initView() {
        EventTrackingHelper.logEvent(requireContext(), Constants.TrackingKeys.setting_view)
        binding.toolbar.icBack.isVisible = false
        binding.toolbar.tvTitle.setText(R.string.setting)
        baseActivity?.let { binding.content.setUp(it, it.appPreferences) }
    }
}
