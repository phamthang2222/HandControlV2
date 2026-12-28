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
import com.phamthang.base.engine.render.effect.ViewSpace
import com.phamthang.base.engine.render.effect.angle
import com.phamthang.base.engine.render.effect.direction
import com.phamthang.base.engine.render.effect.ease
import com.phamthang.base.engine.render.effect.onScreen
import com.phamthang.base.engine.render.effect.shared.Dust
import com.phamthang.base.engine.render.effect.shared.LightBatch
import com.phamthang.base.engine.render.effect.shared.LightColor
import com.phamthang.base.engine.render.effect.shared.LinePoint
import com.phamthang.base.engine.render.effect.shared.Particles
import com.phamthang.base.engine.render.effect.shared.SPIN_MODELS
import com.phamthang.base.engine.render.effect.shared.Spin
import com.phamthang.base.engine.render.effect.shared.TWIN_SPIN_MODELS
import com.phamthang.base.engine.render.effect.shared.link
import com.phamthang.base.engine.render.effect.shared.overFingers
import com.phamthang.base.engine.render.effect.shared.overIndex
import com.phamthang.base.engine.render.effect.shared.ring
import com.phamthang.base.engine.render.effect.shared.star
import com.phamthang.base.engine.render.effect.shared.withSpin
import com.phamthang.base.engine.render.effect.shared.withTwinSpin
import com.phamthang.base.engine.render.effect.showFlat
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lunar New Year 2027, the year of the goat: the old year in red copper, its 6 that turns into a 7 while
 * gifts fall, the golden goat on its hoard, and a string of firecrackers that ends in a greeting.
 *
 * Everything solid comes from Blender with its light painted on, so it always faces the viewer.
 *
 * @param newModel is called [GOLDEN_GOAT_MODELS] times
 */
fun goldenGoatForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to CopperYear(random, newModel(Part.ONE_FINGER))
        .withSpin(newModel, Spin(radius = 0.34f, colors = COIN_GOLD to LUCKY_RED, turns = 0.45f)),
    HandGesture.TWO_FINGERS to TurnOfTheYear(
        random, newModel("${Part.TWO_FINGERS}_year"), newModel("${Part.TWO_FINGERS}_last"),
        lanterns = List(HANGING_LANTERNS) { newModel("${Part.TWO_FINGERS}_lantern") },
        gifts = GIFTS.map { newModel("${Part.TWO_FINGERS}_$it") }
    ).withTwinSpin(newModel, Spin(radius = 0.3f, colors = COIN_GOLD to LUCKY_RED, turns = 0.5f)),
    HandGesture.OPEN_PALM to GoatOnGold(
        random, newModel("${Part.OPEN_PALM}_disc"), newModel("${Part.OPEN_PALM}_hoard"), newModel("${Part.OPEN_PALM}_goat")
    ),
    HandGesture.FIST to Firecrackers(
        random, List(CRACKERS) { newModel("${Part.FIST}_cracker") }, newModel("${Part.FIST}_charms"),
        newModel("${Part.FIST}_letter"), LOOSE.map { newModel("loose_$it") }
    )
)

private const val HANGING_LANTERNS = 2
private val GIFTS = List(4) { listOf("envelope", "pink", "yellow", "coin") }.flatten() + "pink"
private val LOOSE = List(3) { listOf("lantern", "envelope", "ingot") }.flatten()
private const val CRACKERS = 20
private const val GOLDEN_GOAT_SHAPES = 9
val GOLDEN_GOAT_MODELS =
    GOLDEN_GOAT_SHAPES + HANGING_LANTERNS + GIFTS.size + CRACKERS + LOOSE.size - 1 + SPIN_MODELS + TWIN_SPIN_MODELS

internal val COIN_GOLD = LightColor(1f, 0.62f, 0.16f)
internal val LUCKY_RED = LightColor(1f, 0.08f, 0.03f)

/** Length of the animations in the Blender file, in seconds. The end belongs to the next round. */
internal const val TET_LOOP_SECONDS = 10f
internal const val TET_LOOP_END = TET_LOOP_SECONDS - 0.001f

/** Shows the shape turned a little to the side and up, in radians. */
internal fun EffectModel.showTurned(
    center: Vec3, radius: Float, brightness: Float, phase: Float, aside: Float, upwards: Float = 0f, lean: Float = 0f
) {
    val normal = Vec3(sin(aside) * cos(upwards), sin(upwards), cos(aside) * cos(upwards))
    val level = Vec3(cos(aside), 0f, -sin(aside))
    val upright = normal cross level
    show(
        center, level * cos(lean) + upright * sin(lean), upright * cos(lean) - level * sin(lean), normal,
        radius, brightness, phase
    )
}

/** Moves the middle of something so that it stays in the view. Something too large goes to the middle. */
private fun Vec3.within(space: ViewSpace, halfWidth: Float, halfHeight: Float): Vec3 {
    val roomX = (space.width / 2 - halfWidth).coerceAtLeast(0f)
    val roomY = (space.height / 2 - halfHeight).coerceAtLeast(0f)
    return Vec3(x.coerceIn(-roomX, roomX), y.coerceIn(-roomY, roomY), z)
}

/** Grows to full size, a little beyond it and back. */
internal fun popUp(progress: Float): Float {
    val left = 1f - progress.coerceIn(0f, 1f)
    return 1f - left * left * (1f - 2.2f * progress.coerceIn(0f, 1f))
}

/** Short flashes on polished metal, at places that change. */
private class Glints(private val random: Random, count: Int, private val pick: (Random) -> Vec3) {

    private class Glint(var place: Vec3, var age: Float, var seconds: Float)

    private val glints = List(count) { Glint(pick(random), it / count.toFloat(), 1f) }

    /** @param locate tells where a place on the shape is on the screen */
    fun draw(step: Float, size: Float, glow: Float, lights: LightBatch, locate: (Vec3) -> Vec3) = glints.forEach {
        it.age += step / it.seconds
        if (it.age >= 1f) {
            it.age = 0f
            it.seconds = 0.5f + 0.9f * random.nextFloat()
            it.place = pick(random)
        }
        val flash = sin(it.age * PI.toFloat())
        val at = locate(it.place).onScreen()
        lights.star(at, size * flash, COIN_GOLD, 0.9f * flash * glow, turn = it.age)
    }
}

/** The numbers 2026 in red copper, in bloom. */
private class CopperYear(random: Random, private val year: EffectModel) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.55f)
    private val dust = Dust(random, perSecond = 26f, COIN_GOLD to LUCKY_RED, fall = 0.25f)
    private val glints = Glints(random, count = 5) { Vec3(it.nextFloat() * 1.8f - 0.9f, it.nextFloat() * 0.7f - 0.33f, 0.1f) }

    override fun update(frame: EffectFrame, lights: LightBatch) {
        dust.update(frame.step, lights)
        val hand = presence.update(frame) ?: return year.hide()
        val full = hand.yearRadius(frame.space)
        val radius = full * popUp(presence.glow)
        val center = hand.overIndex(0.25f).let { it + Vec3(0f, full * YEAR_BELOW, 0f) }
            .within(frame.space, full * YEAR_WIDTH, full * YEAR_BELOW)
        val aside = 0.26f * sin(frame.time * 1.1f)
        val upwards = 0.08f * sin(frame.time * 1.7f)
        year.showTurned(center, radius, presence.glow, phase = 0f, aside, upwards)
        glints.draw(frame.step, radius * 0.3f, presence.glow, lights) {
            center + Vec3(it.x * cos(aside), it.y, it.z - it.x * sin(aside)) * radius
        }
        // Two lights race around the numbers.
        repeat(2) { lights.racer(center, radius, frame.time * 1.5f + it * PI.toFloat(), presence.glow) }
        if (frame.hand != null) dust.feed(center, radius, hand.size, frame.step)
    }

    private fun LightBatch.racer(center: Vec3, radius: Float, start: Float, glow: Float) = line(
        List(TAIL_POINTS) {
            val behind = it / (TAIL_POINTS - 1f)
            val angle = start - behind * 1.5f
            LinePoint(
                center.x + cos(angle) * radius * 1.08f, center.y + sin(angle) * radius * 0.62f,
                radius * 0.03f * (1f - 0.7f * behind), COIN_GOLD.mix(LUCKY_RED, behind), 1.7f * (1f - behind) * glow,
                heat = 0.7f * (1f - behind)
            )
        }
    )

    private companion object {
        const val TAIL_POINTS = 14
    }
}

/** Half the width of the view at most, so that all four numbers can be read. */
private fun HandInSpace.yearRadius(space: ViewSpace) = minOf(size * 1.5f, space.width * 0.43f)

/** Size of the numbers in the Blender file, seen from their middle. */
private const val YEAR_WIDTH = 1.12f
private const val YEAR_BELOW = 0.85f

/** The 6 of 2026 bends into a 7. Lanterns come down, and gifts and blossoms fall. */
private class TurnOfTheYear(
    private val random: Random,
    private val year: EffectModel,
    private val last: EffectModel,
    private val lanterns: List<EffectModel>,
    gifts: List<EffectModel>
) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.45f, fadeOutSeconds = 0.35f)
    private val sparks = Particles(MAX_SPARKS)
    private val gifts = FallingGifts(random, gifts)
    private var age = 0f

    override fun update(frame: EffectFrame, lights: LightBatch) {
        sparks.update(frame.step, drag = 1.6f, fall = 0.7f)
        sparks.draw(lights, brightness = 1.8f, heat = 0.25f)
        val hand = presence.update(frame)
        if (hand == null) {
            age = 0f
            (lanterns + year + last).forEach(EffectModel::hide)
            return gifts.hide()
        }
        val before = age
        age += frame.step
        val full = hand.yearRadius(frame.space)
        val center = hand.overFingers(0.3f).let { it + Vec3(0f, full * 0.5f, 0f) }
            .within(frame.space, full * 0.95f, full * 0.5f)
        val turn = ((age - WAIT_SECONDS) / TURN_SECONDS).coerceIn(0f, 1f)
        val radius = full * popUp(presence.glow)
        val aside = 0.14f * sin(frame.time * 1.1f)
        year.showTurned(center, radius, presence.glow, phase = 0f, aside)
        last.showTurned(center, radius, presence.glow * (1f + 0.4f * sin(turn * PI.toFloat())), ease(turn) * TET_LOOP_END, aside)
        val seven = (center + Vec3(cos(aside), 0f, -sin(aside)) * (LAST_NUMBER * radius)).onScreen()
        drawTurn(seven, radius, turn, lights)
        if (before < WAIT_SECONDS + TURN_SECONDS && turn == 1f) celebrate(seven, radius)
        drawWave(seven, radius, age - WAIT_SECONDS - TURN_SECONDS, lights)
        hangLanterns(frame, lights)
        gifts.update(frame, hand.size, presence.glow)
    }

    /** Lights whirl around the number while it bends. */
    private fun drawTurn(at: Vec3, radius: Float, turn: Float, lights: LightBatch) {
        if (turn <= 0f || turn >= 1f) return
        val strength = sin(turn * PI.toFloat())
        lights.spot(at.x, at.y, radius * 0.75f, COIN_GOLD, 0.5f * strength)
        repeat(ARMS) { arm ->
            lights.line(List(ARM_POINTS) {
                val behind = it / (ARM_POINTS - 1f)
                val angle = arm * TWO_PI / ARMS + turn * 15f - behind * 1.5f
                val way = direction(angle, radius * (0.52f - 0.12f * strength + 0.08f * behind))
                LinePoint(
                    at.x + way.x * 0.85f, at.y + way.y, radius * 0.028f * (1f - 0.7f * behind),
                    COIN_GOLD.mix(LUCKY_RED, behind), 1.9f * strength * (1f - behind), heat = 0.9f * (1f - behind)
                )
            })
        }
    }

    private fun celebrate(at: Vec3, radius: Float) = repeat(MAX_SPARKS) {
        val way = direction(random.angle(), radius * (0.6f + 2.6f * random.nextFloat()))
        sparks.add(
            at.x, at.y, way.x, way.y + radius * 0.5f, radius = radius * (0.018f + 0.03f * random.nextFloat()),
            color = COIN_GOLD, lifetime = 0.6f + 0.9f * random.nextFloat(), endColor = LUCKY_RED
        )
    }

    private fun drawWave(at: Vec3, radius: Float, age: Float, lights: LightBatch) {
        if (age < 0f || age > WAVE_SECONDS) return
        val left = 1f - age / WAVE_SECONDS
        lights.spot(at.x, at.y, radius, COIN_GOLD, 1.1f * exp(-age * 9f), heat = 0.4f * exp(-age * 9f))
        lights.ring(at, radius * 2.2f * (1f - left * left), radius * 0.05f * left, COIN_GOLD, 1.8f * left * left, heat = 0.6f * left)
    }

    /** One comes down on each side of the screen and swings on its cord. */
    private fun hangLanterns(frame: EffectFrame, lights: LightBatch) = lanterns.forEachIndexed { index, lantern ->
        val side = if (index == 0) -1f else 1f
        val down = ease((age / 0.9f - 0.25f * index).coerceIn(0f, 1f)) * presence.glow
        val radius = frame.space.width * 0.12f
        val top = frame.space.height / 2 + radius
        val cord = (radius * 2f + frame.space.height * (0.13f + 0.04f * index)) * down
        val swing = 0.13f * sin(frame.time * 1.6f + index * 1.9f)
        val hook = Vec3(side * frame.space.width * 0.37f, top, 0f)
        val hangs = Vec3(sin(swing), -cos(swing), 0f)
        val center = hook + hangs * cord
        lights.link(hook, center - hangs * (radius * 0.95f), radius * 0.035f, COIN_GOLD, 1.1f * down)
        lantern.showTurned(center, radius, presence.glow, phase = 0f, aside = 0.5f * sin(frame.time + index), lean = swing)
        val flicker = 0.85f + 0.15f * sin(frame.time * 9f + index * 2f)
        lights.spot(center.x, center.y, radius * 1.7f, LUCKY_RED.mix(COIN_GOLD, 0.4f), 0.5f * flicker * down)
    }

    private companion object {
        const val WAIT_SECONDS = 1f
        const val TURN_SECONDS = 2.6f
        const val WAVE_SECONDS = 0.9f

        /** Where the last number is in the Blender file. */
        const val LAST_NUMBER = 0.847f
        const val ARMS = 5
        const val ARM_POINTS = 12
        const val MAX_SPARKS = 130
    }
}

/** Red envelopes, coins and blossoms that fall over the whole screen, each with a swing of its own. */
private class FallingGifts(private val random: Random, models: List<EffectModel>) {

    private inner class Gift(val model: EffectModel, index: Int, count: Int) {
        val column = (index * STRIDE % count + 0.5f) / count - 0.5f
        val isEnvelope = GIFTS[index] == "envelope"
        val size = if (isEnvelope) 0.36f else if (GIFTS[index] == "coin") 0.2f else 0.24f
        val speed = 0.17f + 0.1f * random.nextFloat()
        val spin = (0.8f + 1.2f * random.nextFloat()) * if (random.nextBoolean()) 1f else -1f
        val turn = random.angle()
        val depth = -0.15f - 0.6f * random.nextFloat()

        /** How far it has fallen, in heights of the view. It waits above the top at first. */
        var fallen = -0.6f * random.nextFloat()
    }

    private val gifts = models.mapIndexed { index, model -> Gift(model, index, models.size) }
    private var isFalling = false

    fun update(frame: EffectFrame, size: Float, glow: Float) {
        isFalling = true
        for (gift in gifts) {
            gift.fallen += gift.speed * frame.step
            if (gift.fallen > 1f + 2 * MARGIN) gift.fallen = 0f
            if (gift.fallen <= 0f) {
                gift.model.hide()
                continue
            }
            val sway = sin(frame.time * 1.3f + gift.turn)
            // Things that are further away look smaller, so they need a wider space to fall in.
            val far = 1f - gift.depth / ViewSpace.VIEWER_DISTANCE
            val place = Vec3(
                (gift.column * frame.space.width + sway * size * 0.25f) * far,
                (0.5f + MARGIN - gift.fallen) * frame.space.height * far, gift.depth
            )
            // Envelopes sway, so that their front can be seen. The rest whirls.
            val aside = if (gift.isEnvelope) 0.7f * sin(frame.time * gift.spin + gift.turn) else frame.time * gift.spin + gift.turn
            gift.model.showTurned(place, size * gift.size, glow, 0f, aside, upwards = 0.35f * sway, lean = 0.4f * sway + 0.3f * sin(gift.turn))
        }
    }

    /** The next fall starts above the view again. */
    fun hide() {
        if (!isFalling) return
        isFalling = false
        for (gift in gifts) {
            gift.model.hide()
            gift.fallen = -0.6f * random.nextFloat()
        }
    }

    private companion object {
        const val MARGIN = 0.12f

        /** Has no divisor in common with the number of gifts, so that neighbours in the list fall far apart. */
        const val STRIDE = 7
    }
}

/** The golden goat on its hoard, in front of a red moon. */
private class GoatOnGold(
    random: Random, private val moon: EffectModel, private val hoard: EffectModel, private val goat: EffectModel
) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.7f, fadeOutSeconds = 0.3f)
    private val dust = Dust(random, perSecond = 34f, COIN_GOLD to LightColor(1f, 0.85f, 0.5f), fall = -0.3f)
    private val glints = Glints(random, count = 4) { GLINTS[it.nextInt(GLINTS.size)] }

    override fun update(frame: EffectFrame, lights: LightBatch) {
        dust.update(frame.step, lights)
        val hand = presence.update(frame)
        if (hand == null) {
            listOf(moon, hoard, goat).forEach(EffectModel::hide)
            return
        }
        val full = minOf(hand.size * 1.75f, frame.space.width * 0.47f)
        val center = (hand.center + hand.up * (hand.size * 0.35f)).within(frame.space, full, full)
        val glow = presence.glow
        // The moon rises first, then the goat steps out of it.
        val moonRadius = full * popUp((glow * 1.5f).coerceAtMost(1f))
        val stepOut = ((glow - 0.3f) / 0.7f).coerceIn(0f, 1f)
        val aside = 0.24f * sin(frame.time * 0.9f)
        val upwards = 0.05f * sin(frame.time * 1.4f)
        drawRays(center, moonRadius, frame.time, glow, lights)
        moon.showFlat(center - Vec3(0f, 0f, full * MOON_BEHIND), moonRadius * MOON_SIZE, glow, 0f)
        if (stepOut > 0f) {
            val radius = full * popUp(stepOut)
            for (model in listOf(hoard, goat)) model.showTurned(center, radius, glow, frame.time, aside, upwards)
            glints.draw(frame.step, full * 0.34f, stepOut, lights) {
                center + Vec3(it.x * cos(aside) + it.z * sin(aside), it.y, it.z * cos(aside) - it.x * sin(aside)) * radius
            }
        } else {
            hoard.hide()
            goat.hide()
        }
        if (frame.hand != null) dust.feed(center - Vec3(0f, full * 0.4f, 0f), full, hand.size, frame.step)
    }

    /** Rays that leave the rim of the moon, and lights that run around it. */
    private fun drawRays(center: Vec3, radius: Float, time: Float, glow: Float, lights: LightBatch) {
        repeat(RAYS) {
            val angle = it * TWO_PI / RAYS + time * 0.12f
            val length = radius * (0.16f + 0.1f * sin(time * 2.3f + it * 2.4f))
            val at = center + direction(angle, radius * 1.03f + length)
            lights.streak(at.x, at.y, length, radius * 0.022f, angle, COIN_GOLD, 0.9f * glow, heat = 0.3f)
        }
        repeat(RUNNERS) { runner ->
            lights.line(List(TAIL_POINTS) {
                val behind = it / (TAIL_POINTS - 1f)
                val at = center + direction(runner * TWO_PI / RUNNERS - time * 1.2f + behind * 0.9f, radius * 1.02f)
                LinePoint(
                    at.x, at.y, radius * 0.026f * (1f - 0.7f * behind), COIN_GOLD.mix(LUCKY_RED, behind),
                    1.9f * (1f - behind) * glow, heat = 0.9f * (1f - behind)
                )
            })
        }
    }

    private companion object {
        /** In radii. Far enough that the goat can turn in front of it. */
        const val MOON_BEHIND = 0.45f

        /** Makes up for the distance. */
        const val MOON_SIZE = 1.05f
        const val RAYS = 28
        const val RUNNERS = 3
        const val TAIL_POINTS = 14

        /** Jewels and edges that flash, in the coordinates of the shape. */
        val GLINTS = listOf(
            Vec3(0.6f, -0.26f, 0.2f), Vec3(0.24f, 0.02f, 0.2f), Vec3(-0.27f, 0.03f, 0.18f), Vec3(-0.5f, -0.62f, 0.38f),
            Vec3(0.44f, -0.7f, 0.42f), Vec3(-0.1f, 0.93f, 0.1f), Vec3(-0.85f, -0.6f, 0.2f)
        )
    }
}
