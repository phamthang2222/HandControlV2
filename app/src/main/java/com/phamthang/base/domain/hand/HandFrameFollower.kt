package com.phamthang.base.domain.hand

import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Follows the [HandFrame] between two hands from one camera frame to the next, whatever gesture they
 * make.
 *
 * Detecting hands is accurate but slow: by the time it is done, the hands are somewhere else. So this
 * class keeps the last camera frames, follows the found fingers through them up to the newest one, and
 * goes on following them until the next detection.
 *
 * Not thread-safe: call it from one thread.
 */
class HandFrameFollower @Inject constructor() {

    /** A camera frame, and where the fingers were in it. */
    private class Moment(val luma: LumaPyramid) {
        var number = -1L
        val points = FloatArray(2 * POINTS)
    }

    private val flow = PointFlow()
    private val moments = arrayOfNulls<Moment>(MOMENTS)
    private var turn = ImageTurn(rotation = 0, isMirrored = false)

    private var number = -1L
    private var isFollowing = false
    private var missedDetections = 0
    private var lastSeenMillis = 0L
    private var lastFrameMillis = 0L

    /** Where the fingers are now, in pixels of the luma image: x and y in turn, hand by hand. */
    private var points = FloatArray(2 * POINTS)
    private var moved = FloatArray(2 * POINTS)
    private val isReliable = BooleanArray(POINTS)

    /** How far each finger moves per frame, which is a good guess for the next one. */
    private val speed = FloatArray(2 * POINTS)

    /** What is left of the last correction. It fades, because a jump would be visible. */
    private val leftover = FloatArray(2 * POINTS)

    /**
     * Moves on to the next camera frame.
     *
     * @return a number for [onDetected]
     */
    fun onFrame(frame: CameraFrame, timeMillis: Long): Long {
        val turn = ImageTurn(frame.rotation, frame.isMirrored)
        val before = moment(number)
        if (turn != this.turn || before?.luma?.fits(frame) == false) reset()
        this.turn = turn
        number++
        val slot = (number % MOMENTS).toInt()
        val moment = moments[slot]?.takeIf { it.luma.fits(frame) } ?: Moment(LumaPyramid(frame.width, frame.height))
        moments[slot] = moment
        moment.luma.read(frame)
        moment.number = number
        lastFrameMillis = timeMillis
        val last = moment(number - 1)
        if (isFollowing && last != null) {
            follow(last.luma, moment.luma, points, speed)
            for (i in leftover.indices) leftover[i] *= LEFTOVER_PER_FRAME
        }
        points.copyInto(moment.points)
        return number
    }

    /**
     * Takes in the hands that were found in an earlier frame.
     *
     * @param frameNumber what [onFrame] returned for that frame
     * @return how far the fingertips had strayed until now, as a part of the longer side of the picture,
     * or null if there was nothing to compare
     */
    fun onDetected(hands: List<HandObservation>, frameNumber: Long): Float? {
        val newest = moment(number) ?: return null
        // It has gone from memory if the phone is extremely slow. The oldest one is the next best.
        val oldest = maxOf(frameNumber, number - MOMENTS + 1)
        val seenIn = moment(oldest) ?: return null
        val found = pair(hands, newest.luma)
        if (found == null) {
            missedDetections++
            // Slow phones take long for a single detection, so time alone does not tell.
            if (missedDetections >= DETECTIONS_TO_LOSE && lastFrameMillis - lastSeenMillis > HOLD_MILLIS) lose()
            return null
        }
        missedDetections = 0
        lastSeenMillis = lastFrameMillis
        if (isFollowing) inOrder(found, seenIn.points)
        val foundSpeed = speed.copyOf()
        for (next in oldest + 1..number) {
            val from = moment(next - 1) ?: break
            val to = moment(next) ?: break
            follow(from.luma, to.luma, found, foundSpeed)
        }
        val strayed = if (isFollowing) correct(found, newest.luma.longSide()) else null
        if (strayed == null) found.copyInto(points)
        foundSpeed.copyInto(speed)
        points.copyInto(newest.points)
        isFollowing = true
        return strayed
    }

    /** Null while there are fewer than two hands. */
    fun frame(viewAspect: Float): HandFrame? {
        val luma = moment(number)?.luma
        if (!isFollowing || luma == null) return null
        val sensorAspect = luma.width / luma.height.toFloat()
        val imageAspect = if (turn.isSideways) 1 / sensorAspect else sensorAspect
        // The view crops the image at the sides or at the top and bottom.
        val visibleWidth = minOf(1f, viewAspect / imageAspect)
        val visibleHeight = minOf(1f, imageAspect / viewAspect)
        fun view(point: Int): ViewPoint {
            val speedX = speed[2 * point]
            val speedY = speed[2 * point + 1]
            // Looking ahead makes a hand that is held still tremble, so only do it for one that moves.
            val ahead = (1 - STILL / hypot(speedX, speedY).coerceAtLeast(STILL)) * FRAMES_AHEAD
            val x = points[2 * point] + leftover[2 * point] + speedX * ahead
            val y = points[2 * point + 1] + leftover[2 * point + 1] + speedY * ahead
            val upright = turn.toUpright((x + 0.5f) / luma.width, (y + 0.5f) / luma.height)
            return ViewPoint(
                x = (upright.x - 0.5f) / visibleWidth + 0.5f,
                y = (upright.y - 0.5f) / visibleHeight + 0.5f
            )
        }
        fun tips(hand: Int) = Fingertips(
            index = view(hand * POINTS_PER_HAND + INDEX_TIP),
            thumb = view(hand * POINTS_PER_HAND + THUMB_TIP)
        )
        return HandFrame(tips(0), tips(1), lastFrameMillis)
    }

    fun reset() {
        lose()
        moments.forEach { it?.number = -1 }
    }

    private fun lose() {
        isFollowing = false
        missedDetections = 0
        speed.fill(0f)
        leftover.fill(0f)
    }

    private fun moment(number: Long): Moment? =
        if (number < 0) null else moments[(number % MOMENTS).toInt()]?.takeIf { it.number == number }

    private fun LumaPyramid.longSide() = maxOf(width, height)

    /** Moves all fingers from one camera frame to the next. */
    private fun follow(from: LumaPyramid, to: LumaPyramid, points: FloatArray, speed: FloatArray) {
        for (finger in 0 until 2 * FINGERS_PER_HAND) {
            val start = finger / 2 * POINTS_PER_HAND + if (finger % 2 == 0) 0 else THUMB_POINTS
            val count = if (finger % 2 == 0) THUMB_POINTS else INDEX_POINTS
            followFinger(from, to, points, speed, start, count)
        }
    }

    private fun followFinger(
        from: LumaPyramid,
        to: LumaPyramid,
        points: FloatArray,
        speed: FloatArray,
        start: Int,
        count: Int
    ) {
        for (point in start until start + count) {
            isReliable[point] = flow.follow(
                from, to, points[2 * point], points[2 * point + 1], speed[2 * point], speed[2 * point + 1]
            )
            moved[2 * point] = flow.moveX
            moved[2 * point + 1] = flow.moveY
        }
        for (point in start until start + count) {
            if (!isReliable[point]) {
                val nearest = (start until start + count).filter { isReliable[it] }.minByOrNull { abs(it - point) }
                moved[2 * point] = nearest?.let { moved[2 * it] } ?: (speed[2 * point] * LOST_SPEED)
                moved[2 * point + 1] = nearest?.let { moved[2 * it + 1] } ?: (speed[2 * point + 1] * LOST_SPEED)
            }
        }
        for (i in 2 * start until 2 * (start + count)) {
            points[i] += moved[i]
            speed[i] += (moved[i] - speed[i]) * SPEED_PART
        }
    }

    /** Detections shake a little and following does not, so meet in between, unless they are far apart. */
    private fun correct(found: FloatArray, longSide: Int): Float {
        var sum = 0f
        for (point in 0 until POINTS) {
            val dx = found[2 * point] - points[2 * point]
            val dy = found[2 * point + 1] - points[2 * point + 1]
            val distance = hypot(dx, dy) / longSide
            val trust = (MIN_TRUST + distance * TRUST_PER_DISTANCE).coerceAtMost(1f)
            points[2 * point] += dx * trust
            points[2 * point + 1] += dy * trust
            leftover[2 * point] -= dx * trust
            leftover[2 * point + 1] -= dy * trust
            if (point % POINTS_PER_HAND == INDEX_TIP || point % POINTS_PER_HAND == THUMB_TIP) sum += distance
        }
        return sum / CORNERS
    }

    /** The detector sometimes finds one hand twice. */
    private fun pair(hands: List<HandObservation>, luma: LumaPyramid): FloatArray? {
        fun x(hand: HandObservation, point: Int) =
            turn.toSensor(hand.points[point].x, hand.points[point].y).x * luma.width - 0.5f
        fun y(hand: HandObservation, point: Int) =
            turn.toSensor(hand.points[point].x, hand.points[point].y).y * luma.height - 0.5f
        fun palmX(hand: HandObservation) = (x(hand, HandPoint.WRIST) + x(hand, HandPoint.MIDDLE_BASE)) / 2
        fun palmY(hand: HandObservation) = (y(hand, HandPoint.WRIST) + y(hand, HandPoint.MIDDLE_BASE)) / 2
        fun palmSize(hand: HandObservation) = hypot(
            x(hand, HandPoint.WRIST) - x(hand, HandPoint.MIDDLE_BASE),
            y(hand, HandPoint.WRIST) - y(hand, HandPoint.MIDDLE_BASE)
        )
        val first = hands.firstOrNull() ?: return null
        val second = hands.drop(1).firstOrNull {
            hypot(palmX(it) - palmX(first), palmY(it) - palmY(first)) >=
                SAME_HAND * maxOf(palmSize(it), palmSize(first))
        } ?: return null
        val found = FloatArray(2 * POINTS)
        listOf(first, second).forEachIndexed { hand, observation ->
            FOLLOWED.forEachIndexed { index, point ->
                val at = 2 * (hand * POINTS_PER_HAND + index)
                found[at] = x(observation, point)
                found[at + 1] = y(observation, point)
            }
        }
        return found
    }

    /** Detections come in any order. Each hand keeps the place it had before. */
    private fun inOrder(found: FloatArray, before: FloatArray) {
        val half = found.size / 2
        var asIs = 0f
        var swapped = 0f
        for (i in found.indices) {
            asIs += (found[i] - before[i]).let { it * it }
            swapped += (found[(i + half) % found.size] - before[i]).let { it * it }
        }
        if (asIs <= swapped) return
        val first = found.copyOfRange(0, half)
        found.copyInto(found, 0, half, found.size)
        first.copyInto(found, half)
    }

    private companion object {
        /** The joints of a thumb, then those of an index finger, both towards the tip. */
        val FOLLOWED = listOf(2, 3, HandPoint.THUMB_TIP, HandPoint.INDEX_BASE, 6, 7, HandPoint.INDEX_TIP)
        const val THUMB_POINTS = 3
        const val INDEX_POINTS = 4
        const val POINTS_PER_HAND = THUMB_POINTS + INDEX_POINTS
        const val THUMB_TIP = 2
        const val INDEX_TIP = 6
        const val FINGERS_PER_HAND = 2
        const val POINTS = 2 * POINTS_PER_HAND
        const val CORNERS = 4

        /** The camera frames to remember: 0.8 seconds at 30 a second. */
        const val MOMENTS = 24

        const val HOLD_MILLIS = 300L
        const val DETECTIONS_TO_LOSE = 3

        const val MIN_TRUST = 0.3f
        const val TRUST_PER_DISTANCE = 20f
        const val LEFTOVER_PER_FRAME = 0.5f

        const val SPEED_PART = 0.5f

        /** A finger that cannot be seen goes on for a while, slowing down. */
        const val LOST_SPEED = 0.8f

        /** The screen already shows the next camera frame when the result for this one is ready. */
        const val FRAMES_AHEAD = 1f

        /** Pixels per frame. */
        const val STILL = 0.7f

        /** In palm lengths. */
        const val SAME_HAND = 0.35f
    }
}
