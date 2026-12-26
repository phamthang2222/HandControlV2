package com.phamthang.base.domain.hand

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/** Follows both hands through the camera frames. */
class TrackHandsUseCase @Inject constructor(
    private val detector: HandDetector,
    private val tracker: HandsTracker,
    private val clock: MonotonicClock,
    private val logger: DiagnosticLogger
) {
    private val converter = FrameConverter(MAX_IMAGE_SIDE)
    private var isClosed = false
    private var hasFailed = false

    private val _hands = MutableStateFlow(emptyList<HandPose?>())

    /** Each hand keeps its place in the list, which is null while that hand makes no known gesture. */
    val hands: StateFlow<List<HandPose?>> = _hands.asStateFlow()

    /** Blocks until the frame is processed. The camera drops the frames that arrive meanwhile. */
    @Synchronized
    fun onFrame(frame: CameraFrame, viewAspect: Float) {
        if (isClosed || hasFailed) return
        val time = clock.nowMillis()
        val image = converter.convert(frame)
        val observations = detector.detect(image, time).getOrElse {
            logger.error(TAG, "Hand detection failed", it)
            hasFailed = true
            emptyList()
        }
        _hands.value = tracker.update(observations, image.width / image.height.toFloat(), viewAspect, time)
    }

    @Synchronized
    fun close() {
        isClosed = true
        detector.close()
    }

    private companion object {
        const val TAG = "TrackHandsUseCase"
        const val MAX_IMAGE_SIDE = 512
    }
}
