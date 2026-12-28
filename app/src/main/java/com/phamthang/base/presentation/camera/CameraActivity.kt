package com.phamthang.base.presentation.camera

import android.content.Context
import android.content.Intent
import androidx.core.view.isVisible
import com.bumptech.glide.Glide
import com.phamthang.base.core.extension.collectLifecycleFlow
import com.phamthang.base.core.extension.tap
import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.engine.camera.CameraController
import com.phamthang.base.engine.camera.CameraViewController
import com.phamthang.base.engine.render.EffectLayer
import com.phamthang.base.engine.render.EffectOverlayFilter
import com.phamthang.base.engine.render.FilamentStage
import com.phamthang.base.presentation.feature.DownloadState
import com.phamthang.base.presentation.feature.percentOf
import com.phamthang.base.presentation.feature.showDownloadFailed
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.mapNotNull

/** The camera of Effect Control: hand gestures bring out the chosen effect. */
@AndroidEntryPoint
class CameraActivity : CaptureActivity<CameraVM>() {

    private lateinit var stage: FilamentStage
    private val effectAdapter = EffectAdapter { viewModel.onEffectClick(it) }

    override fun createViewModel(): Class<CameraVM> = CameraVM::class.java

    override fun createCamera(): CameraController {
        stage = FilamentStage(assets, viewModel.report)
        return CameraViewController(
            cameraView = binding.cameraView,
            effectFilter = EffectOverlayFilter(EffectLayer(stage))
        )
    }

    override fun initView() {
        super.initView()
        camera.setFrameListener { frame ->
            val view = binding.cameraView
            if (view.width > 0 && view.height > 0) {
                viewModel.onCameraFrame(frame, view.width / view.height.toFloat())
            }
        }
        binding.rvEffects.adapter = effectAdapter
        binding.btnThumbnail.tap { toggleEffects() }
        binding.btnSide.tap { GestureSheet().safeShow(supportFragmentManager) }
        showGesture(HandGesture.OPEN_PALM)
    }

    override fun bindViewModel() {
        super.bindViewModel()
        collectLifecycleFlow(viewModel.uiState, action = ::render)
        collectLifecycleFlow(viewModel.hands) { hands -> stage.hands = hands }
        collectLifecycleFlow(
            viewModel.hands
                .mapNotNull { hands -> hands.firstNotNullOfOrNull { it?.gesture } }
                .distinctUntilChanged(),
            action = ::showGesture
        )
    }

    private fun toggleEffects() {
        binding.rvEffects.isVisible = !binding.rvEffects.isVisible
        val state = viewModel.uiState.value
        binding.rvEffects.scrollToPosition(state.effects.indexOf(state.shown?.effect).coerceAtLeast(0))
    }

    private fun render(state: CameraUiState) {
        state.shown?.let { shown ->
            stage.show(shown.effect.motion, shown.model)
            Glide.with(this).load(shown.effect.details.thumbnail).into(binding.btnThumbnail)
        }
        effectAdapter.submitList(
            state.effects.map {
                EffectItem(
                    effect = it,
                    isChosen = it.motion == state.shown?.effect?.motion,
                    percent = state.download.percentOf(it.details)
                )
            }
        )
        (state.download as? DownloadState.Failed)?.let { failed ->
            viewModel.onDownloadFailureShown()
            showDownloadFailed {
                state.effects.find { it.details.code == failed.effect.code }?.let(viewModel::onEffectClick)
            }
        }
        renderCapture(state.capture)
        if (state.capture.recording != RecordingState.Idle) binding.rvEffects.isVisible = false
    }

    /** The button of the gesture list shows the gesture that the camera saw last. */
    private fun showGesture(gesture: HandGesture) {
        binding.btnSide.setImageDrawable(gesture.picture(this))
        binding.btnSide.contentDescription = getString(gesture.title)
    }

    override fun onDestroy() {
        if (::stage.isInitialized) stage.destroy()
        super.onDestroy()
    }

    companion object {
        fun newIntent(context: Context, effect: Effect): Intent =
            Intent(context, CameraActivity::class.java).putExtra(CameraVM.KEY_EFFECT, effect.name)
    }
}
