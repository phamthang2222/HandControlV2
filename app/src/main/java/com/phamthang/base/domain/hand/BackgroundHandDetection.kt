package com.phamthang.base.domain.hand

import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject

/** @property imageAspect width divided by height of the upright camera image */
class DetectedHands(val hands: List<HandObservation>, val imageAspect: Float)

/**
 * Detects hands on a thread of its own, as that takes longer than a camera frame.
 *
 * Each time it is done, it goes on with the next frame that comes in. Frames never wait for it: they
 * would be old by the time it gets to them, and the hands would trail behind.
 */
class BackgroundHandDetection @Inject constructor(
    private val detector: HandDetector,
    private val thread: BackgroundThread,
    private val clock: MonotonicClock,
    /** The steps before and after have to add to this very report, or the log shows only a part of them. */
    val report: TrackingReport
) {
    private val converter = FrameConverter(MAX_IMAGE_SIDE)
    private val isBusy = AtomicBoolean()
    private var isClosed = false

    /** The camera reuses its own buffer as soon as it has it back. */
    private var buffer = ByteArray(0)

    @Volatile
    private var retryAtMillis: Long? = null

    @Volatile
    private var isLoaded = false

    /** Loads the model ahead of the first frame, while the camera is still opening. */
    fun prepare(search: HandSearch) {
        if (!isBusy.compareAndSet(false, true)) return
        runInBackground { load(search).onFailure(::recover) }
    }

    /**
     * Takes the frame if there is time for it, and otherwise ignores it.
     *
     * @param timeMillis when the frame arrived
     * @param onResult called on the background thread
     */
    fun offer(
        frame: CameraFrame,
        timeMillis: Long,
        search: HandSearch,
        onResult: (Result<DetectedHands>) -> Unit
    ) {
        if (retryAtMillis?.let { timeMillis < it } == true || !isBusy.compareAndSet(false, true)) return
        if (buffer.size != frame.data.size) buffer = ByteArray(frame.data.size)
        frame.data.copyInto(buffer)
        val copy = CameraFrame(buffer, frame.width, frame.height, frame.rotation, frame.isMirrored)
        runInBackground {
            val result = load(search).mapCatching { detect(copy, timeMillis, search) }.onFailure(::recover)
            onResult(result)
        }
    }

    private fun load(search: HandSearch): Result<Unit> {
        if (isLoaded) return Result.success(Unit)
        report.onDetectionStep(DetectionStep.LOADING)
        val startedAt = clock.nowMillis()
        return detector.load(search).onSuccess {
            isLoaded = true
            report.note("hand model loaded in ${clock.nowMillis() - startedAt} ms")
            report.onDetectionStep(DetectionStep.WAITING)
        }
    }

    private fun detect(frame: CameraFrame, timeMillis: Long, search: HandSearch): DetectedHands {
        report.onDetectionStep(DetectionStep.DETECTING)
        val startedAt = clock.nowNanos()
        val image = converter.convert(frame)
        val convertedAt = clock.nowNanos()
        val hands = detector.detect(image, timeMillis, search).getOrThrow()
        report.onDetected(
            convertNanos = convertedAt - startedAt,
            modelNanos = clock.nowNanos() - convertedAt,
            ageMillis = clock.nowMillis() - timeMillis,
            hands = hands.size
        )
        report.onDetectionStep(DetectionStep.WAITING)
        return DetectedHands(hands, image.width / image.height.toFloat())
    }

    /** Starts afresh with the next frame after a wait. */
    private fun recover(cause: Throwable) {
        report.onDetectionFailed(cause)
        isLoaded = false
        retryAtMillis = clock.nowMillis() + MILLIS_TO_RETRY
        runCatching(detector::close).onFailure { report.onFailure("Cannot close the hand model", it) }
    }

    /** Returns without waiting for a detection that is still running. */
    fun close() {
        runUnlessClosed(detector::close)
        synchronized(this) {
            if (isClosed) return
            isClosed = true
            thread.close()
        }
    }

    /** Call it after setting [isBusy]. */
    private fun runInBackground(task: () -> Unit) {
        val isAccepted = runUnlessClosed {
            // Nobody else would catch it here, and the app would crash.
            runCatching(task).onFailure { report.onFailure("Cannot use the detected hands", it) }
            isBusy.set(false)
        }
        if (!isAccepted) isBusy.set(false)
    }

    private fun runUnlessClosed(task: () -> Unit): Boolean = synchronized(this) {
        if (!isClosed) thread.run(task)
        !isClosed
    }

    private companion object {
        const val MAX_IMAGE_SIDE = 512
        const val MILLIS_TO_RETRY = 2_000L
    }
}
