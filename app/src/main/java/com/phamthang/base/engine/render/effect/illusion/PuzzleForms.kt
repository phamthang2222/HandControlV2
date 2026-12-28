package com.phamthang.base.engine.render.effect.illusion

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.EffectForm
import com.phamthang.base.engine.render.effect.EffectFrame
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.Presence
import com.phamthang.base.engine.render.effect.TWO_PI
import com.phamthang.base.engine.render.effect.camera.MeshPoint
import com.phamthang.base.engine.render.effect.camera.curve
import com.phamthang.base.engine.render.effect.camera.drawnFloaters
import com.phamthang.base.engine.render.effect.camera.facet
import com.phamthang.base.engine.render.effect.camera.frame
import com.phamthang.base.engine.render.effect.camera.pointing
import com.phamthang.base.engine.render.effect.camera.turned
import com.phamthang.base.engine.render.effect.direction
import com.phamthang.base.engine.render.effect.ease
import com.phamthang.base.engine.render.effect.shared.ChargedForm
import com.phamthang.base.engine.render.effect.shared.Drift
import com.phamthang.base.engine.render.effect.shared.FistStyle
import com.phamthang.base.engine.render.effect.shared.Floater
import com.phamthang.base.engine.render.effect.shared.LightBatch
import com.phamthang.base.engine.render.effect.shared.LightColor
import com.phamthang.base.engine.render.effect.shared.LinePoint
import com.phamthang.base.engine.render.effect.shared.Orbit
import com.phamthang.base.engine.render.effect.shared.Outline
import com.phamthang.base.engine.render.effect.shared.Stream
import com.phamthang.base.engine.render.effect.shared.halo
import com.phamthang.base.engine.render.effect.shared.overFingers
import com.phamthang.base.engine.render.effect.shared.overIndex
import com.phamthang.base.engine.render.effect.shared.ring
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/** Turns the camera image into a sliding puzzle: tiles flip, swap places, and are put right again. */
fun puzzleForms(random: Random = Random.Default): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to FlippingTile(),
    HandGesture.TWO_FINGERS to SwappedTiles(),
    HandGesture.OPEN_PALM to SlidingBoard(random),
    HandGesture.FIST to MixedUpScreen(random)
)

private val TANGERINE = LightColor(1f, 0.42f, 0.06f)
private val JADE = LightColor(0.08f, 0.95f, 0.55f)
private val VIOLET = LightColor(0.5f, 0.22f, 1f)
private val CANDY = listOf(TANGERINE, JADE, VIOLET)

/** A tile with cut corners, so that it looks like a playing piece. */
private fun tile(half: Float, turn: Float = 0f, flat: Float = 1f): List<Vec3> {
    val cut = half * 0.72f
    return listOf(
        Vec3(-cut, -half, 0f), Vec3(cut, -half, 0f), Vec3(half, -cut, 0f), Vec3(half, cut, 0f),
        Vec3(cut, half, 0f), Vec3(-cut, half, 0f), Vec3(-half, cut, 0f), Vec3(-half, -cut, 0f)
    ).map { Vec3(it.x * flat, it.y, 0f).turned(turn) }
}

/** The knobs that join it to its neighbours. */
private fun LightBatch.knobs(center: Vec3, half: Float, turn: Float, color: LightColor, brightness: Float) = repeat(4) { side ->
    val at = center + direction(side * TWO_PI / 4 + turn, half)
    ring(at, half * 0.2f, half * 0.035f, color, 1.2f * brightness, heat = 0.3f)
}

private class FlippingTile : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.35f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val center = hand.overIndex(0.72f)
        val turn = 0.14f * sin(frame.time * 1.7f)
        val half = hand.size * 0.5f * glow
        // Rests on each side for a while, and then flips over.
        val beat = frame.time * 0.7f
        val angle = (beat.toInt() + ease(((beat.mod(1f) - 0.55f) / 0.45f).coerceIn(0f, 1f))) * PI.toFloat()
        val flat = cos(angle)
        frame.camera.shadow(center - hand.pointing * (half * 0.18f), half * 1.75f, 0.45f * glow, soft = 0.45f)
        // The front magnifies what is behind, and the back shows it small and upside down.
        frame.camera.facet(
            center, tile(half, turn, maxOf(0.04f, kotlin.math.abs(flat))), zoom = if (flat > 0f) 0.55f else 2.6f,
            turn = if (flat > 0f) 0f else PI.toFloat(), shade = 1.05f + 0.25f * (1f - kotlin.math.abs(flat))
        )
        val color = if (flat > 0f) TANGERINE else VIOLET
        lights.frame(center, tile(half, turn, flat), hand.size * 0.035f, color, 1.7f * glow)
        lights.knobs(center, half, turn, color, glow * kotlin.math.abs(flat))
        repeat(12) { step ->
            val way = (step / 12f + frame.time * 0.25f).mod(1f)
            val at = center + squarePath(way) * (half * 1.45f)
            lights.spot(at.x, at.y, hand.size * 0.05f, CANDY[step % 3], 1.7f * glow, heat = 0.8f)
        }
    }
}

/** A place on the edge of a square that reaches from -1 to 1. */
private fun squarePath(way: Float): Vec3 {
    val side = way.mod(1f) * 4f
    val on = side % 1f * 2f - 1f
    return when (side.toInt()) {
        0 -> Vec3(on, 1f, 0f)
        1 -> Vec3(1f, -on, 0f)
        2 -> Vec3(-on, -1f, 0f)
        else -> Vec3(-1f, on, 0f)
    }
}

/** Two tiles next to the fingertips. Each shows what is behind the other one, and at times they trade places. */
private class SwappedTiles : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.35f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val apart = hand.indexTip - hand.middleTip
        val side = (Vec3(apart.x, apart.y, 0f).normalizedOrNull() ?: Vec3(1f, 0f, 0f)) * (hand.size * 0.82f)
        val middle = hand.overFingers(0.85f)
        val beat = frame.time * 0.55f
        val turn = (beat.toInt() + ease(((beat.mod(1f) - 0.5f) * 2f).coerceIn(0f, 1f))) * PI.toFloat()
        val half = hand.size * 0.5f * glow
        for ((index, sign) in listOf(1f, -1f).withIndex()) {
            val home = middle + side * sign
            val arm = side.turned(turn) * sign
            val at = middle + Vec3(arm.x, arm.y * 0.62f, 0f)
            val color = if (index == 0) TANGERINE else JADE
            frame.camera.shadow(at, half * 1.6f, 0.4f * glow, soft = 0.4f)
            frame.camera.facet(at, tile(half), from = middle * 2f - home, zoom = 0.85f, shade = 1.08f)
            lights.frame(at, tile(half), hand.size * 0.032f, color, 1.7f * glow)
            lights.knobs(at, half, 0f, color, glow)
            lights.curve(20) { part ->
                val way = side.turned(part * PI.toFloat() + 0.2f) * sign * 1.5f
                val dash = if ((part * 20f + frame.time * 6f).mod(2f) < 1f) 1f else 0.15f
                LinePoint(middle.x + way.x, middle.y + way.y * 0.75f, hand.size * 0.025f, color, 1.3f * glow * dash, heat = 0.4f * dash)
            }
        }
    }
}

/** Which tile lies where. Two of them trade places from time to time. */
private class Board(private val random: Random, private val count: Int, private val neighbours: (Int, Int) -> Boolean) {

    private val shown = IntArray(count) { it }
    private var pair: Pair<Int, Int>? = null
    private var progress = 0f

    /** Lets the next two trade places. [pace] is how many times in a second. */
    fun update(step: Float, pace: Float) {
        progress += step * pace
        if (progress < 1f) return
        pair?.let { (one, other) -> shown[one] = shown[other].also { shown[other] = shown[one] } }
        progress = 0f
        val one = random.nextInt(count)
        pair = (0 until count).filter { it != one && neighbours(one, it) }.randomOrNull(random)?.let { one to it }
    }

    fun reset() {
        shown.indices.forEach { shown[it] = it }
        pair = null
        progress = 0f
    }

    /** Which part of the picture lies on a place. */
    fun pictureOn(place: Int) = shown[place]

    /** Where the tile of a place is now, as the other place and the part of the way to it. */
    fun way(place: Int): Pair<Int, Float> {
        val (one, other) = pair ?: return place to 0f
        return when (place) {
            one -> other to ease(progress)
            other -> one to ease(progress)
            else -> place to 0f
        }
    }
}

/** A round board of tiles in front of the palm that never comes to rest. */
private class SlidingBoard(random: Random) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.6f)
    private val seats = (0 until SIDE * SIDE).map { Vec3(it % SIDE - (SIDE - 1) / 2f, it / SIDE - (SIDE - 1) / 2f, 0f) }
        .filter { hypot(it.x, it.y) < SIDE * 0.56f }
    private val board = Board(random, seats.size) { one, other -> (seats[one] - seats[other]).length < 1.1f }

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return board.reset()
        board.update(frame.step, pace = 3.2f)
        val cell = hand.size * 0.66f
        val turn = 0.1f * sin(frame.time * 0.8f)
        fun place(seat: Vec3) = hand.center + seat.turned(turn) * cell
        // Tiles on the move go on top.
        for (index in seats.indices.sortedBy { board.way(it).second }) {
            val seat = seats[index]
            val shown = ease((presence.glow * 2.4f - seat.length * 0.45f).coerceIn(0f, 1f))
            if (shown == 0f) continue
            val (to, part) = board.way(index)
            val lift = sin(part * PI.toFloat())
            val at = place(seat + (seats[to] - seat) * part)
            val picture = seats[board.pictureOn(index)]
            val shape = tile(cell * 0.47f * shown * (1f + 0.18f * lift), turn)
            val color = CANDY[board.pictureOn(index) % 3]
            if (lift > 0.05f) frame.camera.shadow(at, cell * 0.95f, 0.5f * lift, soft = 0.4f)
            frame.camera.facet(at, shape, from = place(picture), zoom = 1.05f, turn = 0f, shade = 1f + 0.22f * lift)
            lights.frame(at, shape, hand.size * (0.014f + 0.016f * lift), color, (0.75f + 1.2f * lift) * presence.glow)
        }
        val reach = cell * SIDE * 0.66f * ease(presence.glow)
        for (arc in 0 until 3) lights.curve(26) { part ->
            val angle = arc * TWO_PI / 3 + part * 1.75f + frame.time * 0.7f
            val at = hand.center + direction(angle, reach)
            LinePoint(at.x, at.y, hand.size * 0.05f * sin(part * PI.toFloat()) + 0.002f, CANDY[arc], 1.6f * presence.glow, heat = 0.4f)
        }
        lights.ring(hand.center, reach * 1.08f, hand.size * 0.014f, JADE, 0.8f * presence.glow)
    }

    private companion object {
        const val SIDE = 5
    }
}

/** Squares of light that hop in along right angles. */
private val BLOCKS = FistStyle(
    colors = TANGERINE to VIOLET,
    stream = Stream(perSecond = 22f, seconds = 1.1f, tail = 0.16f, points = 8, halfWidth = 0.05f) { progress, mote ->
        val start = squarePath(mote.a) * 3.4f
        // First along one axis, then along the other.
        val first = ease(minOf(1f, progress * 2f))
        val second = ease((progress * 2f - 1f).coerceIn(0f, 1f))
        if (mote.b < 0.5f) Vec3(start.x * (1f - first), start.y * (1f - second), 0f) else Vec3(start.x * (1f - second), start.y * (1f - first), 0f)
    },
    outline = Outline.polygon(4)
)

/** The fuller the fist, the more tiles of the whole screen are mixed up. Opening it flips all of them back. */
private class MixedUpScreen(private val random: Random) : ChargedForm(
    random, BLOCKS, drawnFloaters(10, random, Drift(size = 0.32f, rock = 0.5f, sway = 0.25f, bob = 0.25f, pace = 1f, gather = Orbit.WHEEL))
) {
    private val board = Board(random, COLUMNS * ROWS) { _, _ -> true }
    private var isMixed = false
    private var level = 0f

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        if (!isMixed) board.reset()
        isMixed = true
        level = full
        board.update(frame.step, pace = 5f + 13f * full)
        draw(frame, hand, lights, glow = (0.4f + 0.6f * full) * glow) { 1f }
        val shape = tile(hand.size * (0.7f + 0.2f * full) * glow, phase * 0.9f)
        lights.halo(hand.center, hand.size * 0.9f, VIOLET, 0.8f * glow)
        lights.frame(hand.center, shape, hand.size * 0.05f, TANGERINE, 1.7f * glow)
        lights.frame(hand.center, shape.map { it.turned(-phase * 1.8f) * 1.25f }, hand.size * 0.04f, JADE, 1.5f * glow)
        lights.knobs(hand.center, hand.size * 0.8f, phase * 0.9f, TANGERINE, glow)
    }

    /** @param flip from 1 for a tile that lies flat, over 0 where it stands on its edge, to -1 for its other side */
    private fun draw(frame: EffectFrame, hand: HandInSpace, lights: LightBatch, glow: Float, flip: (Vec3) -> Float) {
        val cellX = frame.space.width / COLUMNS
        val cellY = frame.space.height / ROWS
        fun place(index: Int) = Vec3((index % COLUMNS + 0.5f) * cellX - frame.space.width / 2, (index / COLUMNS + 0.5f) * cellY - frame.space.height / 2, 0f)
        for (index in (0 until COLUMNS * ROWS).sortedBy { board.way(it).second }) {
            val home = place(index)
            val side = flip(home)
            val (to, part) = board.way(index)
            val picture = board.pictureOn(index)
            if (side < 0f) continue
            if (picture == index && part == 0f && side == 1f) continue
            val lift = sin(part * PI.toFloat())
            val at = home + (place(to) - home) * part
            val far = 1f + 0.15f * lift
            val shape = listOf(Vec3(-1f, -1f, 0f), Vec3(1f, -1f, 0f), Vec3(1f, 1f, 0f), Vec3(-1f, 1f, 0f))
                .map { Vec3(it.x * cellX * 0.49f * side * far, it.y * cellY * 0.49f * far, 0f) }
            val from = place(picture)
            frame.camera.piece(shape.map { MeshPoint(at.x + it.x, at.y + it.y, from.x + it.x / (side * far).coerceAtLeast(0.05f), from.y + it.y / far, 0.92f + 0.3f * lift + 0.5f * (1f - side)) })
            lights.frame(at, shape, hand.size * (0.012f + 0.02f * lift), CANDY[picture % 3], (0.5f + 1.3f * lift + 1.4f * (1f - side)) * glow)
        }
    }

    override fun hideCharge() = Unit

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEachIndexed { index, it ->
        val turn = 0.4f * sin(frame.time * 0.9f + index)
        val flat = cos(frame.time * (0.8f + 0.5f * it.share) + index)
        val half = it.radius * 0.9f * ease(it.glow)
        frame.camera.shadow(it.center, half * 1.6f, 0.4f * it.glow, soft = 0.45f)
        frame.camera.facet(it.center, tile(half, turn, maxOf(0.06f, kotlin.math.abs(flat))), zoom = 2.2f, shade = 1.1f)
        lights.frame(it.center, tile(half, turn, flat), it.radius * 0.08f, CANDY[index % 3], 1.7f * it.glow)
        lights.knobs(it.center, half, turn, CANDY[index % 3], it.glow * kotlin.math.abs(flat))
    }

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val reach = age * frame.space.height * 0.95f
        if (reach > frame.space.height * 1.25f) {
            isMixed = false
            return false
        }
        // A tile goes back once the wave has reached it.
        draw(frame, hand, lights, glow = 1f) { home ->
            1f - ((reach - (home - hand.center).length) / (hand.size * 2f)).coerceIn(0f, 1f) * 1.02f
        }
        return true
    }

    private companion object {
        const val COLUMNS = 5
        const val ROWS = 9
    }
}
