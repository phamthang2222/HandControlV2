package com.phamthang.base.presentation.default_ui.setting

import android.app.Activity
import android.content.Intent
import androidx.core.view.isVisible
import com.phamthang.base.R
import com.phamthang.base.core.extension.clickWithBounce
import com.phamthang.base.core.extension.getAppVersionName
import com.phamthang.base.core.ui.rate.showRate
import com.phamthang.base.core.util.Constants
import com.phamthang.base.core.util.SystemUtil
import com.phamthang.base.core.util.policy
import com.phamthang.base.core.util.shareApp
import com.phamthang.base.databinding.LayoutSettingContentBinding
import com.phamthang.base.domain.preferences.AppPreferences
import com.phamthang.base.presentation.default_ui.language.LanguageCatalog
import com.phamthang.base.presentation.default_ui.language.LanguageSettingActivity
import com.vifarmer.ads.lib.Utils.EventTrackingHelper

/** The rows of the settings, which are the same on the Setting tab and on SettingActivity. */
fun LayoutSettingContentBinding.setUp(activity: Activity, appPreferences: AppPreferences) {
    llRate.isVisible = !appPreferences.isRated
    tvAppVersion.text = activity.getString(R.string.version, activity.getAppVersionName())
    showCurrentLanguage()

    llLanguage.clickWithBounce {
        EventTrackingHelper.logEvent(activity, Constants.TrackingKeys.setting_language_click)
        activity.startActivity(Intent(activity, LanguageSettingActivity::class.java))
    }
    llShare.clickWithBounce {
        EventTrackingHelper.logEvent(activity, Constants.TrackingKeys.setting_share_click)
        activity.shareApp()
    }
    llPolicy.clickWithBounce {
        EventTrackingHelper.logEvent(activity, Constants.TrackingKeys.setting_policy_click)
        activity.policy()
    }
    llRate.clickWithBounce {
        activity.showRate(
            appPreferences = appPreferences,
            onSuccess = { llRate.isVisible = false },
            onDismiss = {}
        )
    }
}

private fun LayoutSettingContentBinding.showCurrentLanguage() {
    val context = root.context
    // Before the first choice there is no name yet, only the language of the phone.
    tvCurrentLanguage.text = SystemUtil.getPreLanguageName(context).ifEmpty {
        val current = SystemUtil.getPreLanguage(context)
        LanguageCatalog.listLanguage().find { it.isoLanguage == current }?.languageName.orEmpty()
    }
}
