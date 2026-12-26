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
    private val logger: DiagnosticLogger,
    private val report: TrackingReport
) {
    private val converter = FrameConverter(MAX_IMAGE_SIDE)
    private val isBusy = AtomicBoolean()
    private var isClosed = false

    /** The camera reuses its own buffer as soon as it has it back. */
    private var buffer = ByteArray(0)

    @Volatile
    private var retryAtMillis: Long? = null
    private var isLoaded = false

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
        val isAccepted = runUnlessClosed {
            try {
                onResult(detect(copy, timeMillis, search))
            } finally {
                isBusy.set(false)
            }
        }
        if (!isAccepted) isBusy.set(false)
    }

    private fun detect(frame: CameraFrame, timeMillis: Long, search: HandSearch): Result<DetectedHands> =
        runCatching {
            val startedAt = clock.nowNanos()
            val image = converter.convert(frame)
            val convertedAt = clock.nowNanos()
            val hands = detector.detect(image, timeMillis, search).getOrThrow()
            val detectedAt = clock.nowNanos()
            if (isLoaded) {
                report.onDetected(
                    convertNanos = convertedAt - startedAt,
                    modelNanos = detectedAt - convertedAt,
                    ageMillis = clock.nowMillis() - timeMillis,
                    hands = hands.size
                )
            } else {
                // The first time includes loading the model, which would spoil the average.
                isLoaded = true
                report.note("hand model ready after ${(detectedAt - convertedAt) / 1_000_000} ms")
            }
            retryAtMillis = null
            DetectedHands(hands, image.width / image.height.toFloat())
        }.onFailure {
            logger.error(TAG, "Hand detection failed for ${frame.width}x${frame.height} turned ${frame.rotation}", it)
            // It starts afresh with the next frame after the wait.
            detector.close()
            isLoaded = false
            retryAtMillis = clock.nowMillis() + MILLIS_TO_RETRY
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

    private fun runUnlessClosed(task: () -> Unit): Boolean = synchronized(this) {
        if (!isClosed) thread.run(task)
        !isClosed
    }

    private companion object {
        const val TAG = "HandDetection"
        const val MAX_IMAGE_SIDE = 512
        const val MILLIS_TO_RETRY = 2_000L
    }
}
