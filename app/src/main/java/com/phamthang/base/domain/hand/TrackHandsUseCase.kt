package com.phamthang.base.domain.hand

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/** Follows both hands through the camera frames. */
class TrackHandsUseCase @Inject constructor(
    private val detector: HandDetector,
    private val tracker: HandsTracker,
    private val frameTracker: HandFrameTracker,
    private val clock: MonotonicClock,
    private val logger: DiagnosticLogger
) {
    private val converter = FrameConverter(MAX_IMAGE_SIDE)
    private var isClosed = false
    private val stats = TrackingStats()
    private var retryAtMillis: Long? = null

    private val _hands = MutableStateFlow(emptyList<HandPose?>())

    /** Each hand keeps its place in the list, which is null while that hand makes no known gesture. */
    val hands: StateFlow<List<HandPose?>> = _hands.asStateFlow()

    private val _handFrame = MutableStateFlow<HandFrame?>(null)

    /** The frame between both hands, whatever gesture they make. */
    val handFrame: StateFlow<HandFrame?> = _handFrame.asStateFlow()

    /** Blocks until the frame is processed. The camera drops the frames that arrive meanwhile. */
    @Synchronized
    fun onFrame(frame: CameraFrame, viewAspect: Float) {
        val time = clock.nowMillis()
        if (isClosed || retryAtMillis?.let { time < it } == true) return
        retryAtMillis = null
        // The camera library hides exceptions from here, so nobody would know about them.
        runCatching { track(frame, viewAspect, time) }.onFailure {
            logger.error(TAG, "Hand detection failed for ${frame.width}x${frame.height} turned ${frame.rotation}", it)
            _hands.value = emptyList()
            frameTracker.reset()
            _handFrame.value = null
            // It starts afresh with the next frame after the wait.
            detector.close()
            retryAtMillis = clock.nowMillis() + MILLIS_TO_RETRY
        }
    }

    private fun track(frame: CameraFrame, viewAspect: Float, time: Long) {
        val image = converter.convert(frame)
        val convertedAt = clock.nowMillis()
        val observations = detector.detect(image, time).getOrThrow()
        stats.add(frame, observations.isNotEmpty(), time, convertedAt, clock.nowMillis())
            ?.let { logger.info(TAG, it) }
        val imageAspect = image.width / image.height.toFloat()
        _hands.value = tracker.update(observations, imageAspect, viewAspect, time)
        _handFrame.value = frameTracker.update(observations, imageAspect, viewAspect, time)
    }

    @Synchronized
    fun close() {
        isClosed = true
        detector.close()
    }

    private companion object {
        const val TAG = "TrackHandsUseCase"
        const val MAX_IMAGE_SIDE = 512
        const val MILLIS_TO_RETRY = 2_000L
    }
}
