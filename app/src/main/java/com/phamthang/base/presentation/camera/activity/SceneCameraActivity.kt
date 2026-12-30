package com.phamthang.base.presentation.camera.activity

import android.content.Context
import android.content.Intent
import androidx.core.view.isVisible
import com.bumptech.glide.Glide
import com.phamthang.base.R
import com.phamthang.base.core.extension.collectLifecycleFlow
import com.phamthang.base.core.extension.tap
import com.phamthang.base.domain.catalog.CatalogEffect
import com.phamthang.base.engine.camera.CameraController
import com.phamthang.base.engine.camera.CameraViewController
import com.phamthang.base.engine.render.scene.Scene
import com.phamthang.base.engine.render.scene.SceneAssets
import com.phamthang.base.engine.render.scene.SceneFilter
import com.phamthang.base.engine.render.scene.SceneLayer
import com.phamthang.base.presentation.camera.SceneCameraVM
import com.phamthang.base.presentation.feature.DownloadState
import com.phamthang.base.presentation.feature.showDownloadFailed
import dagger.hilt.android.AndroidEntryPoint

/**
 * The camera of Hand Tracking and Reverse Effects. The index fingers and thumbs of both hands open a
 * frame, and the chosen scene shows inside or outside of it.
 */
@AndroidEntryPoint
class SceneCameraActivity : CaptureActivity<SceneCameraVM>() {

    private val layer by lazy { SceneLayer(SceneAssets(assets), viewModel.handFrame, viewModel.report) }

    override fun createViewModel(): Class<SceneCameraVM> = SceneCameraVM::class.java

    override fun createCamera(): CameraController = CameraViewController(
        cameraView = binding.cameraView,
        effectFilter = SceneFilter(layer)
    )

    override fun initView() {
        super.initView()
        camera.setFrameListener { frame ->
            val view = binding.cameraView
            if (view.width > 0 && view.height > 0) {
                viewModel.onCameraFrame(frame, view.width / view.height.toFloat())
            }
        }
        Glide.with(this).load(intent.getStringExtra(EXTRA_THUMBNAIL)).into(binding.btnThumbnail)
        // Back to the screen where this effect was chosen.
        binding.btnThumbnail.tap { finish() }
        binding.btnSwitchCamera.isVisible = false
        binding.btnSide.setImageResource(R.drawable.ic_switch_camera_large)
        binding.btnSide.contentDescription = getString(R.string.switch_camera)
        binding.btnSide.tap { camera.switchLens() }
    }

    override fun bindViewModel() {
        super.bindViewModel()
        collectLifecycleFlow(viewModel.uiState) { state ->
            when (val template = state.template) {
                is DownloadState.Ready -> layer.scene = Scene.of(template.effect, template.files)
                is DownloadState.Failed -> {
                    viewModel.onDownloadShown()
                    showDownloadFailed(viewModel::prepareTemplate)
                }

                DownloadState.Idle, is DownloadState.Running -> Unit
            }
            renderCapture(state.capture)
        }
    }

    companion object {
        private const val EXTRA_THUMBNAIL = "thumbnail"

        fun newIntent(context: Context, template: CatalogEffect): Intent =
            Intent(context, SceneCameraActivity::class.java)
                .putExtra(SceneCameraVM.KEY_KIND, template.feature.name)
                .putExtra(SceneCameraVM.KEY_TEMPLATE, template.code)
                .putExtra(EXTRA_THUMBNAIL, template.thumbnail)
    }
}
