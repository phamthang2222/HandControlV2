package com.phamthang.base.domain.hand

import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt

/** Names the phone in the log. */
class DeviceName(val value: String)

/** What the hand detection is busy with. */
enum class DetectionStep(val text: String) {
    WAITING("waiting for a camera frame"),
    LOADING("loading the hand model"),
    DETECTING("looking for hands"),
    FAILED("waiting to try again after an error")
}

/**
 * Writes to the log how long every step takes between the camera and the screen, and which one holds
 * up the others. Phones differ a lot in that.
 *
 * Thread-safe, because the steps run on different threads.
 */
class TrackingReport @Inject constructor(
    private val clock: MonotonicClock,
    private val logger: DiagnosticLogger,
    private val device: DeviceName
) {
    private class Measure {
        var count = 0
        var sum = 0f
        var max = 0f
        val average: Float get() = if (count == 0) 0f else sum / count

        fun add(value: Float) {
            count++
            sum += value
            max = maxOf(max, value)
        }
    }

    /** What happened since the last summary. */
    private class Period(val startMillis: Long) {
        val gaps = Measure()
        val follow = Measure()
        val convert = Measure()
        val model = Measure()
        val resultAge = Measure()
        val corrections = Measure()
        val draws = Measure()
        val effects = Measure()
        var shapes = 0
        var framesShown = 0
        var needsPair = true
        var detectionsWithBoth = 0
        var detectionsWithOne = 0
    }

    private var period: Period? = null
    private var lastFrameMillis = 0L
    private var step = DetectionStep.WAITING
    private var stepSinceMillis = clock.nowMillis()
    private var failure: Throwable? = null
    private var sceneMillis: Float? = null
    private var sceneScale = 1f
    private var effectName = ""

    /** Call it first for every camera frame. */
    @Synchronized
    fun onCameraFrame(frame: CameraFrame) {
        val now = clock.nowMillis()
        val current = period ?: Period(now).also {
            period = it
            logger.info(TAG, "phone: ${device.value}")
        }
        if (lastFrameMillis > 0) current.gaps.add((now - lastFrameMillis).toFloat())
        lastFrameMillis = now
        if (now - current.startMillis < MILLIS_BETWEEN_SUMMARIES) return
        summarize(current, frame, (now - current.startMillis) / 1000f).forEach { logger.info(TAG, it) }
        period = Period(now)
    }

    /**
     * @param isShown true if the hands are followed
     * @param needsPair true if one hand alone is of no use
     */
    @Synchronized
    fun onFollowed(nanos: Long, isShown: Boolean, needsPair: Boolean = true) {
        val current = period ?: return
        current.needsPair = needsPair
        current.follow.add(nanos.toMillis())
        if (isShown) current.framesShown++
    }

    /** @param ageMillis how long ago the camera frame arrived */
    @Synchronized
    fun onDetected(convertNanos: Long, modelNanos: Long, ageMillis: Long, hands: Int) {
        val current = period ?: return
        current.convert.add(convertNanos.toMillis())
        current.model.add(modelNanos.toMillis())
        current.resultAge.add(ageMillis.toFloat())
        if (hands >= 2) current.detectionsWithBoth++
        if (hands == 1) current.detectionsWithOne++
    }

    /** Tells what holds up the detection if none is ever done. */
    @Synchronized
    fun onDetectionStep(step: DetectionStep) {
        this.step = step
        stepSinceMillis = clock.nowMillis()
    }

    @Synchronized
    fun onDetectionFailed(cause: Throwable) {
        failure = cause
        onDetectionStep(DetectionStep.FAILED)
        onFailure("Hand detection failed", cause)
    }

    /** @param distance how far the followed fingers had strayed, as a part of the picture's height */
    @Synchronized
    fun onCorrected(distance: Float) {
        period?.corrections?.add(distance)
    }

    /** @param seenMillis when the camera frame arrived that the drawn hands are from, or null without hands */
    @Synchronized
    fun onDrawn(seenMillis: Long?) {
        val current = period ?: return
        // Without hands there is no delay to measure, but it still counts as a drawn picture.
        current.draws.add(seenMillis?.let { (clock.nowMillis() - it).toFloat() } ?: 0f)
    }

    /** @param scale part of the full resolution */
    @Synchronized
    fun onSceneMeasured(millis: Float, scale: Float) {
        sceneMillis = millis
        sceneScale = scale
    }

    /**
     * An effect has worked out what to draw.
     *
     * @param name what the log calls it
     * @param shapes how many lights it is made of
     */
    @Synchronized
    fun onEffectDrawn(name: String, nanos: Long, shapes: Int) {
        val current = period ?: return
        effectName = name
        current.effects.add(nanos.toMillis())
        current.shapes = maxOf(current.shapes, shapes)
    }

    fun note(message: String) = logger.info(TAG, message)

    fun onFailure(message: String, cause: Throwable) = logger.error(TAG, message, cause)

    private fun summarize(period: Period, frame: CameraFrame, seconds: Float): List<String> = buildList {
        val cameraRate = period.gaps.count / seconds
        add("1 camera: ${cameraRate.short()} fps, longest gap ${period.gaps.max.short()} ms, ${frame.width}x${frame.height}")
        if (period.follow.count > 0) {
            add("2 follow: ${period.follow.average.short()} ms, max ${period.follow.max.short()} ms")
        }
        val detections = period.model.count
        if (detections == 0) {
            val stepSeconds = (clock.nowMillis() - stepSinceMillis) / 1000f
            add("3 detect: none finished, ${step.text} for ${stepSeconds.short()} s" + failure?.let { ", last error: $it" }.orEmpty())
        } else add(
            "3 detect: ${(detections / seconds).short()} times/s, model ${period.model.average.short()} ms, " +
                "max ${period.model.max.short()} ms, image ${period.convert.average.short()} ms, " +
                "result ${period.resultAge.average.short()} ms old"
        )
        add(
            "4 hands: both in ${period.detectionsWithBoth}, one in ${period.detectionsWithOne} of $detections detections" +
                if (period.follow.count == 0) "" else {
                    ", shown ${(100f * period.framesShown / period.follow.count).roundToInt()}% of the time, " +
                        "strayed ${(period.corrections.average * 100).short()}%"
                }
        )
        val drawRate = period.draws.count / seconds
        if (period.draws.count > 0) {
            add(
                "5 draw: ${drawRate.short()} fps, scene ${sceneMillis?.short() ?: "?"} ms " +
                    "at ${(sceneScale * 100).roundToInt()}% size, corners ${period.draws.average.short()} ms behind"
            )
        }
        val effectRate = period.effects.count / seconds
        if (period.effects.count > 0) {
            add(
                "6 effect: $effectName ${effectRate.short()} fps, worked out in " +
                    "${period.effects.average.short()} ms, max ${period.effects.max.short()} ms, up to ${period.shapes} lights"
            )
        }
        add("=> " + verdict(period, cameraRate, drawRate, effectRate))
    }

    private fun verdict(period: Period, cameraRate: Float, drawRate: Float, effectRate: Float): String {
        val problems = buildList {
            if (cameraRate < SLOW_CAMERA) add("the camera is slow, maybe because it is dark")
            if (period.follow.average > SLOW_FOLLOW) add("following the fingers is slow")
            if (period.model.count == 0) {
                add(
                    when (step) {
                        DetectionStep.LOADING -> "the hand model is still loading"
                        DetectionStep.DETECTING -> "looking for hands takes very long"
                        DetectionStep.FAILED -> "the hand detection fails"
                        DetectionStep.WAITING -> "no detection has finished"
                    }
                )
            }
            if (period.model.average > SLOW_MODEL) add("the hand model is slow")
            if (period.needsPair && period.detectionsWithOne > period.detectionsWithBoth && period.follow.count > 0) {
                add("only one hand is found")
            }
            val isDrawingSlow = drawRate < cameraRate * SLOW_DRAWING || (sceneMillis ?: 0f) > SLOW_SCENE
            if (period.draws.count > 0 && isDrawingSlow) add("drawing is slow")
            if (period.effects.average > SLOW_EFFECT) add("working out the effect is slow")
            if (period.effects.count > 0 && effectRate < cameraRate * SLOW_DRAWING) {
                add("drawing the effect is slow")
            }
        }
        return if (problems.isEmpty()) "nothing is slow" else problems.joinToString(", ")
    }

    private fun Long.toMillis(): Float = this / 1_000_000f

    private fun Float.short(): String = String.format(Locale.US, "%.1f", this)

    companion object {
        /** Filter the log by this to see everything about the speed. */
        const val TAG = "HandPerf"

        private const val MILLIS_BETWEEN_SUMMARIES = 2_000L
        private const val SLOW_CAMERA = 24f
        private const val SLOW_DRAWING = 0.8f

        // In milliseconds.
        private const val SLOW_FOLLOW = 15f
        private const val SLOW_MODEL = 120f
        private const val SLOW_SCENE = 20f
        private const val SLOW_EFFECT = 15f
    }
}
