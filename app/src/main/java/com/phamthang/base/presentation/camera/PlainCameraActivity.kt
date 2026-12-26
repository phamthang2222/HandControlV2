package com.phamthang.base.presentation.camera

import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.core.view.isVisible
import com.bumptech.glide.Glide
import com.phamthang.base.R
import com.phamthang.base.core.extension.collectLifecycleFlow
import com.phamthang.base.core.extension.tap
import com.phamthang.base.engine.camera.CameraController
import com.phamthang.base.engine.camera.CameraViewController
import dagger.hilt.android.AndroidEntryPoint

/**
 * The camera of Hand Tracking, Reverse Effects and Finger Character.
 *
 * It records without an effect until those features have effects of their own.
 */
@AndroidEntryPoint
class PlainCameraActivity : CaptureActivity<PlainCameraVM>() {

    override fun createViewModel(): Class<PlainCameraVM> = PlainCameraVM::class.java

    override fun createCamera(): CameraController = CameraViewController(binding.cameraView)

    override fun initView() {
        super.initView()
        val thumbnail = intent.getStringExtra(EXTRA_THUMBNAIL)
            ?: intent.getIntExtra(EXTRA_THUMBNAIL_RES, 0)
        Glide.with(this).load(thumbnail).into(binding.btnThumbnail)
        // Back to the screen where this effect was chosen.
        binding.btnThumbnail.tap { finish() }
        binding.btnSwitchCamera.isVisible = false
        binding.btnSide.setImageResource(R.drawable.ic_switch_camera_large)
        binding.btnSide.contentDescription = getString(R.string.switch_camera)
        binding.btnSide.tap { camera.switchLens() }
    }

    override fun bindViewModel() {
        super.bindViewModel()
        collectLifecycleFlow(viewModel.uiState) { renderCapture(it.capture) }
    }

    companion object {
        private const val EXTRA_THUMBNAIL = "thumbnail"
        private const val EXTRA_THUMBNAIL_RES = "thumbnail_res"

        /** [thumbnail] is the address of the picture of what was chosen. */
        fun newIntent(context: Context, thumbnail: String): Intent =
            Intent(context, PlainCameraActivity::class.java).putExtra(EXTRA_THUMBNAIL, thumbnail)

        fun newIntent(context: Context, @DrawableRes thumbnail: Int): Intent =
            Intent(context, PlainCameraActivity::class.java).putExtra(EXTRA_THUMBNAIL_RES, thumbnail)
    }
}
