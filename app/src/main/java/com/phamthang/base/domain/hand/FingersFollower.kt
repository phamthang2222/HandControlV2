package com.phamthang.base.domain.hand

import com.phamthang.base.domain.character.Finger
import com.phamthang.base.domain.character.Hand
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Follows all fingertips of up to two hands from one camera frame to the next.
 *
 * It works like [HandsFollower], but every finger goes its own way, and it does not need a gesture.
 *
 * Not thread-safe: call it from one thread.
 */
class FingersFollower @Inject constructor() {

    /** One hand. Its points are in pixels of the luma image: x and y in turn. */
    private class Slot {
        /** 0 while there is no hand. */
        var number = 0
        var points = FloatArray(2 * POINTS)

        /** How far each point moves per frame, which is a good guess for the next one. */
        var speed = FloatArray(2 * POINTS)

        /** What is left of the last correction. It fades, because a jump would be visible. */
        val leftover = FloatArray(2 * POINTS)
        val isStraight = BooleanArray(FINGERS)

        /** When each finger was last seen stretched out. */
        val straightMillis = LongArray(FINGERS)
        var size = 0f
        var wantedSize = 0f

        /** Below 0 for a left hand. Single detections are wrong now and then. */
        var side = 0
        var missedDetections = 0
        var lastSeenMillis = 0L
    }

    /** A detected hand, moved on to the newest frame. */
    private class Found(val hand: HandObservation, val points: FloatArray, val speed: FloatArray)

    private val frames = RecentFrames()
    private val flow = PointFlow()
    private val moved = FloatArray(2 * POINTS)
    private val isReliable = BooleanArray(POINTS)
    private val sorted = FloatArray(PALM_POINTS)
    private val slots = List(HandsTracker.MAX_HANDS) { Slot() }
    private var lastNumber = 0
    private var lastFrameMillis = 0L

    /**
     * Moves on to the next camera frame.
     *
     * @return a number for [onDetected]
     */
    fun onFrame(frame: CameraFrame, timeMillis: Long): Long {
        if (!frames.add(frame)) lose()
        lastFrameMillis = timeMillis
        val before = frames[frames.number - 1]
        val now = frames.newest
        if (before == null || now == null) return frames.number
        for (slot in slots) {
            if (slot.number == 0) continue
            follow(before, now, slot.points, slot.speed)
            for (i in slot.leftover.indices) slot.leftover[i] *= LEFTOVER_PER_FRAME
            slot.size += (slot.wantedSize - slot.size) * SIZE_PER_FRAME
        }
        return frames.number
    }

    /**
     * Takes in the hands that were found in an earlier frame.
     *
     * @param frameNumber what [onFrame] returned for that frame
     */
    fun onDetected(hands: List<HandObservation>, frameNumber: Long, viewAspect: Float) {
        val newest = frames.newest ?: return
        // It has gone from memory if the phone is extremely slow. The oldest one is the next best.
        val oldest = frames.nearest(frameNumber)
        // It is from before the camera was turned or switched.
        if (frames[oldest] == null) return
        val window = ViewWindow(newest, frames.turn, viewAspect)
        val found = mutableListOf<Found>()
        for (hand in hands) {
            val points = FloatArray(2 * POINTS)
            FOLLOWED.forEachIndexed { index, point ->
                window.uprightToLuma(hand.points[point].x, hand.points[point].y, points, 2 * index)
            }
            // The detector sometimes finds one hand twice.
            if (found.size < slots.size && found.none { distance(it.points, points) < SAME_HAND * palm(points) }) {
                found += Found(hand, points, FloatArray(2 * POINTS))
            }
        }
        val before = slots.filter { it.number != 0 }
        for (one in found) {
            // The hand that it probably is has a good guess for where to look.
            before.minByOrNull { distance(it.points, one.points) }?.speed?.copyInto(one.speed)
            for (next in oldest + 1..frames.number) {
                follow(frames[next - 1] ?: break, frames[next] ?: break, one.points, one.speed)
            }
        }
        assign(before, found, window)
        settleSides()
    }

    /** Detections come in any order. Each one goes to the hand that is nearest to it. */
    private fun assign(before: List<Slot>, found: List<Found>, window: ViewWindow) {
        val free = found.toMutableList()
        val waiting = before.toMutableList()
        while (free.isNotEmpty() && waiting.isNotEmpty()) {
            val (slot, one) = waiting.flatMap { slot -> free.map { slot to it } }
                .minBy { (slot, one) -> distance(slot.points, one.points) }
            if (distance(slot.points, one.points) > MAX_STRAY * palm(one.points)) break
            slot.update(one, window, isNew = false)
            waiting -= slot
            free -= one
        }
        for (slot in waiting) {
            slot.missedDetections++
            // Slow phones take long for a single detection, so time alone does not tell.
            val isGone = slot.missedDetections >= DETECTIONS_TO_LOSE && lastFrameMillis - slot.lastSeenMillis > HOLD_MILLIS
            // Another hand has come into view, so do not keep its place for this one.
            if (isGone || free.size > slots.count { it.number == 0 }) slot.number = 0
        }
        for (one in free) slots.firstOrNull { it.number == 0 }?.update(one, window, isNew = true)
    }

    private fun Slot.update(found: Found, window: ViewWindow, isNew: Boolean) {
        missedDetections = 0
        lastSeenMillis = lastFrameMillis
        // All in units of the image height, to the right, up and towards the viewer.
        val aspect = window.imageAspect
        val space = found.hand.points.map { Vec3(it.x * aspect, -it.y, -it.z * aspect) }
        // The length in 3D, so tilting the hand does not make the palm look shorter.
        wantedSize = (space[HandPoint.MIDDLE_BASE] - space[HandPoint.WRIST]).length / window.visibleHeight
        if (isNew) {
            number = ++lastNumber
            size = wantedSize
            side = 0
            points = found.points
            leftover.fill(0f)
            isStraight.fill(false)
            straightMillis.fill(NEVER)
        } else {
            correct(found.points, window.luma.longSide())
        }
        speed = found.speed
        for (finger in 0 until FINGERS) {
            isStraight[finger] = if (finger == 0) {
                isThumbSpread(space, isStraight[finger])
            } else {
                isFingerStraight(space, HandPoint.FINGERS[finger - 1], isStraight[finger])
            }
            if (isStraight[finger]) straightMillis[finger] = lastFrameMillis
        }
        val vote = when (found.hand.looksLike) {
            Hand.LEFT -> -1
            Hand.RIGHT -> 1
            null -> 0
        }
        side = (side + if (frames.turn.isMirrored) -vote else vote).coerceIn(-MAX_VOTES, MAX_VOTES)
    }

    /** Two hands in view belong to one person, so if both look like the same one, the less certain is the other. */
    private fun settleSides() {
        val (first, second) = slots
        if (first.number == 0 || second.number == 0 || first.isLeft() != second.isLeft()) return
        val lessCertain = if (abs(first.side) < abs(second.side)) first else second
        lessCertain.side = if (lessCertain.isLeft()) 1 else -1
    }

    private fun Slot.isLeft() = side < 0

    /** Where the fingers are in the newest frame. */
    fun fingers(viewAspect: Float): SeenFingers {
        val luma = frames.newest ?: return SeenFingers(emptyList(), lastFrameMillis)
        val window = ViewWindow(luma, frames.turn, viewAspect)
        val hands = slots.filter { it.number != 0 }.map { slot ->
            HandFingers(
                number = slot.number,
                hand = if (slot.isLeft()) Hand.LEFT else Hand.RIGHT,
                size = slot.size,
                palm = slot.palmIn(window),
                tips = Finger.entries.map { finger ->
                    Fingertip(
                        finger = finger,
                        place = slot.view(tipOf(finger.ordinal), window),
                        isRaised = lastFrameMillis - slot.straightMillis[finger.ordinal] <= BEND_MILLIS ||
                            slot.isStraight[finger.ordinal]
                    )
                }
            )
        }
        return SeenFingers(hands, lastFrameMillis)
    }

    fun reset() {
        lose()
        frames.clear()
    }

    private fun lose() = slots.forEach { it.number = 0 }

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
        val palmX = middleOf(axis = 0) ?: (speed[0] * LOST_SPEED)
        val palmY = middleOf(axis = 1) ?: (speed[1] * LOST_SPEED)
        val reach = palm(points) * MAX_BEND
        fun isLost(point: Int) =
            !isReliable[point] || abs(moved[2 * point] - palmX) + abs(moved[2 * point + 1] - palmY) > reach
        for (finger in 0 until FINGERS) {
            val tip = tipOf(finger)
            val joint = tip - 1
            val isJointLost = isLost(joint)
            // A lost tip goes with the joint below it, and a lost joint goes with the palm.
            if (isJointLost) move(joint, palmX, palmY)
            if (isLost(tip)) move(tip, moved[2 * joint], moved[2 * joint + 1])
        }
        for (point in 0 until PALM_POINTS) move(point, palmX, palmY)
        for (i in points.indices) {
            points[i] += moved[i]
            speed[i] += (moved[i] - speed[i]) * SPEED_PART
        }
    }

    private fun move(point: Int, x: Float, y: Float) {
        moved[2 * point] = x
        moved[2 * point + 1] = y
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

    private fun Slot.view(point: Int, window: ViewWindow): ViewPoint {
        val speedX = speed[2 * point]
        val speedY = speed[2 * point + 1]
        // Looking ahead makes a hand that is held still tremble, so only do it for one that moves.
        val ahead = (1 - STILL / hypot(speedX, speedY).coerceAtLeast(STILL)) * FRAMES_AHEAD
        return window.toView(
            points[2 * point] + leftover[2 * point] + speedX * ahead,
            points[2 * point + 1] + leftover[2 * point + 1] + speedY * ahead
        )
    }

    private fun Slot.palmIn(window: ViewWindow): ViewPoint {
        val wrist = view(WRIST, window)
        val base = view(MIDDLE_BASE, window)
        return ViewPoint(
            wrist.x + (base.x - wrist.x) * PALM_PLACE,
            wrist.y + (base.y - wrist.y) * PALM_PLACE
        )
    }

    /** Between the middles of two palms. */
    private fun distance(first: FloatArray, second: FloatArray) = hypot(
        (first[2 * WRIST] + first[2 * MIDDLE_BASE] - second[2 * WRIST] - second[2 * MIDDLE_BASE]) / 2,
        (first[2 * WRIST + 1] + first[2 * MIDDLE_BASE + 1] - second[2 * WRIST + 1] - second[2 * MIDDLE_BASE + 1]) / 2
    )

    private fun palm(points: FloatArray) = hypot(
        points[2 * WRIST] - points[2 * MIDDLE_BASE], points[2 * WRIST + 1] - points[2 * MIDDLE_BASE + 1]
    )

    private companion object {
        // The points of the palm come first, and then a joint and the tip of each finger.
        const val WRIST = 0
        const val MIDDLE_BASE = 2
        const val PALM_POINTS = 4

        /** On the way from the wrist to the middle finger, from 0 to 1. */
        const val PALM_PLACE = 0.65f
        const val FINGERS = 5
        const val POINTS = PALM_POINTS + 2 * FINGERS
        val FOLLOWED = listOf(HandPoint.WRIST, HandPoint.INDEX_BASE, HandPoint.MIDDLE_BASE, HandPoint.LITTLE_BASE) +
            (listOf(HandPoint.THUMB_BASE) + HandPoint.FINGERS).flatMap { listOf(it + 2, it + 3) }

        fun tipOf(finger: Int) = PALM_POINTS + 2 * finger + 1

        /** In palm lengths. */
        const val SAME_HAND = 0.35f

        /** A detection further away than this from where a hand should be is another hand. In palm lengths. */
        const val MAX_STRAY = 1.5f

        const val HOLD_MILLIS = 300L
        const val DETECTIONS_TO_LOSE = 3

        /** Fast movements blur the fingers, so they count as bent only after a moment. */
        const val BEND_MILLIS = 150L
        const val NEVER = Long.MIN_VALUE / 2

        const val MAX_VOTES = 6

        /** A fingertip moves no further than this against the palm in one frame, in parts of the palm. */
        const val MAX_BEND = 0.5f

        const val MIN_TRUST = 0.3f
        const val TRUST_PER_DISTANCE = 20f
        const val LEFTOVER_PER_FRAME = 0.6f
        const val SIZE_PER_FRAME = 0.25f
        const val SPEED_PART = 0.5f

        /** A hand that cannot be seen goes on for a while, slowing down. */
        const val LOST_SPEED = 0.8f

        /** The screen already shows the next camera frame when the result for this one is ready. */
        const val FRAMES_AHEAD = 1f

        /** Pixels per frame. */
        const val STILL = 0.7f
    }
}
