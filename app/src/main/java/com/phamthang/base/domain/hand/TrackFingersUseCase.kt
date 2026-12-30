package com.phamthang.base.domain.hand

import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Follows the fingertips of both hands. They move with every camera frame, however long the detection
 * of the hands takes.
 */
class TrackFingersUseCase @Inject constructor(
    private val detection: BackgroundHandDetection,
    private val follower: FingersFollower,
    private val clock: MonotonicClock
) {
    val report: TrackingReport get() = detection.report

    /** @property hands null if the detection failed */
    private class Found(val hands: List<HandObservation>?, val frameNumber: Long)

    /** The result of the last detection, on its way from the background thread to the camera's. */
    private val found = AtomicReference<Found?>()

    private val _fingers = MutableStateFlow(NOBODY)
    val fingers: StateFlow<SeenFingers> = _fingers.asStateFlow()

    /** Loads the hand model ahead of the first frame. */
    fun prepare() = detection.prepare(HandSearch.FINGERTIPS)

    /** Takes a few milliseconds. Hands that come into view show up when their detection is done. */
    fun onFrame(frame: CameraFrame, viewAspect: Float) {
        // The camera library hides exceptions from here, so nobody would know about them.
        runCatching { follow(frame, viewAspect) }.onFailure {
            report.onFailure("Cannot follow fingers in ${frame.width}x${frame.height} turned ${frame.rotation}", it)
            follower.reset()
            _fingers.value = NOBODY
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
                follower.onDetected(found.hands, found.frameNumber, viewAspect)
            }
        }
        val fingers = follower.fingers(viewAspect)
        _fingers.value = fingers
        report.onFollowed(clock.nowNanos() - startedAt, isShown = fingers.hands.isNotEmpty(), needsPair = false)
        detection.offer(frame, time, HandSearch.FINGERTIPS) { result ->
            found.set(Found(result.getOrNull()?.hands, number))
        }
    }

    fun close() = detection.close()

    private companion object {
        val NOBODY = SeenFingers(emptyList(), 0)
    }
}
