package com.phamthang.base.engine.render.effect.party

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.EffectForm
import com.phamthang.base.engine.render.effect.EffectFrame
import com.phamthang.base.engine.render.effect.EffectModel
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.NewModel
import com.phamthang.base.engine.render.effect.Part
import com.phamthang.base.engine.render.effect.Presence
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
import com.phamthang.base.engine.render.effect.shared.HeldForm
import com.phamthang.base.engine.render.effect.shared.LightBatch
import com.phamthang.base.engine.render.effect.shared.LightColor
import com.phamthang.base.engine.render.effect.shared.LinePoint
import com.phamthang.base.engine.render.effect.shared.Orbit
import com.phamthang.base.engine.render.effect.shared.Outline
import com.phamthang.base.engine.render.effect.shared.Particles
import com.phamthang.base.engine.render.effect.shared.SPIN_MODELS
import com.phamthang.base.engine.render.effect.shared.Spin
import com.phamthang.base.engine.render.effect.shared.Stream
import com.phamthang.base.engine.render.effect.shared.TWIN_SPIN_MODELS
import com.phamthang.base.engine.render.effect.shared.halo
import com.phamthang.base.engine.render.effect.shared.overIndex
import com.phamthang.base.engine.render.effect.shared.star
import com.phamthang.base.engine.render.effect.shared.withSpin
import com.phamthang.base.engine.render.effect.shared.withTwinSpin
import com.phamthang.base.engine.render.effect.showOn
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Fireworks: a sparkler, two rockets that take turns, blossoms that open in the palm and a shell that
 * fills the sky. They come from Blender; sparks and trails are drawn here.
 *
 * @param newModel is called [FIREWORK_MODELS] times
 */
fun fireworkForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to Sparkler(random, newModel(Part.ONE_FINGER))
        .withSpin(newModel, Spin(radius = 0.34f, colors = GOLD to ROSE, lights = 6, turns = 1.1f)),
    HandGesture.TWO_FINGERS to Rockets(random, List(2) { newModel(Part.TWO_FINGERS) })
        .withTwinSpin(newModel, Spin(radius = 0.29f, colors = GOLD to BLUE, lights = 4, turns = 0.7f)),
    HandGesture.OPEN_PALM to PalmBlossoms(random, BLOSSOMS.map { Blossom(newModel(it.first), it.second) }),
    HandGesture.FIST to FireworkShell(
        random, newModel(Part.FIST),
        finale = List(FINALE) {
            val (part, color) = BLOSSOMS[it % BLOSSOMS.size]
            Blossom(newModel(part), color)
        },
        lanterns = List(LANTERNS) { newModel(LANTERN) }
    )
)

private const val FINALE = 8
private const val LANTERNS = 8
const val FIREWORK_MODELS = 8 + FINALE + LANTERNS + SPIN_MODELS + TWIN_SPIN_MODELS
private const val LANTERN = "loose_lantern"

private val GOLD = LightColor(1f, 0.6f, 0.2f)
private val ROSE = LightColor(1f, 0.12f, 0.3f)
private val TEAL = LightColor(0.08f, 0.9f, 0.6f)
private val BLUE = LightColor(0.12f, 0.35f, 1f)
private val NIGHT = LightColor(0.12f, 0.08f, 0.6f)

private val BLOSSOMS = listOf("gold" to GOLD, "rose" to ROSE, "teal" to TEAL, "blue" to BLUE)
    .map { (name, color) -> "${Part.OPEN_PALM}_$name" to color }

/** A firework at the moment it opens. */
private class Blossom(val model: EffectModel, val color: LightColor) {

    /** @param progress goes from 0 to 1 while it opens, hangs and goes out */
    fun show(center: Vec3, radius: Float, progress: Float, turn: Float, lights: LightBatch) {
        if (progress !in 0f..<1f) return model.hide()
        val left = 1f - progress
        val size = radius * (1f - exp(-progress * 5.5f))
        // Crackles before it goes out.
        val crackle = if (progress > 0.55f) 0.7f + 0.3f * sin(progress * 160f + turn) else 1f
        val up = Vec3(-sin(turn), cos(turn), 0f)
        model.show(
            center - Vec3(0f, radius * 0.12f * progress * progress, 0f),
            Vec3(up.y, -up.x, 0f), up, Vec3(0f, 0f, 1f), size, 1.1f * left * crackle * minOf(1f, progress * 14f), 0f
        )
        lights.spot(center.x, center.y, radius * 1.15f, color, 0.35f * left * left)
        lights.spot(center.x, center.y, radius * 0.5f, color, 2f * exp(-progress * 16f), heat = 1.5f * exp(-progress * 16f))
    }
}

/** A sparkler that is held like a pen. */
private class Sparkler(private val random: Random, model: EffectModel) : HeldForm(model, radius = 0.72f, speed = 3f) {

    private val sparks = Particles(MAX_SPARKS)
    private val emitter = Emitter(SPARKS_PER_SECOND)

    override fun place(hand: HandInSpace, time: Float) = hand.overIndex(0.62f)

    override fun drawLights(
        hand: HandInSpace, center: Vec3, size: Float, glow: Float, frame: EffectFrame, lights: LightBatch
    ) {
        lights.spot(center.x, center.y, size * 1.4f, GOLD, 0.2f * glow)
        lights.spot(center.x, center.y, size * 0.3f, GOLD, 1.5f * glow, heat = 1.3f)
        // New rays in every frame. Each one splits at its end.
        repeat(RAYS) {
            val angle = random.angle()
            val end = center + direction(angle, size * (0.35f + 0.6f * random.nextFloat()))
            val start = center + direction(angle, size * 0.1f)
            ray(start, end, size * 0.02f, 1.9f * glow, lights)
            for (side in listOf(-1f, 1f)) {
                val twig = end + direction(angle + side * (0.5f + 0.5f * random.nextFloat()), size * 0.16f)
                ray(end, twig, size * 0.014f, 1.7f * glow, lights)
            }
        }
        if (frame.hand == null) return
        repeat(emitter.count(frame.step)) {
            val way = direction(random.angle(), hand.size * (0.8f + 1.8f * random.nextFloat()))
            sparks.add(
                center.x, center.y, way.x, way.y, radius = hand.size * (0.014f + 0.02f * random.nextFloat()),
                color = GOLD, lifetime = 0.3f + 0.7f * random.nextFloat(), endColor = ROSE
            )
        }
    }

    private fun ray(from: Vec3, to: Vec3, halfWidth: Float, brightness: Float, lights: LightBatch) = lights.line(
        listOf(
            LinePoint(from.x, from.y, halfWidth, GOLD, brightness, heat = 0.8f),
            LinePoint(to.x, to.y, halfWidth * 0.5f, GOLD, brightness * 0.5f, heat = 0.4f)
        )
    )

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) {
        sparks.update(frame.step, drag = 2f, fall = 1.1f)
        sparks.draw(lights, brightness = 2f)
    }

    private companion object {
        const val RAYS = 16
        const val MAX_SPARKS = 90
        const val SPARKS_PER_SECOND = 85f
    }
}

/** A rocket on each finger. They take off in turn, burst above the hand and are replaced. */
private class Rockets(private val random: Random, private val rockets: List<EffectModel>) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.3f)
    private val sparks = Particles(MAX_SPARKS)

    /** Where each rocket is in its round, from 0 to 1. */
    private val rounds = floatArrayOf(0f, 0.5f)
    private val colors = arrayOf(ROSE, TEAL)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        sparks.update(frame.step, drag = 1.9f, fall = 0.7f)
        sparks.draw(lights, brightness = 2f, heat = 0.8f)
        val hand = presence.update(frame) ?: return rockets.forEach(EffectModel::hide)
        rockets.forEachIndexed { index, rocket ->
            val before = rounds[index]
            rounds[index] = (before + frame.step / ROUND_SECONDS).mod(1f)
            val tip = if (index == 0) hand.indexTip else hand.middleTip
            fly(rocket, index, hand, tip, lights)
            if (before < BURST_AT && rounds[index] >= BURST_AT && frame.hand != null) burst(index, hand, tip)
        }
    }

    private fun fly(rocket: EffectModel, index: Int, hand: HandInSpace, tip: Vec3, lights: LightBatch) {
        val round = rounds[index]
        val glow = presence.glow
        if (round >= BURST_AT) {
            rocket.hide()
            val flash = exp(-(round - BURST_AT) * 26f)
            val at = topOf(hand, tip, index)
            lights.spot(at.x, at.y, hand.size * 1.5f, colors[index], 1.3f * flash * glow, heat = 0.8f * flash)
            return
        }
        val rise = ((round - START_AT) / (BURST_AT - START_AT)).coerceAtLeast(0f)
        val rest = tip + hand.up * (hand.size * 0.32f)
        val path = topOf(hand, tip, index) - rest
        val center = rest + path * (rise * rise)
        val radius = hand.size * RADIUS * ease(minOf(1f, round * 6f)) * glow
        lights.spot(center.x, center.y, radius * 1.4f, NIGHT, 0.5f * glow)
        if (rise > 0f) {
            val tail = minOf(1f, rise * 3f)
            val end = center - hand.up * (radius * 0.4f + path.length * 0.4f * tail)
            lights.line(
                listOf(
                    LinePoint(center.x, center.y, radius * 0.3f, GOLD, 1.8f * glow, heat = 1f),
                    LinePoint(end.x, end.y, radius * 0.08f, ROSE, 0f)
                )
            )
        } else {
            // The fuse burns down before the start.
            val fuse = center - hand.up * (radius * 0.3f)
            lights.spot(fuse.x, fuse.y, hand.size * 0.1f, GOLD, (1f + 0.6f * sin(round * 300f)) * glow, heat = 1f)
        }
        rocket.showOn(hand, center, radius, glow, round * 4f)
    }

    private fun topOf(hand: HandInSpace, tip: Vec3, index: Int): Vec3 =
        tip + hand.up * (hand.size * (if (index == 0) 1.9f else 2.4f)) + hand.right * (hand.size * (if (index == 0) 0.6f else -0.7f))

    /** Two shells of sparks, the inner one in another colour. */
    private fun burst(index: Int, hand: HandInSpace, tip: Vec3) {
        val center = topOf(hand, tip, index)
        for ((count, pace, color) in listOf(Triple(44, 3.4f, colors[index]), Triple(22, 1.8f, GOLD))) {
            repeat(count) {
                val way = direction((it + 0.5f * random.nextFloat()) * TWO_PI / count, hand.size * pace * (0.85f + 0.25f * random.nextFloat()))
                sparks.add(
                    center.x, center.y, way.x, way.y, radius = hand.size * (0.05f + 0.025f * random.nextFloat()),
                    color = color, lifetime = 0.7f + 0.5f * random.nextFloat(), endColor = if (color == GOLD) ROSE else BLUE
                )
            }
        }
    }

    private companion object {
        const val RADIUS = 0.5f
        const val ROUND_SECONDS = 1.7f

        /** Parts of a round. */
        const val START_AT = 0.4f
        const val BURST_AT = 0.72f
        const val MAX_SPARKS = 150
    }
}

/** Fireworks that open over the palm, one into the other. */
private class PalmBlossoms(random: Random, private val blossoms: List<Blossom>) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.3f)
    private val turns = blossoms.map { random.angle() }

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return blossoms.forEach { it.model.hide() }
        lights.spot(hand.center.x, hand.center.y, hand.size * 1.8f, NIGHT, 0.45f * presence.glow)
        lights.spot(hand.center.x, hand.center.y, hand.size * 0.22f, GOLD, presence.glow, heat = 0.8f)
        blossoms.forEachIndexed { index, blossom ->
            val round = (frame.time / ROUND_SECONDS + index / blossoms.size.toFloat()).mod(1f)
            val center = hand.onPalm(0.28f * cos(turns[index]), 0.28f * sin(turns[index]))
            blossom.show(
                center, hand.size * 1.6f * ease(presence.glow), round / LIFE, turns[index] + hand.up.x, lights
            )
        }
    }

    private companion object {
        const val ROUND_SECONDS = 2.6f

        /** Part of the round in which a blossom can be seen. */
        const val LIFE = 0.62f
    }
}

/** Fireworks that run backwards: sparks fall together to a point, which then flies into the shell. */
private val BACKWARDS = FistStyle(
    colors = GOLD to ROSE,
    stream = Stream(perSecond = 75f, seconds = 1.2f, tail = 0.13f, points = 5, halfWidth = 0.034f) { progress, mote ->
        val burst = mote.number / SPARKS_PER_BURST
        val middle = direction(burst * 2.4f, 2.5f)
        val spread = (1f - progress / JOIN_AT).coerceAtLeast(0f)
        val fly = ((progress - JOIN_AT) / (1f - JOIN_AT)).coerceAtLeast(0f)
        middle * (1f - fly * fly) + direction(mote.a * TWO_PI, 1.1f * spread * (0.6f + 0.4f * mote.b))
    },
    outline = Outline.star(points = 16, depth = 0.45f)
)

private const val SPARKS_PER_BURST = 14
private const val JOIN_AT = 0.55f

/** A shell with a burning fuse. Opening the hand sends up the finale, and lanterns that rise into the sky. */
private class FireworkShell(
    private val random: Random,
    private val shell: EffectModel,
    private val finale: List<Blossom>,
    lanterns: List<EffectModel>
) : ChargedForm(
    random, BACKWARDS,
    Floaters(
        lanterns, random,
        Drift(size = 0.4f, climb = 0.2f, sway = 0.12f, bob = 0.04f, pace = 0.8f, rock = 0.12f, exit = 0.8f, gather = Orbit.COLUMN)
    ),
    keepsStage = true
) {

    private class Launch(val target: Vec3, val start: Float, val size: Float, val turn: Float)

    private val sparks = Particles(MAX_SPARKS)
    private val emitter = Emitter(SPARKS_PER_SECOND)
    private var launches = emptyList<Launch>()

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val tremble = 1f + 0.03f * full * sin(phase * 40f)
        val radius = hand.size * (1.05f + 0.1f * full) * tremble * glow
        lights.halo(hand.center, radius * 0.9f, ROSE, (0.12f + 0.15f * full) * glow)
        shell.showOn(hand, hand.center, radius, brightness = 0.8f + 0.4f * full, phase)
        // The end of the fuse turns with the shell.
        val turn = phase.mod(LOOP_SECONDS) / LOOP_SECONDS * TWO_PI
        val fuse = hand.center + (hand.right * (0.2f * cos(turn)) + hand.up * 0.97f - hand.normal * (0.2f * sin(turn))) * radius
        lights.star(fuse, radius * 0.5f, GOLD, (0.8f + 0.4f * full) * glow, turn = phase * 9f)
        lights.spot(fuse.x, fuse.y, radius * 0.2f, GOLD, 1.5f * glow, heat = 1f)
        if (frame.hand == null) return
        repeat(emitter.count(frame.step)) {
            val way = direction(random.angle(), hand.size * (0.6f + 1.6f * random.nextFloat()))
            sparks.add(
                fuse.x, fuse.y, way.x, way.y + hand.size * 0.5f, radius = hand.size * (0.014f + 0.02f * random.nextFloat()),
                color = GOLD, lifetime = 0.3f + 0.5f * random.nextFloat(), endColor = ROSE
            )
        }
    }

    override fun hideCharge() = shell.hide()

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEach {
        val flicker = 0.85f + 0.15f * sin(frame.time * 11f + it.share * 40f)
        lights.spot(it.center.x, it.center.y, it.radius * 1.9f, GOLD, 0.55f * flicker * it.glow)
        lights.spot(it.center.x, it.center.y - it.radius * 0.55f, it.radius * 0.5f, GOLD, 1.3f * flicker * it.glow, heat = 0.7f)
    }

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) {
        // One column for each, so that they cover the width of the view.
        val columns = finale.indices.shuffled(random)
        launches = finale.indices.map { order ->
            val across = (columns[order] + 0.2f + 0.6f * random.nextFloat()) / finale.size - 0.5f
            Launch(
                target = Vec3(
                    frame.space.width * 0.95f * across, frame.space.height * (0.42f - 0.5f * random.nextFloat()), 0f
                ),
                start = 0.15f * order,
                size = hand.size * (1.5f + 0.9f * random.nextFloat()),
                turn = random.angle()
            )
        }
    }

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        launches.zip(finale) { launch, blossom ->
            val time = age - launch.start
            if (time in 0f..RISE_SECONDS) drawTrail(hand, launch, time / RISE_SECONDS, blossom.color, lights)
            blossom.show(launch.target, launch.size, (time - RISE_SECONDS) / OPEN_SECONDS, launch.turn, lights)
        }
        return age < launches.last().start + RISE_SECONDS + OPEN_SECONDS
    }

    private fun drawTrail(hand: HandInSpace, launch: Launch, progress: Float, color: LightColor, lights: LightBatch) {
        val path = launch.target - hand.center
        val bow = Vec3(-path.y, path.x, 0f) * 0.12f
        lights.line(List(TRAIL_POINTS) { index ->
            val behind = index / (TRAIL_POINTS - 1f)
            val along = (progress - 0.45f * behind).coerceAtLeast(0f)
            val at = hand.center + path * along + bow * sin(along * PI.toFloat())
            LinePoint(
                at.x, at.y, hand.size * 0.06f * (1f - behind), GOLD.mix(color, behind), 1.9f * (1f - behind), heat = 0.9f * (1f - behind)
            )
        })
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) {
        sparks.update(frame.step, drag = 2f, fall = 1f)
        sparks.draw(lights, brightness = 2f)
    }

    private companion object {
        /** Length of the animations in the Blender file. */
        const val LOOP_SECONDS = 12f
        const val MAX_SPARKS = 70
        const val SPARKS_PER_SECOND = 80f
        const val RISE_SECONDS = 0.35f
        const val OPEN_SECONDS = 1.15f
        const val TRAIL_POINTS = 9
    }
}
