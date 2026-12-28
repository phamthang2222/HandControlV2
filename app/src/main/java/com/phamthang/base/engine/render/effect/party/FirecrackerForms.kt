package com.phamthang.base.engine.render.effect.party

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.EffectFrame
import com.phamthang.base.engine.render.effect.EffectModel
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.TWO_PI
import com.phamthang.base.engine.render.effect.angle
import com.phamthang.base.engine.render.effect.direction
import com.phamthang.base.engine.render.effect.ease
import com.phamthang.base.engine.render.effect.shared.ChargedForm
import com.phamthang.base.engine.render.effect.shared.Drift
import com.phamthang.base.engine.render.effect.shared.Emitter
import com.phamthang.base.engine.render.effect.shared.FistStyle
import com.phamthang.base.engine.render.effect.shared.Floater
import com.phamthang.base.engine.render.effect.shared.Floaters
import com.phamthang.base.engine.render.effect.shared.LightBatch
import com.phamthang.base.engine.render.effect.shared.LightColor
import com.phamthang.base.engine.render.effect.shared.LinePoint
import com.phamthang.base.engine.render.effect.shared.Orbit
import com.phamthang.base.engine.render.effect.shared.Outline
import com.phamthang.base.engine.render.effect.shared.Particles
import com.phamthang.base.engine.render.effect.shared.Stream
import com.phamthang.base.engine.render.effect.shared.star
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/** Sparks that fly up the string and into the fist. */
private val FUSE = FistStyle(
    colors = COIN_GOLD to LUCKY_RED,
    stream = Stream(perSecond = 18f, seconds = 1.1f, tail = 0.12f) { progress, mote ->
        direction(mote.a * TWO_PI + progress * 1.6f, 2.4f * (1f - progress * progress))
    },
    outline = Outline.petals(count = 12, depth = 0.12f)
)

/**
 * A string of firecrackers that hangs from the fist and goes off from the bottom to the top. Opening the hand
 * writes the greeting across the screen, under a sky full of fireworks.
 */
internal class Firecrackers(
    private val random: Random,
    crackers: List<EffectModel>,
    private val charms: EffectModel,
    private val greeting: EffectModel,
    loose: List<EffectModel>
) : ChargedForm(
    random, FUSE,
    Floaters(
        loose, random,
        Drift(size = 0.34f, climb = 0.08f, sway = 0.16f, bob = 0.06f, pace = 1f, rock = 0.18f, exit = 0.8f, gather = Orbit.WHEEL)
    ),
    keepsStage = true
) {

    private val string = CrackerString(random, crackers)
    private val sky = FireworkSky(random)

    /** The side on which there is room for the charms: 1 for the right. */
    private var side = 1f

    /** When the greeting starts to fade, in seconds after the release. */
    private var leavesAt = GREETING_SECONDS

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        if (!string.isHanging) side = if (hand.center.x > frame.space.width * 0.14f) -1f else 1f
        val knot = hand.center - Vec3(0f, hand.size * 0.35f, 0f)
        string.hang(knot, hand.size, glow, frame, lights)
        hangCharms(knot, hand.size, glow, frame.time, lights)
    }

    private fun hangCharms(knot: Vec3, size: Float, glow: Float, time: Float, lights: LightBatch) {
        val radius = size * CHARMS_RADIUS * ease(glow)
        val swing = 0.09f * sin(time * 1.9f)
        val top = knot + Vec3(side * size * 1.12f, -size * 0.1f, 0f)
        lights.line(
            listOf(knot, (knot + top) * 0.5f + Vec3(0f, -size * 0.14f, 0f), top)
                .map { LinePoint(it.x, it.y, size * 0.018f, COIN_GOLD, 1.2f * glow, heat = 0.2f) }
        )
        val center = top + Vec3(sin(swing), -cos(swing), 0f) * radius
        charms.showTurned(center, radius, glow, phase = 0f, aside = 0.5f * sin(time * 1.3f), lean = swing)
    }

    override fun hideCharge() {
        string.hide()
        charms.hide()
    }

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEach {
        lights.spot(it.center.x, it.center.y, it.radius * 1.6f, COIN_GOLD, 0.14f * it.glow)
    }

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) {
        string.blowUp()
        sky.start(frame.space.width, frame.space.height)
        leavesAt = GREETING_SECONDS
    }

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        // Another gesture does not have to wait for the end.
        val isWanted = frame.isChosen && (frame.gesture == null || frame.gesture == HandGesture.OPEN_PALM)
        if (!isWanted) leavesAt = minOf(leavesAt, age)
        val left = 1f - ((age - leavesAt) / LEAVE_SECONDS).coerceIn(0f, 1f)
        sky.update(age, lights, isOpen = age < leavesAt - 0.5f, left)
        drawGreeting(age, left, frame, lights)
        if (left > 0f) return true
        greeting.hide()
        return false
    }

    private fun drawGreeting(age: Float, left: Float, frame: EffectFrame, lights: LightBatch) {
        val radius = frame.space.width * 0.47f
        val center = Vec3(0f, 0f, 0f)
        val burst = exp(-age * 2.2f)
        // Light breaks out of the middle and leaves the letters behind.
        repeat(RAYS) {
            val angle = it * TWO_PI / RAYS + age * 0.25f
            val length = radius * (0.5f + 0.35f * sin(it * 2.4f)) * (0.4f + burst)
            val at = direction(angle, radius * (0.5f + 0.5f * (1f - burst)) + length)
            lights.streak(at.x, at.y * 0.8f, length, radius * 0.02f, angle, COIN_GOLD, (0.25f + 1.5f * burst) * left, heat = 0.6f * burst)
        }
        lights.spot(0f, 0f, radius * 1.5f, COIN_GOLD, 1.3f * exp(-age * 8f), heat = 0.5f * exp(-age * 8f))
        val written = (age / WRITE_SECONDS).coerceIn(0f, 1f)
        val shine = 1.15f + 0.1f * sin(age * 5f) + 0.5f * exp(-abs(age - WRITE_SECONDS) * 6f)
        greeting.showTurned(
            center, radius * (0.9f + 0.1f * left), shine * left, written * TET_LOOP_END,
            aside = 0.12f * sin(age * 1.6f), upwards = 0.06f * sin(age * 2.1f)
        )
        repeat(GLINTS) {
            val round = age * 0.9f + it / GLINTS.toFloat()
            val flash = sin(round.mod(1f) * PI.toFloat()) * written * left
            val place = Random(round.toInt() * GLINTS + it)
            val at = Vec3((place.nextFloat() * 1.8f - 0.9f) * radius, (place.nextFloat() * 0.9f - 0.3f) * radius, 0f)
            lights.star(at, radius * 0.22f * flash, COIN_GOLD, flash, turn = round)
        }
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) = string.drawBlasts(frame.step, lights)

    private companion object {
        /** In palm lengths. */
        const val CHARMS_RADIUS = 1.15f
        const val GREETING_SECONDS = 4.6f
        const val LEAVE_SECONDS = 0.45f

        /** How long it takes until the last letter is there. */
        const val WRITE_SECONDS = 1.5f
        const val RAYS = 32
        const val GLINTS = 5
    }
}

/** Firecrackers in pairs on a cord that swings after the hand. Each one that goes off leaves the cord. */
private class CrackerString(private val random: Random, private val crackers: List<EffectModel>) {

    private class Blast(val at: Vec3, val size: Float, val turn: Float) {
        var age = 0f
    }

    private val levels = crackers.size / 2
    private val cord = Array(levels) { Vec3(0f, 0f, 0f) }
    private val places = Array(crackers.size) { Vec3(0f, 0f, 0f) }
    private val blasts = ArrayDeque<Blast>()
    private val sparks = Particles(MAX_SPARKS)
    private val fuse = Emitter(FUSE_SPARKS_PER_SECOND)
    private var size = 0f
    private var age = 0f
    private var burnt = 0

    var isHanging = false
        private set

    /** Moves the string on and shows what is left of it. */
    fun hang(knot: Vec3, size: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        this.size = size
        if (!isHanging) {
            isHanging = true
            age = 0f
            burnt = 0
            cord.indices.forEach { cord[it] = knot }
        }
        age += frame.step
        swing(knot, frame)
        val shown = ease((age / UNROLL_SECONDS).coerceIn(0f, 1f)) * glow
        crackers.forEachIndexed { index, cracker -> if (index < left) show(cracker, index, shown) else cracker.hide() }
        drawCord(knot, shown, lights)
        if (frame.hand == null) return
        while (burnt < crackers.size && age > UNROLL_SECONDS + burnt * SECONDS_PER_CRACKER) {
            crackers[left - 1].hide()
            blast(places[left - 1])
            burnt++
        }
        if (left > 0) smoulder(frame.step, lights)
        // A new string follows once the last one is gone.
        if (left == 0 && age > UNROLL_SECONDS + crackers.size * SECONDS_PER_CRACKER + PAUSE_SECONDS) isHanging = false
    }

    /** They go off one by one from the end of the list, which is the bottom. */
    private val left get() = crackers.size - burnt

    private fun swing(knot: Vec3, frame: EffectFrame) {
        val follow = 1f - exp(-frame.step * 16f)
        var above = knot
        for (level in cord.indices) {
            // The string bows to one side, as a heavy one does, and sways.
            val bow = 0.42f * cos(level * PI.toFloat() / levels) + 0.1f * sin(frame.time * 2.4f - level * 0.35f)
            val target = above + Vec3(-sin(bow), -cos(bow), 0f) * (size * SPACING)
            cord[level] = cord[level] + (target - cord[level]) * follow
            above = cord[level]
        }
    }

    private fun show(cracker: EffectModel, index: Int, shown: Float) {
        val level = index / 2
        val side = if (index % 2 == 0) -1f else 1f
        val above = if (level == 0) cord[0] + Vec3(0f, size * SPACING, 0f) else cord[level - 1]
        val down = (cord[level] - above).normalizedOrNull() ?: Vec3(0f, -1f, 0f)
        val across = Vec3(-down.y, down.x, 0f) * side
        val way = (across * cos(SPLAY) + down * sin(SPLAY)).let { Vec3(it.x, it.y, 0.22f) }.normalizedOrNull() ?: across
        val radius = size * CRACKER_RADIUS * shown
        // The right one of a pair hangs a little lower, so that they do not cut through each other.
        val place = cord[level] + down * (size * SPACING * 0.25f * side) + way * (radius * 1.05f)
        places[index] = place
        val right = (way cross Vec3(0f, 0f, 1f)).normalizedOrNull() ?: Vec3(1f, 0f, 0f)
        // The end that is next blinks before it goes off.
        val brightness = if (index == left - 1) 1.5f else 1f
        cracker.show(place, right, way, right cross way, radius, brightness * shown, phase = 0f)
    }

    private fun drawCord(knot: Vec3, shown: Float, lights: LightBatch) {
        val last = (left + 1) / 2
        val points = listOf(knot) + cord.take(last)
        lights.line(points.map { LinePoint(it.x, it.y, size * 0.022f, LUCKY_RED.mix(COIN_GOLD, 0.35f), 1.3f * shown, heat = 0.1f) })
    }

    /** The end of the string sprays sparks. */
    private fun smoulder(step: Float, lights: LightBatch) {
        val at = cord[(left - 1) / 2]
        lights.star(at, size * (0.4f + 0.2f * random.nextFloat()), COIN_GOLD, 1f, turn = age * 8f)
        repeat(fuse.count(step)) {
            val way = direction(random.angle(), size * (0.6f + 1.4f * random.nextFloat()))
            sparks.add(
                at.x, at.y, way.x, way.y, radius = size * (0.014f + 0.018f * random.nextFloat()),
                color = COIN_GOLD, lifetime = 0.25f + 0.4f * random.nextFloat(), endColor = LUCKY_RED
            )
        }
    }

    private fun blast(at: Vec3) {
        blasts.addLast(Blast(at, size * (0.75f + 0.5f * random.nextFloat()), random.angle()))
        repeat(SPARKS_PER_BLAST) {
            val way = direction(random.angle(), size * (0.8f + 3f * random.nextFloat()))
            // Scraps of red paper among the sparks.
            val color = if (it % 3 == 0) LUCKY_RED else COIN_GOLD
            sparks.add(
                at.x, at.y, way.x, way.y + size * 0.6f, radius = size * (0.02f + 0.03f * random.nextFloat()),
                color = color, lifetime = 0.45f + 0.7f * random.nextFloat(), endColor = LUCKY_RED
            )
        }
        // The shock pushes the rest of the string aside.
        val push = Vec3((random.nextFloat() - 0.5f) * 0.35f, 0.08f, 0f) * size
        for (level in cord.indices) cord[level] = cord[level] + push * (level / levels.toFloat())
    }

    /** All that is left goes off at once. */
    fun blowUp() {
        if (isHanging) for (index in 0 until left step 2) blast(places[index])
        hide()
    }

    fun hide() {
        if (!isHanging) return
        isHanging = false
        crackers.forEach(EffectModel::hide)
    }

    fun drawBlasts(step: Float, lights: LightBatch) {
        sparks.update(step, drag = 2.2f, fall = 1.3f)
        sparks.draw(lights, brightness = 2f, heat = 0.6f)
        blasts.forEach { it.age += step }
        blasts.removeAll { it.age > BLAST_SECONDS }
        for (blast in blasts) {
            val progress = blast.age / BLAST_SECONDS
            val left = 1f - progress
            val reach = blast.size * (0.45f + 0.75f * ease(progress))
            lights.spot(blast.at.x, blast.at.y, reach, COIN_GOLD, 1.5f * left * left, heat = 0.7f * left * left)
            // A star with uneven points, as on a paper banger.
            repeat(POINTS) {
                val angle = blast.turn + it * TWO_PI / POINTS
                val length = reach * if (it % 2 == 0) 0.62f else 0.38f
                val at = blast.at + direction(angle, length * 0.8f)
                lights.streak(at.x, at.y, length, reach * 0.09f, angle, COIN_GOLD.mix(LUCKY_RED, 0.3f * progress), 2f * left, heat = 0.7f * left)
            }
        }
    }

    private companion object {
        /** In palm lengths. */
        const val SPACING = 0.27f
        const val CRACKER_RADIUS = 0.4f

        /** How far they hang down, in radians. */
        const val SPLAY = 0.3f
        const val UNROLL_SECONDS = 0.55f
        const val PAUSE_SECONDS = 0.6f
        const val SECONDS_PER_CRACKER = 0.15f
        const val BLAST_SECONDS = 0.32f
        const val POINTS = 10
        const val SPARKS_PER_BLAST = 16
        const val FUSE_SPARKS_PER_SECOND = 60f
        const val MAX_SPARKS = 220
    }
}

/** Fireworks that rise from below and open in the upper part of the view. */
private class FireworkSky(private val random: Random) {

    private enum class Kind { PEONY, WILLOW, RING }

    private class Shell(
        val start: Float, val from: Vec3, val top: Vec3, val reach: Float, val kind: Kind,
        val color: LightColor, val inner: LightColor, val turn: Float
    )

    private var shells = emptyList<Shell>()

    fun start(width: Float, height: Float) {
        val columns = List(SHELLS) { (it * 3 % SHELLS + 0.5f) / SHELLS - 0.5f }
        shells = columns.mapIndexed { index, column ->
            val top = Vec3(column * width * 0.9f, height * (0.2f + 0.24f * random.nextFloat()), 0f)
            Shell(
                start = index * SECONDS_BETWEEN, from = Vec3(top.x * 0.6f, -height * 0.5f, 0f), top = top,
                reach = width * (0.26f + 0.12f * random.nextFloat()), kind = Kind.entries[index % Kind.entries.size],
                color = COLORS[index % COLORS.size], inner = COLORS[(index + 2) % COLORS.size], turn = random.angle()
            )
        }
    }

    /** @param isOpen whether new ones still rise */
    fun update(age: Float, lights: LightBatch, isOpen: Boolean, brightness: Float) = shells.forEach { shell ->
        val time = age - shell.start
        when {
            time < 0f || (time < RISE_SECONDS && !isOpen) -> Unit
            time < RISE_SECONDS -> rise(shell, time / RISE_SECONDS, lights)
            time < RISE_SECONDS + OPEN_SECONDS -> open(shell, time - RISE_SECONDS, brightness, lights)
        }
    }

    private fun rise(shell: Shell, progress: Float, lights: LightBatch) = lights.line(List(TRAIL_POINTS) {
        val behind = it / (TRAIL_POINTS - 1f)
        val way = (progress - 0.3f * behind).coerceAtLeast(0f)
        val at = shell.from + (shell.top - shell.from) * (way * (2f - way))
        LinePoint(at.x, at.y, shell.reach * 0.045f * (1f - behind), COIN_GOLD, 1.8f * (1f - behind), heat = 0.9f * (1f - behind))
    })

    private fun open(shell: Shell, time: Float, brightness: Float, lights: LightBatch) {
        val progress = time / OPEN_SECONDS
        val left = (1f - progress) * brightness
        val flash = exp(-time * 11f) * brightness
        lights.spot(shell.top.x, shell.top.y, shell.reach * 1.5f, shell.color, 0.28f * left * left)
        lights.spot(shell.top.x, shell.top.y, shell.reach * 0.7f, COIN_GOLD, 1.5f * flash, heat = 0.7f * flash)
        when (shell.kind) {
            Kind.PEONY -> {
                spread(shell, 44, 1f, time, left, 0.10f, shell.color, lights)
                spread(shell, 22, 0.55f, time, left, 0.08f, shell.inner, lights)
            }
            Kind.WILLOW -> spread(shell, 40, 1.05f, time, left, 0.34f, COIN_GOLD, lights, fall = 0.42f)
            Kind.RING -> {
                spread(shell, 40, 1.1f, time, left, 0.07f, shell.color, lights, isEven = true)
                spread(shell, 26, 0.6f, time, left, 0.12f, COIN_GOLD, lights)
            }
        }
    }

    /** @param tail how long the light of a star stays, in seconds */
    private fun spread(
        shell: Shell, count: Int, reach: Float, time: Float, left: Float, tail: Float, color: LightColor,
        lights: LightBatch, fall: Float = 0.16f, isEven: Boolean = false
    ) = repeat(count) {
        val angle = shell.turn + it * TWO_PI / count
        // The same number always gives the same star.
        val chance = Random(it * 31 + count).nextFloat()
        val far = shell.reach * reach * if (isEven) 1f else 0.62f + 0.38f * chance
        fun at(moment: Float): Vec3 {
            val kept = moment.coerceAtLeast(0f)
            return shell.top + direction(angle, far * (1f - exp(-kept * 3.4f))) - Vec3(0f, shell.reach * fall * kept * kept, 0f)
        }
        val head = at(time)
        val end = at(time - tail)
        // Crackles before it goes out.
        val crackle = if (left < 0.45f) 0.55f + 0.45f * sin(time * 55f + it * 2.7f) else 1f
        val light = minOf(1f, left * 1.7f) * crackle
        lights.line(
            listOf(
                LinePoint(end.x, end.y, shell.reach * 0.008f, color, 0.3f * light),
                LinePoint(head.x, head.y, shell.reach * 0.026f, color, 1.9f * light, heat = 0.12f * light)
            )
        )
        lights.spot(head.x, head.y, shell.reach * 0.045f, color, 1.6f * light, heat = 0.3f * light)
    }

    private companion object {
        const val SHELLS = 10
        const val SECONDS_BETWEEN = 0.33f
        const val RISE_SECONDS = 0.45f
        const val OPEN_SECONDS = 1.5f
        const val TRAIL_POINTS = 8
        val COLORS = listOf(
            LightColor(1f, 0.12f, 0.06f), COIN_GOLD, LightColor(1f, 0.16f, 0.45f), LightColor(0.15f, 1f, 0.45f),
            LightColor(0.25f, 0.5f, 1f), LightColor(0.75f, 0.25f, 1f)
        )
    }
}
