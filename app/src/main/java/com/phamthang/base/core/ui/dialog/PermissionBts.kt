package com.phamthang.base.core.ui.dialog

import android.Manifest
import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import com.vifarmer.ads.lib.ads.app_open_ads.AppOpenManager
import com.phamthang.base.core.base.BaseBottomSheetFragment
import com.phamthang.base.core.extension.clickWithBounce
import com.phamthang.base.core.extension.openAppPermissionSettings
import com.phamthang.base.presentation.home.HomeActivity
import com.phamthang.base.core.util.PermissionManager
import com.phamthang.base.databinding.LayoutBtsPerBinding
import kotlin.apply
import kotlin.collections.firstOrNull
import kotlin.collections.forEach
import kotlin.collections.isEmpty
import kotlin.jvm.java

class PermissionBts(
    private val context: Context,
) : BaseBottomSheetFragment<LayoutBtsPerBinding>(true) {

    private lateinit var permissionLauncher: ActivityResultLauncher<Array<String>>
    private val dialog by lazy {
        DialogPer() {
            AppOpenManager.getInstance().disableAppResumeWithActivity(HomeActivity::class.java)
            context.openAppPermissionSettings()
        }
    }

    override fun initView() {
        permissionLauncher = registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->
            handlePermissionsResult(permissions)
        }
        binding.swMicro.setOnClickListener { if (binding.swMicro.isChecked) handlePermissionRequest(arrayOf(Manifest.permission.RECORD_AUDIO)) }
        binding.swCamera.setOnClickListener { if (binding.swCamera.isChecked) handlePermissionRequest(arrayOf(Manifest.permission.CAMERA)) }

        loadNative()

        binding.tvContinue.clickWithBounce { dismiss() }
    }

    override fun onResume() {
        super.onResume()

        updateSwitchStateForPermission(
            Manifest.permission.RECORD_AUDIO,
            PermissionManager.hasPermission(Manifest.permission.RECORD_AUDIO, requireContext())
        )
        updateSwitchStateForPermission(Manifest.permission.CAMERA, PermissionManager.hasPermission(Manifest.permission.CAMERA, requireContext()))
    }

    override fun setViewBinding(inflater: LayoutInflater, container: ViewGroup?): LayoutBtsPerBinding =
        LayoutBtsPerBinding.inflate(inflater, container, false)

    private fun updateSwitchStateForPermission(permission: String, isGranted: Boolean) {
        val switch = when (permission) {
            Manifest.permission.RECORD_AUDIO -> binding.swMicro
            Manifest.permission.CAMERA -> binding.swCamera
            else -> null
        }
        switch?.apply {
            isChecked = isGranted
            isEnabled = !isGranted
        }
    }

    private fun handlePermissionRequest(permissionsToRequest: Array<String>) {
        if (permissionsToRequest.isEmpty()) return

        val permissionToShowRationale = permissionsToRequest.firstOrNull {
            PermissionManager.shouldShowRequestPermissionRationale(requireActivity(), it)
        }

        if (permissionToShowRationale != null) {
            dialog.safeShow(requireActivity().supportFragmentManager)
        } else {
            permissionLauncher.launch(permissionsToRequest)
        }
    }

    private fun handlePermissionsResult(permissions: Map<String, Boolean>) {
        permissions.entries.forEach { (permission, isGranted) ->
            updateSwitchStateForPermission(permission, isGranted)
            if (!isGranted && !PermissionManager.shouldShowRequestPermissionRationale(requireActivity(), permission)) {
                dialog.safeShow(requireActivity().supportFragmentManager)
            }
        }
    }

    private fun loadNative() {
        /*(activity as BaseActivity<*, *>).loadNative(
            binding.frAds,
            Constants.RemoteKeys.native_popup,
            Constants.RemoteKeys.native_popup,
            Constants.AdsKey.native_popup,
            Constants.AdsKey.native_popup,
            R.layout.native_bts_small_ads_with_button_bellow,
            R.layout.shimmer_native_small_with_button_bellow,
        )*/
    }
}
