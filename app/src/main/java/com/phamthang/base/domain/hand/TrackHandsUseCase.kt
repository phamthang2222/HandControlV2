package com.phamthang.base.domain.hand

import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Follows both hands and their gestures. The hands move with every camera frame, however long their
 * detection takes.
 */
class TrackHandsUseCase @Inject constructor(
    private val detection: BackgroundHandDetection,
    private val tracker: HandsTracker,
    private val follower: HandsFollower,
    private val clock: MonotonicClock
) {
    val report: TrackingReport get() = detection.report

    /** @property detected null if the detection failed */
    private class Found(val detected: DetectedHands?, val frameNumber: Long, val timeMillis: Long)

    /** The result of the last detection, on its way from the background thread to the camera's. */
    private val found = AtomicReference<Found?>()

    private val _hands = MutableStateFlow(emptyList<HandPose?>())

    /** Each hand keeps its place in the list, which is null while that hand makes no known gesture. */
    val hands: StateFlow<List<HandPose?>> = _hands.asStateFlow()

    /** Loads the hand model ahead of the first frame. */
    fun prepare() = detection.prepare(HandSearch.GESTURES)

    /** Takes a few milliseconds. Hands that come into view show up when their detection is done. */
    fun onFrame(frame: CameraFrame, viewAspect: Float) {
        // The camera library hides exceptions from here, so nobody would know about them.
        runCatching { follow(frame, viewAspect) }.onFailure {
            report.onFailure("Cannot follow hands in ${frame.width}x${frame.height} turned ${frame.rotation}", it)
            follower.reset()
            _hands.value = emptyList()
        }
    }

    private fun follow(frame: CameraFrame, viewAspect: Float) {
        val startedAt = clock.nowNanos()
        val time = clock.nowMillis()
        report.onCameraFrame(frame)
        val number = follower.onFrame(frame, time)
        found.getAndSet(null)?.let { found ->
            val detected = found.detected
            if (detected == null) {
                follower.reset()
            } else {
                val poses = tracker.update(detected.hands, detected.imageAspect, viewAspect, found.timeMillis)
                follower.onDetected(poses, found.frameNumber, viewAspect)
            }
        }
        val hands = follower.poses(viewAspect)
        _hands.value = hands
        report.onFollowed(clock.nowNanos() - startedAt, isShown = hands.any { it != null }, needsPair = false)
        detection.offer(frame, time, HandSearch.GESTURES) { result ->
            found.set(Found(result.getOrNull(), number, time))
        }
    }

    fun close() = detection.close()
}
