package com.phamthang.base.presentation.default_ui.language

import android.content.SharedPreferences
import android.os.Build
import android.view.View
import androidx.annotation.RequiresApi
import androidx.core.content.edit
import com.phamthang.base.R
import com.phamthang.base.core.ads.AdsHelper
import com.phamthang.base.core.base.BaseBindingActivity
import com.phamthang.base.core.extension.logDebug
import com.phamthang.base.core.extension.setEnableState
import com.phamthang.base.core.util.Constants
import com.phamthang.base.core.util.SystemUtil
import com.phamthang.base.databinding.ActivityLanguageSettingBinding
import com.phamthang.base.presentation.default_ui.language.adapter.LanguageAdapter
import com.phamthang.base.presentation.default_ui.language.model.LanguageModel
import com.phamthang.base.presentation.default_ui.language.model.LanguageSubModel
import com.phamthang.base.presentation.home.HomeActivity
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class LanguageSettingActivity : BaseBindingActivity<ActivityLanguageSettingBinding>() {

    private var adapter: LanguageAdapter? = null
    private var model : Any? = null
    private var sharedPreferences: SharedPreferences? = null
    private var currentLanguage : LanguageModel? = null
    private var currentApiVersion = 0

    override fun inflateBinding(): ActivityLanguageSettingBinding = ActivityLanguageSettingBinding.inflate(layoutInflater)

    override fun initView() {
        sharedPreferences = getSharedPreferences("MY_PRE", MODE_PRIVATE)
        setUpListLang()
        binding.rclLanguage.adapter = adapter
        updateDoneState()

        AdsHelper.loadBannerAds(this,this,binding.bannerContainerView, Constants.AdsKey.banner_setting)
    }

    private fun setUpListLang() {
        adapter = LanguageAdapter(
            setLanguageDefault(),
            onClickSubLanguage = {
                model = it
                updateDoneState()
            },
            onClickDropDown = {
                logDebug(message = "ChekClickLFO: onClickDropDown")
            },
            onClickSingleLanguage = {
                logDebug(message = "ChekClickLFO: onClickSingleLanguage: ${it.languageName}-${it.isoLanguage}")
                model = it
                updateDoneState()
            }
        )
        binding.rclLanguage.adapter = adapter
    }

    /** The tick only works once there is a language to save. */
    private fun updateDoneState() {
        binding.ivDone.setEnableState(model != null, R.drawable.ic_tick_off, R.drawable.ic_tick_on)
    }

    override fun onBackPressCustom() {
        finish()
    }


    private fun setLanguageDefault(): List<LanguageModel> {
        val lists: MutableList<LanguageModel> = LanguageCatalog.listLanguage()
        var data: LanguageModel? = null
        lists.forEach { languageModel ->
            if(languageModel.listLanguageSubModel.isNotEmpty()){
                languageModel.listLanguageSubModel.forEach { languageSubModel ->
                    if (languageSubModel.languageName == SystemUtil.getPreLanguageName(this)) {
                        this.model = languageSubModel
                        data = languageModel
                        languageSubModel.isCheck = true
                    }
                }
            }else{
                if(languageModel.languageName == SystemUtil.getPreLanguageName(this)){
                    this.model = languageModel
                    data = languageModel
                    languageModel.isCheck = true
                }
            }
        }
        data?.let {
            lists.remove(it)
            lists.add(0, it)
        }
        return lists
    }

    @RequiresApi(Build.VERSION_CODES.N_MR1)
    fun ivDone(v: View) {
        when (val chosen = model) {
            is LanguageSubModel -> SystemUtil.setLanguage(this, chosen.isoLanguage, chosen.languageName)
            is LanguageModel -> SystemUtil.setLanguage(this, chosen.isoLanguage, chosen.languageName)
            else -> return
        }
        getSharedPreferences("MY_PRE", MODE_PRIVATE).edit() { putBoolean("openLanguage", true) }
        SystemUtil.setLocale(this)
        startNextAct()
    }

    private fun startNextAct() {
        showActivity(HomeActivity::class.java, null)
        finishAffinity()
    }
}
