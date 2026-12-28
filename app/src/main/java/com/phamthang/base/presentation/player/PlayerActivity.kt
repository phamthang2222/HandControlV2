package com.phamthang.base.presentation.player

import android.content.Context
import android.content.Intent
import android.widget.SeekBar
import android.widget.Toast
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.bumptech.glide.Glide
import com.phamthang.base.R
import com.phamthang.base.core.base.BaseActivity
import com.phamthang.base.core.extension.collectLifecycleFlow
import com.phamthang.base.core.extension.coverParent
import com.phamthang.base.core.extension.formatTimeDuration
import com.phamthang.base.core.extension.shareAll
import com.phamthang.base.core.extension.tap
import com.phamthang.base.core.ui.dialog.DialogDelete
import com.phamthang.base.databinding.ActivityPlayerBinding
import com.phamthang.base.domain.collection.MediaKind
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Shows a photo or a video of the collection. */
@AndroidEntryPoint
class PlayerActivity : BaseActivity<PlayerVM, ActivityPlayerBinding>() {

    private val file by lazy { File(intent.getStringExtra(EXTRA_PATH).orEmpty()) }
    private val kind by lazy { MediaKind.of(file) }
    private val isVideo get() = kind == MediaKind.VIDEO
    private var position = FIRST_FRAME

    override fun createViewModel(): Class<PlayerVM> = PlayerVM::class.java

    override fun inflateBinding(): ActivityPlayerBinding =
        ActivityPlayerBinding.inflate(layoutInflater)

    override fun initView() {
        with(binding) {
            toolbar.tvTitle.setText(if (isVideo) R.string.video else R.string.photo)
            imgPhoto.isVisible = !isVideo
            videoView.isVisible = isVideo
            llControls.isVisible = isVideo
            llProgress.isVisible = isVideo
            if (isVideo) showVideo() else Glide.with(imgPhoto).load(file).into(imgPhoto)
            btnShare.tap { share() }
            btnDelete.tap { DialogDelete().safeShow(supportFragmentManager) }
        }
        DialogDelete.onConfirmed(this) { viewModel.onDeleteConfirmed(file) }
    }

    override fun bindViewModel() {
        collectLifecycleFlow(viewModel.uiState) { state ->
            when (state.isDeleted) {
                true -> finish()
                false -> toast(R.string.delete_failed)
                null -> Unit
            }
        }
        if (isVideo) {
            lifecycleScope.launch {
                repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    while (true) {
                        showProgress()
                        delay(PROGRESS_INTERVAL)
                    }
                }
            }
        }
    }

    private fun showVideo() = with(binding) {
        videoView.setOnPreparedListener { player ->
            videoView.coverParent(player)
            seekBar.max = videoView.duration
            tvDuration.text = time(videoView.duration)
        }
        videoView.setOnErrorListener { _, _, _ ->
            toast(R.string.video_cannot_play)
            finish()
            true
        }
        videoView.setOnCompletionListener {
            videoView.seekTo(FIRST_FRAME)
            showProgress()
        }
        videoView.setVideoPath(file.path)
        btnPlay.setOnClickListener { play(!videoView.isPlaying) }
        root.setOnClickListener { llControls.isVisible = !llControls.isVisible }
        btnRewind.setOnClickListener { skip(-SKIP) }
        btnForward.setOnClickListener { skip(SKIP) }
        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar, progress: Int, fromUser: Boolean) {
                if (fromUser) videoView.seekTo(progress)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar) = Unit
        })
    }

    private fun play(isPlaying: Boolean) {
        if (isPlaying) binding.videoView.start() else binding.videoView.pause()
        showProgress()
    }

    private fun skip(milliseconds: Int) {
        val video = binding.videoView
        video.seekTo((video.currentPosition + milliseconds).coerceIn(0, maxOf(video.duration, 0)))
        showProgress()
    }

    private fun showProgress() = with(binding) {
        if (!seekBar.isPressed) seekBar.progress = videoView.currentPosition
        tvPosition.text = time(videoView.currentPosition)
        btnPlay.setImageResource(if (videoView.isPlaying) R.drawable.ic_pause_48 else R.drawable.ic_play_48)
        btnPlay.contentDescription =
            getString(if (videoView.isPlaying) R.string.pause else R.string.play)
    }

    private fun time(milliseconds: Int): String =
        (milliseconds / 1_000L).formatTimeDuration(isAdvanced = true)

    private fun share() {
        if (!listOf(file).shareAll(this, kind.mimeType)) toast(R.string.share_failed)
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

    /** Plays a local file, so losing the connection must not cover it. */
    override fun onNetworkChanged(isConnected: Boolean) = Unit

    private fun toast(message: Int) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    companion object {
        private const val EXTRA_PATH = "path"
        private const val PROGRESS_INTERVAL = 200L
        private const val SKIP = 15_000

        /** In milliseconds. At 0 the video view stays black until it plays. */
        private const val FIRST_FRAME = 1

        fun newIntent(context: Context, file: File): Intent =
            Intent(context, PlayerActivity::class.java).putExtra(EXTRA_PATH, file.path)
    }
}
