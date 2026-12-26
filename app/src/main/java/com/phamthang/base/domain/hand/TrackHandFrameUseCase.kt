package com.phamthang.base.domain.hand

import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Follows the frame between the index fingers and thumbs of both hands. It moves with every camera
 * frame, however long the detection of the hands takes.
 */
class TrackHandFrameUseCase @Inject constructor(
    private val detection: BackgroundHandDetection,
    private val follower: HandFrameFollower,
    private val clock: MonotonicClock
) {
    val report: TrackingReport get() = detection.report

    /** @property hands null if the detection failed */
    private class Found(val hands: List<HandObservation>?, val frameNumber: Long)

    /** The result of the last detection, on its way from the background thread to the camera's. */
    private val found = AtomicReference<Found?>()

    private val _handFrame = MutableStateFlow<HandFrame?>(null)

    /** Null while there are fewer than two hands. */
    val handFrame: StateFlow<HandFrame?> = _handFrame.asStateFlow()

    /** Loads the hand model ahead of the first frame. */
    fun prepare() = detection.prepare(HandSearch.FINGERTIPS)

    /** Takes about as long as copying the frame. */
    fun onFrame(frame: CameraFrame, viewAspect: Float) {
        // The camera library hides exceptions from here, so nobody would know about them.
        runCatching { follow(frame, viewAspect) }.onFailure {
            report.onFailure("Cannot follow fingers in ${frame.width}x${frame.height} turned ${frame.rotation}", it)
            follower.reset()
            _handFrame.value = null
        }
    }

    private fun follow(frame: CameraFrame, viewAspect: Float) {
        val startedAt = clock.nowNanos()
        val time = clock.nowMillis()
        report.onCameraFrame(frame)
        val number = follower.onFrame(frame, time)
        found.getAndSet(null)?.let { found ->
            if (found.hands == null) {
                follower.reset()
            } else {
                follower.onDetected(found.hands, found.frameNumber)?.let(report::onCorrected)
            }
        }
        val before = _handFrame.value
        val now = follower.frame(viewAspect)
        _handFrame.value = now
        report.onFollowed(nanos = clock.nowNanos() - startedAt, isShown = now != null)
        if (before == null && now != null) report.note("both hands found")
        if (before != null && now == null) report.note("a hand is gone")
        detection.offer(frame, time, HandSearch.FINGERTIPS) { result ->
            found.set(Found(result.getOrNull()?.hands, number))
        }
    }

    fun close() = detection.close()
}
