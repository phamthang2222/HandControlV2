package com.phamthang.base.engine.render.effect.shared

import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.EffectFrame
import com.phamthang.base.engine.render.effect.EffectModel
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.TWO_PI
import com.phamthang.base.engine.render.effect.ViewSpace
import com.phamthang.base.engine.render.effect.angle
import com.phamthang.base.engine.render.effect.approach
import com.phamthang.base.engine.render.effect.direction
import com.phamthang.base.engine.render.effect.ease
import com.phamthang.base.engine.render.effect.nearness
import com.phamthang.base.engine.render.effect.onScreen
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * How the shapes of [Floaters] move. Lengths are in palm lengths and times in seconds.
 *
 * @param size radius of the biggest ones
 * @param climb how fast they gain height while they float. Below 0 they sink.
 * @param sway how far they swing from side to side while they float
 * @param bob how far they swing up and down
 * @param pace how fast they swing
 * @param rock how far they lean over to each side, in radians
 * @param tumble how fast they turn around their own height, in radians per second. 0 keeps their front to the viewer.
 * @param circling how fast they go around the middle of the screen, in radians per second
 * @param exit how they leave in the end: they pick up speed upwards, or downwards below 0
 * @param stride moves them in steps of this length, or smoothly at 0
 * @param isAimed whether their top points at the fist that gathers them
 * @param isUpsideDown whether they float with their top down
 * @param speed how fast they play their animation
 * @param gather where a shape is around the fist, given its seat, how full the charge is from 0 to 1, and a
 *   time that runs faster as the charge fills
 */
class Drift(
    val size: Float,
    val climb: Float = 0f,
    val sway: Float = 0.12f,
    val bob: Float = 0.1f,
    val pace: Float = 1.3f,
    val rock: Float = 0.3f,
    val tumble: Float = 0f,
    val circling: Float = 0f,
    val exit: Float = 0f,
    val stride: Float = 0f,
    val isAimed: Boolean = false,
    val isUpsideDown: Boolean = false,
    val speed: Float = 1f,
    val gather: Gathering = Orbit.TILTED
)

typealias Gathering = (seat: Seat, full: Float, phase: Float) -> Vec3

/** The place of one shape in the round of all of them. */
class Seat(val number: Int, seats: Int) {
    /** The part of the round that comes before it, from 0 to 1. */
    val share = number / seats.toFloat()
}

/** Ways to circle a fist. They get closer as the charge fills. */
object Orbit {
    private fun reach(full: Float) = 2.5f - 1.1f * full

    /** All in one circle that is seen from the side. */
    val TILTED = tilted(height = 0.32f)

    /** @param height how round the circle looks, from 0 to 1 */
    fun tilted(height: Float, slant: Float = 0f): Gathering = { seat, full, phase ->
        val angle = seat.share * TWO_PI + phase * 1.1f
        val x = cos(angle) * reach(full)
        val y = -sin(angle) * reach(full) * height
        Vec3(x * cos(slant) - y * sin(slant), x * sin(slant) + y * cos(slant), sin(angle) * DEPTH)
    }

    /** All in one circle that faces the viewer. */
    val WHEEL: Gathering = { seat, full, phase ->
        direction(seat.share * TWO_PI + phase * 0.9f, reach(full))
    }

    /** Three circles that cross each other, like the shells of an atom. */
    val ATOM: Gathering = { seat, full, phase ->
        val shell = seat.number % SHELLS
        val angle = seat.share * TWO_PI + phase * 1.4f
        val slant = shell * PI.toFloat() / SHELLS + 0.3f
        val x = cos(angle) * reach(full)
        val y = sin(angle) * reach(full) * 0.3f
        Vec3(x * cos(slant) - y * sin(slant), x * sin(slant) + y * cos(slant), sin(angle) * DEPTH)
    }

    /** They wind upwards around the fist and start again at the bottom. */
    val COLUMN: Gathering = { seat, full, phase ->
        val rise = (seat.share + phase * 0.12f).mod(1f)
        val angle = rise * TWO_PI * 2f
        val radius = reach(full) * (1.05f - 0.55f * rise)
        Vec3(cos(angle) * radius, (rise - 0.5f) * 3.4f, sin(angle) * DEPTH)
    }

    /** Two arms that wind into the fist. */
    val SPIRAL: Gathering = { seat, full, phase ->
        val arm = seat.number % 2
        val radius = reach(full) * (0.75f + 0.5f * seat.share)
        val angle = arm * PI.toFloat() + seat.share * 2.6f - phase * 1.2f
        Vec3(cos(angle) * radius, sin(angle) * radius * 0.55f, sin(angle) * -DEPTH)
    }

    private const val SHELLS = 3
    private const val DEPTH = 0.55f
}

/** One of the [Floaters] as it was last drawn. */
class Floater(val model: EffectModel, internal val seat: Seat) {

    val share: Float get() = seat.share

    /** Where the viewer sees it. */
    var center = Vec3(0f, 0f, 0f)
        internal set
    var radius = 0f
        internal set

    /** 0 while it cannot be seen, and 1 when it is fully shown. */
    var glow = 0f
        internal set

    /** Time since the hand let it go, in seconds, or 0 while the hand holds it. */
    var age = 0f
        internal set

    internal var place = Vec3(0f, 0f, 0f)
    internal var speed = Vec3(0f, 0f, 0f)
    internal var home = Vec3(0f, 0f, 0f)
    internal var scale = 1f
    internal var turn = 0f
    internal var stay = 0f
    internal var aim = 0f
}

/**
 * Loose shapes that a fist gathers around itself. When it opens they fly out over the whole screen, and
 * float there for some seconds. A fist that closes in the meantime calls them back.
 */
class Floaters(models: List<EffectModel>, private val random: Random, private val drift: Drift) {

    private enum class State { AWAY, HELD, FREE, DROPPED }

    private val floaters = models.mapIndexed { index, model -> Floater(model, Seat(index, models.size)) }
    private var state = State.AWAY
    private var fist = Vec3(0f, 0f, 0f)
    private var size = 0f
    private var phase = 0f

    /** Those that can be seen. */
    val shown: List<Floater> get() = floaters.filter { it.glow > 0f }

    /** Lets all of them fly out of the hand. */
    fun release(hand: HandInSpace, space: ViewSpace) {
        state = State.FREE
        size = hand.size
        val homes = homes(space).shuffled(random)
        floaters.forEachIndexed { index, floater ->
            if (floater.glow == 0f) floater.place = hand.center
            floater.home = homes[index]
            floater.age = 0f
            floater.stay = SHORTEST_STAY + (LONGEST_STAY - SHORTEST_STAY) * random.nextFloat()
            val way = (floater.home - hand.center).normalizedOrNull() ?: Vec3(0f, 1f, 0f)
            val swirl = Vec3(-way.y, way.x, 0f)
            floater.speed = (way * 9f + swirl * 5f) * hand.size
        }
    }

    /**
     * Moves the shapes on and shows them.
     *
     * @param hand the fist while it is held, or null
     * @param level how full the charge is, from 0 to 1
     */
    fun update(frame: EffectFrame, hand: HandInSpace?, level: Float) {
        if (hand != null) {
            if (state != State.HELD) call(hand)
            fist = hand.center
            size = hand.size
        } else if (state == State.HELD) {
            state = State.DROPPED
        }
        if (state == State.AWAY) return
        phase += frame.step * (1f + 2.5f * level)
        for (floater in floaters) move(floater, frame, level)
        if (shown.isEmpty() && state != State.HELD) state = State.AWAY
    }

    /** The first time they come from afar. Those that still float are called back. */
    private fun call(hand: HandInSpace) {
        state = State.HELD
        floaters.forEach { floater ->
            floater.age = 0f
            if (floater.glow > 0f) return@forEach
            floater.place = hand.center + direction(floater.share * TWO_PI, hand.size * ENTRY)
            floater.speed = Vec3(0f, 0f, 0f)
            floater.scale = 0.75f + 0.25f * random.nextFloat()
            floater.turn = random.angle()
            floater.aim = 1f
        }
    }

    private fun move(floater: Floater, frame: EffectFrame, level: Float) {
        val isHeld = state == State.HELD
        if (!isHeld) floater.age += frame.step
        val isLeaving = state == State.FREE && floater.age > floater.stay
        val isWanted = when {
            !frame.isChosen || state == State.DROPPED -> false
            isHeld -> level >= floater.share * 0.7f
            else -> !isLeaving
        }
        val seconds = when {
            isWanted -> FADE_IN_SECONDS
            state == State.FREE && frame.isChosen -> LEAVE_SECONDS
            else -> DROP_SECONDS
        }
        floater.glow = approach(floater.glow, if (isWanted) 1f else 0f, frame.step / seconds)
        floater.aim = approach(floater.aim, if (isHeld) 1f else 0f, frame.step / 0.6f)
        if (floater.glow == 0f) return floater.model.hide()
        if (state != State.DROPPED) {
            val target = if (isHeld) fist + drift.gather(floater.seat, ease(level), phase) * size else floating(floater)
            pull(floater, target, if (isHeld) HOLD else FREE, frame.step)
        }
        show(floater, frame.time)
    }

    /** Where a shape floats. */
    private fun floating(floater: Floater): Vec3 {
        val age = floater.age
        val angle = drift.circling * age
        val home = Vec3(
            floater.home.x * cos(angle) - floater.home.y * sin(angle),
            floater.home.x * sin(angle) + floater.home.y * cos(angle), floater.home.z
        )
        val since = (age - floater.stay).coerceAtLeast(0f)
        return home + Vec3(
            drift.sway * sin(age * drift.pace + floater.turn),
            drift.climb * age + drift.bob * sin(age * drift.pace * 1.6f + floater.turn * 2f) + drift.exit * since * since,
            0f
        ) * size
    }

    /** Pulls a shape towards its target like a spring that does not swing back. Works for steps of any length. */
    private fun pull(floater: Floater, target: Vec3, strength: Float, step: Float) {
        val away = floater.place - target
        val push = (floater.speed + away * strength) * step
        val left = exp(-strength * step)
        floater.speed = (floater.speed - push * strength) * left
        floater.place = target + (away + push) * left
    }

    private fun show(floater: Floater, time: Float) {
        val place = if (drift.stride > 0f) floater.place.inSteps(drift.stride * size) else floater.place
        val seen = place.onScreen()
        val lean = drift.rock * sin(time * drift.pace * 1.2f + floater.turn) + if (drift.isUpsideDown) PI.toFloat() else 0f
        val rest = Vec3(-sin(lean), cos(lean), 0f)
        val aimed = if (drift.isAimed) (fist - floater.place).let { Vec3(it.x, it.y, 0f) }.normalizedOrNull() else null
        val aim = ease(floater.aim)
        val up = if (aimed == null) rest else (rest * (1f - aim) + aimed * aim).normalizedOrNull() ?: rest
        val turn = if (drift.tumble == 0f) 0f else floater.turn + time * drift.tumble
        val aside = Vec3(up.y, -up.x, 0f)
        val right = aside * cos(turn) - TOWARDS_VIEWER * sin(turn)
        val radius = size * drift.size * floater.scale * (0.3f + 0.7f * ease(floater.glow)) * (1f - 0.3f * floater.aim)
        floater.center = seen
        floater.radius = radius * place.nearness
        floater.model.show(
            place, right, up, right cross up, radius, minOf(1f, floater.glow * 1.5f), time * drift.speed + floater.turn
        )
    }

    private fun Vec3.inSteps(stride: Float) =
        Vec3((floor(x / stride) + 0.5f) * stride, (floor(y / stride) + 0.5f) * stride, z)

    /** Places all over the screen, one for each shape, a little behind the hand. */
    private fun homes(space: ViewSpace): List<Vec3> {
        val count = floaters.size
        val columns = sqrt(count * space.width / space.height).roundToInt().coerceIn(2, maxOf(2, count))
        val rows = ceil(count / columns.toFloat()).toInt()
        return List(count) { index ->
            val row = index / columns
            val inRow = if (row == rows - 1) count - row * columns else columns
            fun jitter() = 0.5f + (random.nextFloat() - 0.5f) * 0.55f
            val depth = -0.1f - 0.7f * random.nextFloat()
            val seen = Vec3(
                ((index % columns + jitter()) / inRow - 0.5f) * space.width * SPREAD,
                ((row + jitter()) / rows - 0.5f) * space.height * SPREAD, 0f
            )
            val far = 1f / Vec3(0f, 0f, depth).nearness
            Vec3(seen.x * far, seen.y * far, depth)
        }
    }

    private companion object {
        val TOWARDS_VIEWER = Vec3(0f, 0f, 1f)

        /** How far from the hand the shapes come in, in palm lengths. */
        const val ENTRY = 4.5f

        /** How hard they are pulled. */
        const val HOLD = 5f
        const val FREE = 2.1f
        const val FADE_IN_SECONDS = 0.35f
        const val LEAVE_SECONDS = 0.9f
        const val DROP_SECONDS = 0.45f

        /** How long they float before they leave. */
        const val SHORTEST_STAY = 5.5f
        const val LONGEST_STAY = 7f

        /** The part of the screen that they cover. */
        const val SPREAD = 0.94f
    }
}

/** Two that are next to each other on the screen, at most [within] apart. */
internal fun List<Floater>.neighbours(within: Float): List<Pair<Floater, Floater>> = flatMapIndexed { index, one ->
    drop(index + 1).filter { (it.center - one.center).length < within }.map { one to it }
}

/** A straight, thin line of light between two places. */
internal fun LightBatch.link(from: Vec3, to: Vec3, halfWidth: Float, color: LightColor, brightness: Float) = line(
    listOf(
        LinePoint(from.x, from.y, halfWidth, color, brightness, heat = 0.4f),
        LinePoint(to.x, to.y, halfWidth, color, brightness, heat = 0.4f)
    )
)
