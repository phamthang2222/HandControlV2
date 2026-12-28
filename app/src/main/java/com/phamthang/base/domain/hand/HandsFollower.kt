package com.phamthang.base.domain.hand

import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.hypot

/**
 * Moves the poses of detected hands along with every camera frame.
 *
 * A slow phone detects hands two or three times a second, and tells where they were a third of a second ago.
 * This class follows them through the frames since then and on until the next detection. The gesture and the way
 * the hand faces still come from the detection.
 *
 * Not thread-safe: call it from one thread.
 */
class HandsFollower @Inject constructor() {

    /** One hand. Its points are in pixels of the luma image: x and y in turn. */
    private class Slot {
        /** The last detection, or null while there is no hand. */
        var target: HandPose? = null
        var size = 0f
        var up = Vec3(0f, 1f, 0f)
        var normal = Vec3(0f, 0f, 1f)
        val points = FloatArray(2 * POINTS)

        /** How far each point moves per frame, which is a good guess for the next one. */
        val speed = FloatArray(2 * POINTS)

        /** What is left of the last correction. It fades, because a jump would be visible. */
        val leftover = FloatArray(2 * POINTS)
    }

    private val frames = RecentFrames()
    private val flow = PointFlow()
    private val moved = FloatArray(2 * POINTS)
    private val isReliable = BooleanArray(POINTS)
    private val sorted = FloatArray(PALM_POINTS)
    private val slots = List(HandsTracker.MAX_HANDS) { Slot() }

    private var lastFrameMillis = 0L
    private var lastDetectionMillis = 0L

    /** How long the hand takes to turn to where the last detection saw it, in seconds. */
    private var turnSeconds = 0f

    /**
     * Moves on to the next camera frame.
     *
     * @return a number for [onDetected]
     */
    fun onFrame(frame: CameraFrame, timeMillis: Long): Long {
        if (!frames.add(frame)) lose()
        val seconds = (timeMillis - lastFrameMillis).coerceIn(0L, MAX_STEP_MILLIS) / 1000f
        lastFrameMillis = timeMillis
        val before = frames[frames.number - 1]
        val now = frames.newest
        if (before == null || now == null) return frames.number
        for (slot in slots) {
            val target = slot.target ?: continue
            follow(before, now, slot.points, slot.speed)
            for (i in slot.leftover.indices) slot.leftover[i] *= LEFTOVER_PER_FRAME
            slot.turnTo(target, if (turnSeconds <= 0f) 1f else 1 - exp(-seconds / turnSeconds))
        }
        return frames.number
    }

    /**
     * Takes in the hands that were found in an earlier frame.
     *
     * @param poses one for each place in the list of [HandsTracker]
     * @param frameNumber what [onFrame] returned for that frame
     */
    fun onDetected(poses: List<HandPose?>, frameNumber: Long, viewAspect: Float) {
        val newest = frames.newest ?: return
        // It is from before the camera was turned or switched.
        if (frames[frames.nearest(frameNumber)] == null) return
        val interval = (lastFrameMillis - lastDetectionMillis).coerceIn(0L, MAX_INTERVAL_MILLIS) / 1000f
        lastDetectionMillis = lastFrameMillis
        // Where detection keeps up with the camera, there is nothing to smooth.
        turnSeconds = maxOf(0f, interval - SMOOTH_SECONDS) * TURN_PART
        val window = Window(newest, frames.turn, viewAspect)
        slots.forEachIndexed { index, slot -> slot.onDetected(poses.getOrNull(index), frameNumber, window) }
    }

    private fun Slot.onDetected(pose: HandPose?, frameNumber: Long, window: Window) {
        val isNew = target == null
        target = pose
        if (pose == null) return
        val found = pose.points(window)
        val foundSpeed = if (isNew) FloatArray(2 * POINTS) else speed.copyOf()
        // It has gone from memory if the phone is extremely slow. The oldest one is the next best.
        for (next in frames.nearest(frameNumber) + 1..frames.number) {
            val from = frames[next - 1] ?: continue
            val to = frames[next] ?: continue
            follow(from, to, found, foundSpeed)
        }
        foundSpeed.copyInto(speed)
        if (isNew) {
            found.copyInto(points)
            leftover.fill(0f)
            turnTo(pose, 1f)
        } else {
            correct(found, window.luma.longSide())
        }
    }

    /** One pose for each place in the list, for the newest frame. */
    fun poses(viewAspect: Float): List<HandPose?> {
        val luma = frames.newest ?: return emptyList()
        val window = Window(luma, frames.turn, viewAspect)
        return slots.map { slot ->
            slot.target?.copy(
                center = slot.view(CENTER, window),
                indexTip = slot.view(INDEX_TIP, window),
                middleTip = slot.view(MIDDLE_TIP, window),
                indexBase = slot.view(INDEX_BASE, window),
                size = slot.size,
                up = slot.up,
                normal = slot.normal
            )
        }
    }

    fun reset() {
        lose()
        frames.clear()
    }

    private fun lose() = slots.forEach { it.target = null }

    /** Moves all points of a hand from one camera frame to the next. */
    private fun follow(from: LumaPyramid, to: LumaPyramid, points: FloatArray, speed: FloatArray) {
        for (point in 0 until POINTS) {
            isReliable[point] = flow.follow(
                from, to, points[2 * point], points[2 * point + 1], speed[2 * point], speed[2 * point + 1]
            )
            moved[2 * point] = flow.moveX
            moved[2 * point + 1] = flow.moveY
        }
        // The palm keeps its shape, so its points agree on one way. What most of them say leaves out a point that
        // sticks to the background.
        val palmX = middleOf(axis = 0) ?: (speed[2 * CENTER] * LOST_SPEED)
        val palmY = middleOf(axis = 1) ?: (speed[2 * CENTER + 1] * LOST_SPEED)
        val reach = hypot(
            points[2 * WRIST] - points[2 * MIDDLE_BASE], points[2 * WRIST + 1] - points[2 * MIDDLE_BASE + 1]
        ) * MAX_BEND
        for (point in 0 until POINTS) {
            val isFinger = point >= PALM_POINTS
            val strays = abs(moved[2 * point] - palmX) + abs(moved[2 * point + 1] - palmY)
            if (!isFinger || !isReliable[point] || strays > reach) {
                moved[2 * point] = palmX
                moved[2 * point + 1] = palmY
            }
        }
        for (i in points.indices) {
            points[i] += moved[i]
            speed[i] += (moved[i] - speed[i]) * SPEED_PART
        }
    }

    /** The middle one of the ways that the points of the palm went, or null if all of them were lost. */
    private fun middleOf(axis: Int): Float? {
        var count = 0
        for (point in 0 until PALM_POINTS) if (isReliable[point]) sorted[count++] = moved[2 * point + axis]
        if (count == 0) return null
        sorted.sort(0, count)
        return (sorted[(count - 1) / 2] + sorted[count / 2]) / 2
    }

    /** Detections shake a little and following does not, so meet in between, unless they are far apart. */
    private fun Slot.correct(found: FloatArray, longSide: Int) {
        for (point in 0 until POINTS) {
            val dx = found[2 * point] - points[2 * point]
            val dy = found[2 * point + 1] - points[2 * point + 1]
            val trust = (MIN_TRUST + hypot(dx, dy) / longSide * TRUST_PER_DISTANCE).coerceAtMost(1f)
            points[2 * point] += dx * trust
            points[2 * point + 1] += dy * trust
            leftover[2 * point] -= dx * trust
            leftover[2 * point + 1] -= dy * trust
        }
    }

    /** @param part how much of the way to go, from 0 to 1 */
    private fun Slot.turnTo(pose: HandPose, part: Float) {
        size += (pose.size - size) * part
        up = (up + (pose.up - up) * part).normalizedOrNull() ?: pose.up
        val mixed = normal + (pose.normal - normal) * part
        // Mixing the axes one by one skews them a little.
        normal = (mixed - up * (mixed dot up)).normalizedOrNull() ?: pose.normal
    }

    private fun Slot.view(point: Int, window: Window): ViewPoint {
        val speedX = speed[2 * point]
        val speedY = speed[2 * point + 1]
        // Looking ahead makes a hand that is held still tremble, so only do it for one that moves.
        val ahead = (1 - STILL / hypot(speedX, speedY).coerceAtLeast(STILL)) * FRAMES_AHEAD
        return window.toView(
            points[2 * point] + leftover[2 * point] + speedX * ahead,
            points[2 * point + 1] + leftover[2 * point + 1] + speedY * ahead
        )
    }

    private fun HandPose.points(window: Window): FloatArray {
        // The length of the palm is relative to the height of the view.
        fun alongPalm(part: Float) =
            ViewPoint(center.x + up.x * size * part / window.viewAspect, center.y - up.y * size * part)
        val inView = listOf(center, alongPalm(TO_WRIST), alongPalm(TO_KNUCKLES), indexBase, indexTip, middleTip)
        val points = FloatArray(2 * POINTS)
        inView.forEachIndexed { index, point -> window.toLuma(point, points, 2 * index) }
        return points
    }

    /** Goes between the view and the luma image. The view crops the image at the sides or at the top and bottom. */
    private class Window(val luma: LumaPyramid, private val turn: ImageTurn, val viewAspect: Float) {
        private val sensorAspect = luma.width / luma.height.toFloat()
        private val imageAspect = if (turn.isSideways) 1 / sensorAspect else sensorAspect
        private val visibleWidth = minOf(1f, viewAspect / imageAspect)
        private val visibleHeight = minOf(1f, imageAspect / viewAspect)

        fun toView(x: Float, y: Float): ViewPoint {
            val upright = turn.toUpright((x + 0.5f) / luma.width, (y + 0.5f) / luma.height)
            return ViewPoint((upright.x - 0.5f) / visibleWidth + 0.5f, (upright.y - 0.5f) / visibleHeight + 0.5f)
        }

        fun toLuma(point: ViewPoint, into: FloatArray, at: Int) {
            val sensor = turn.toSensor(
                (point.x - 0.5f) * visibleWidth + 0.5f, (point.y - 0.5f) * visibleHeight + 0.5f
            )
            into[at] = sensor.x * luma.width - 0.5f
            into[at + 1] = sensor.y * luma.height - 0.5f
        }
    }

    private companion object {
        // The points of the palm come first.
        const val CENTER = 0
        const val WRIST = 1
        const val MIDDLE_BASE = 2
        const val INDEX_BASE = 3
        const val PALM_POINTS = 4
        const val INDEX_TIP = 4
        const val MIDDLE_TIP = 5
        const val POINTS = 6

        /** From the center of the palm, in palm lengths. */
        const val TO_WRIST = -0.65f
        const val TO_KNUCKLES = 0.25f

        /** A fingertip moves no further than this against the palm in one frame, in parts of the palm. */
        const val MAX_BEND = 0.5f

        const val MIN_TRUST = 0.3f
        const val TRUST_PER_DISTANCE = 20f
        const val LEFTOVER_PER_FRAME = 0.6f
        const val SPEED_PART = 0.5f

        /** A hand that cannot be seen goes on for a while, slowing down. */
        const val LOST_SPEED = 0.8f

        /** The screen already shows the next camera frame when the result for this one is ready. */
        const val FRAMES_AHEAD = 1f

        /** Pixels per frame. */
        const val STILL = 0.7f

        const val MAX_STEP_MILLIS = 200L
        const val MAX_INTERVAL_MILLIS = 400L

        /** Detections this far apart look smooth as they are. */
        const val SMOOTH_SECONDS = 0.07f

        /** In parts of the time between detections. */
        const val TURN_PART = 0.4f
    }
}
