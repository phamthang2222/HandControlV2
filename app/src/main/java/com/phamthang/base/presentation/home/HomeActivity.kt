package com.phamthang.base.presentation.home

import androidx.activity.enableEdgeToEdge
import androidx.core.view.isVisible
import androidx.navigation.fragment.NavHostFragment
import com.phamthang.base.R
import com.phamthang.base.core.ads.AdsHelper
import com.phamthang.base.core.base.BaseActivity
import com.phamthang.base.core.extension.clickVibrate
import com.phamthang.base.core.extension.collectLifecycleFlow
import com.phamthang.base.core.ui.component.BottomViewNav
import com.phamthang.base.core.util.Constants
import com.phamthang.base.databinding.ActivityHomeBinding
import dagger.hilt.android.AndroidEntryPoint


@AndroidEntryPoint
class HomeActivity : BaseActivity<HomeVM, ActivityHomeBinding>() {

    private val bottomNavItems: Map<Int, BottomViewNav> by lazy {
        mapOf(
            R.id.homeFragment to binding.home,
            R.id.collectionFragment to binding.collection,
            R.id.settingsFragment to binding.settings
        )
    }

    override fun createViewModel(): Class<HomeVM> = HomeVM::class.java

    override fun inflateBinding(): ActivityHomeBinding = ActivityHomeBinding.inflate(layoutInflater)

    override fun initView() {
        enableEdgeToEdge()
        onBottomClick()

        appPreferences.increaseCountRatingAppear()
        if (appPreferences.isFirstOpenApp) appPreferences.isFirstOpenApp = false

        AdsHelper.loadCollapseBanner(
            this,
            this,
            Constants.AdsKey.collapse_banner,
            Constants.RemoteKeys.collapse_banner,
            binding.collapsibleBannerContainerView
        )
    }

    /** The effects that were downloaded work offline, so losing the connection must not cover them. */
    override fun onNetworkChanged(isConnected: Boolean) = Unit

    override fun bindViewModel() {
        val navHostFragment = supportFragmentManager.findFragmentById(R.id.fcvHome) as NavHostFragment
        val navController = navHostFragment.navController

        navController.addOnDestinationChangedListener { _, destination, _ ->
            updateBottomNavState(destination.id)
            viewModel.setNavigation(destination.id)
        }
        collectLifecycleFlow(viewModel.uiState) { state ->
            binding.linearLayout.isVisible = state.isNavigationVisible
            binding.navShadow.isVisible = state.isNavigationVisible
            if (navController.currentDestination?.id != state.selectedDestinationId) {
                navController.navigate(state.selectedDestinationId)
            }
        }
    }

    private fun updateBottomNavState(currentDestinationId: Int) {
        bottomNavItems.forEach { (destinationId, view) ->
            view.isActivated = (destinationId == currentDestinationId)
        }
    }

    private fun onBottomClick() {
        binding.home.clickVibrate {
            viewModel.setNavigation(R.id.homeFragment)
        }
        binding.collection.clickVibrate {
            viewModel.setNavigation(R.id.collectionFragment)
        }
        binding.settings.clickVibrate {
            viewModel.setNavigation(R.id.settingsFragment)
        }

    }


}
