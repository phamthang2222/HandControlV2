package com.phamthang.base.core.extension

import android.media.MediaPlayer
import android.view.View
import android.widget.VideoView
import androidx.core.view.updateLayoutParams
import kotlin.math.ceil

/**
 * Makes the video cover its whole parent without stretching it. The part that does not fit is cut
 * off equally on both sides, as long as the layout keeps this view in the center of its parent.
 * Call it once the video is prepared.
 */
fun VideoView.coverParent(player: MediaPlayer) {
    val container = parent as? View ?: return
    val videoWidth = player.videoWidth
    val videoHeight = player.videoHeight
    if (videoWidth <= 0 || videoHeight <= 0) return
    val scale =
        maxOf(container.width / videoWidth.toFloat(), container.height / videoHeight.toFloat())
    updateLayoutParams {
        width = ceil(videoWidth * scale).toInt()
        height = ceil(videoHeight * scale).toInt()
    }
}
