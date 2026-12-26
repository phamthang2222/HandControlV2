package com.phamthang.base.presentation.home.statistic

import android.view.LayoutInflater
import android.view.ViewGroup
import com.phamthang.base.core.base.BaseBindingFragment
import com.phamthang.base.databinding.FragmentStatisticBinding

class StatisticFragment : BaseBindingFragment<FragmentStatisticBinding>() {
    override fun inflateBinding(
        inflater: LayoutInflater,
        container: ViewGroup?
    ): FragmentStatisticBinding = FragmentStatisticBinding.inflate(inflater, container, false)

    override fun initView() {

    }

}
