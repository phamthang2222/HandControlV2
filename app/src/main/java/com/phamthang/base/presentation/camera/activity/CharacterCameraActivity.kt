package com.phamthang.base.presentation.camera.activity

import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.core.view.isVisible
import com.bumptech.glide.Glide
import com.phamthang.base.R
import com.phamthang.base.core.extension.collectLifecycleFlow
import com.phamthang.base.core.extension.tap
import com.phamthang.base.domain.character.FingerCharacter
import com.phamthang.base.domain.character.FingerSlot
import com.phamthang.base.engine.camera.CameraController
import com.phamthang.base.engine.camera.CameraViewController
import com.phamthang.base.engine.render.character.CharacterFilter
import com.phamthang.base.engine.render.character.CharacterLayer
import com.phamthang.base.presentation.camera.CharacterCameraVM
import com.phamthang.base.presentation.feature.showDownloadFailed
import dagger.hilt.android.AndroidEntryPoint

/** The camera of Finger Character. The chosen characters stand on the tips of the stretched fingers. */
@AndroidEntryPoint
class CharacterCameraActivity : CaptureActivity<CharacterCameraVM>() {

    private val layer by lazy { CharacterLayer(viewModel.fingers, viewModel.report) }

    override fun createViewModel(): Class<CharacterCameraVM> = CharacterCameraVM::class.java

    override fun createCamera(): CameraController = CameraViewController(
        cameraView = binding.cameraView,
        effectFilter = CharacterFilter(layer)
    )

    override fun initView() {
        super.initView()
        camera.setFrameListener { frame ->
            val view = binding.cameraView
            if (view.width > 0 && view.height > 0) {
                viewModel.onCameraFrame(frame, view.width / view.height.toFloat())
            }
        }
        val thumbnail = intent.getStringExtra(EXTRA_THUMBNAIL)
            ?: intent.getIntExtra(EXTRA_THUMBNAIL_RES, 0)
        Glide.with(this).load(thumbnail).into(binding.btnThumbnail)
        // Back to the screen where the characters were chosen.
        binding.btnThumbnail.tap { finish() }
        binding.btnSwitchCamera.isVisible = false
        binding.btnSide.setImageResource(R.drawable.ic_switch_camera_large)
        binding.btnSide.contentDescription = getString(R.string.switch_camera)
        binding.btnSide.tap { camera.switchLens() }
    }

    override fun bindViewModel() {
        super.bindViewModel()
        collectLifecycleFlow(viewModel.uiState) { state ->
            layer.cast = state.cast
            if (state.hasFailed) {
                viewModel.onFailureShown()
                showDownloadFailed(viewModel::loadCast)
            }
            renderCapture(state.capture)
        }
    }

    override fun onDestroy() {
        layer.close()
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_THUMBNAIL = "thumbnail"
        private const val EXTRA_THUMBNAIL_RES = "thumbnail_res"

        /** [thumbnail] is the address of the picture of what was chosen. */
        fun newIntent(context: Context, cast: Map<FingerSlot, FingerCharacter>, thumbnail: String): Intent =
            newIntent(context, cast).putExtra(EXTRA_THUMBNAIL, thumbnail)

        fun newIntent(context: Context, cast: Map<FingerSlot, FingerCharacter>, @DrawableRes thumbnail: Int): Intent =
            newIntent(context, cast).putExtra(EXTRA_THUMBNAIL_RES, thumbnail)

        private fun newIntent(context: Context, cast: Map<FingerSlot, FingerCharacter>): Intent =
            Intent(context, CharacterCameraActivity::class.java)
                .putExtra(CharacterCameraVM.KEY_CAST, CharacterCameraVM.idsOf(cast))
    }
}
