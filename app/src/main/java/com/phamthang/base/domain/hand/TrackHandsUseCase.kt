package com.phamthang.base.domain.hand

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject

/** Follows both hands and their gestures through the camera frames. */
class TrackHandsUseCase @Inject constructor(
    private val detection: BackgroundHandDetection,
    private val tracker: HandsTracker,
    private val clock: MonotonicClock
) {
    private val _hands = MutableStateFlow(emptyList<HandPose?>())

    /** Each hand keeps its place in the list, which is null while that hand makes no known gesture. */
    val hands: StateFlow<List<HandPose?>> = _hands.asStateFlow()

    /** Loads the hand model ahead of the first frame. */
    fun prepare() = detection.prepare(HandSearch.GESTURES)

    /** Returns at once. The hands change when the detection is done. */
    fun onFrame(frame: CameraFrame, viewAspect: Float) {
        val time = clock.nowMillis()
        detection.report.onCameraFrame(frame)
        detection.offer(frame, time, HandSearch.GESTURES) { result ->
            _hands.value = result.fold(
                onSuccess = { tracker.update(it.hands, it.imageAspect, viewAspect, time) },
                onFailure = { emptyList() }
            )
        }
    }

    fun close() = detection.close()
}
