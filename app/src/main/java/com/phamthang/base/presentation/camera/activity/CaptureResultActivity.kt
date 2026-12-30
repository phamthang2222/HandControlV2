package com.phamthang.base.presentation.camera.activity

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.core.view.isVisible
import com.bumptech.glide.Glide
import com.phamthang.base.R
import com.phamthang.base.core.base.BaseActivity
import com.phamthang.base.core.extension.collectLifecycleFlow
import com.phamthang.base.core.extension.coverParent
import com.phamthang.base.core.extension.tap
import com.phamthang.base.databinding.ActivityCaptureResultBinding
import com.phamthang.base.domain.collection.MediaKind
import com.phamthang.base.presentation.camera.CaptureResultVM
import dagger.hilt.android.AndroidEntryPoint
import java.io.File

/** Shows a new photo or video, to keep it or to try again. */
@AndroidEntryPoint
class CaptureResultActivity : BaseActivity<CaptureResultVM, ActivityCaptureResultBinding>() {

    private val capture by lazy { File(intent.getStringExtra(EXTRA_PATH).orEmpty()) }
    private val isVideo by lazy { MediaKind.of(capture) == MediaKind.VIDEO }
    private var position = FIRST_FRAME

    override fun createViewModel(): Class<CaptureResultVM> = CaptureResultVM::class.java

    override fun inflateBinding(): ActivityCaptureResultBinding =
        ActivityCaptureResultBinding.inflate(layoutInflater)

    override fun initView() {
        with(binding) {
            imgPhoto.isVisible = !isVideo
            videoView.isVisible = isVideo
            btnPlay.isVisible = isVideo
            if (isVideo) showVideo() else Glide.with(imgPhoto).load(capture).into(imgPhoto)
            btnTryAgain.tap { finish() }
            btnSave.tap { viewModel.onSaveClick(capture) }
        }
    }

    override fun bindViewModel() {
        collectLifecycleFlow(viewModel.uiState) { state ->
            binding.btnSave.isEnabled = !state.isSaving
            when (state.isSaved) {
                true -> {
                    toast(R.string.saved_to_collection)
                    finish()
                }

                false -> toast(R.string.save_failed)
                null -> Unit
            }
        }
    }

    private fun showVideo() = with(binding) {
        videoView.setOnPreparedListener { videoView.coverParent(it) }
        videoView.setOnErrorListener { _, _, _ ->
            toast(R.string.video_cannot_play)
            btnPlay.isVisible = false
            true
        }
        videoView.setOnCompletionListener {
            position = FIRST_FRAME
            btnPlay.isVisible = true
        }
        videoView.setVideoPath(capture.path)
        btnPlay.setOnClickListener { play(true) }
        root.setOnClickListener { play(false) }
    }

    private fun play(isPlaying: Boolean) = with(binding) {
        if (isPlaying) videoView.start() else videoView.pause()
        btnPlay.isVisible = !isPlaying
    }

    override fun onResume() {
        super.onResume()
        if (isVideo) binding.videoView.seekTo(position)
    }

    override fun onPause() {
        if (isVideo) {
            position = maxOf(binding.videoView.currentPosition, FIRST_FRAME)
            play(false)
        }
        super.onPause()
    }

    /** There is no back button in this design, but the back gesture works like "Try again". */
    override fun shouldAllowBackWithoutId(): Boolean = true

    /** Shows a local file, so losing the connection must not cover it. */
    override fun onNetworkChanged(isConnected: Boolean) = Unit

    private fun toast(message: Int) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    companion object {
        private const val EXTRA_PATH = "path"

        /** In milliseconds. At 0 the video view stays black until it plays. */
        private const val FIRST_FRAME = 1

        fun newIntent(context: Context, capture: File): Intent =
            Intent(context, CaptureResultActivity::class.java).putExtra(EXTRA_PATH, capture.path)
    }
}
