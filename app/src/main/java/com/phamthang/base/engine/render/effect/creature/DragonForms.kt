package com.phamthang.base.engine.render.effect.creature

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
import com.phamthang.base.engine.render.effect.nearness
import com.phamthang.base.engine.render.effect.onScreen
import com.phamthang.base.engine.render.effect.shared.ChargedForm
import com.phamthang.base.engine.render.effect.shared.Curve
import com.phamthang.base.engine.render.effect.shared.Drift
import com.phamthang.base.engine.render.effect.shared.Dust
import com.phamthang.base.engine.render.effect.shared.FistStyle
import com.phamthang.base.engine.render.effect.shared.Floater
import com.phamthang.base.engine.render.effect.shared.Floaters
import com.phamthang.base.engine.render.effect.shared.LightBatch
import com.phamthang.base.engine.render.effect.shared.Orbit
import com.phamthang.base.engine.render.effect.shared.Outline
import com.phamthang.base.engine.render.effect.shared.Particles
import com.phamthang.base.engine.render.effect.shared.Stream
import com.phamthang.base.engine.render.effect.shared.burst
import com.phamthang.base.engine.render.effect.showFlat
import com.phamthang.base.engine.render.effect.showOn
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Dragons: a small one that plays around a finger, one of fire and one of ice that fly around the screen,
 * one that chases a pearl around the palm and breathes fire, and an egg from which either a great dragon of
 * fire or one of ice hatches.
 *
 * The dragons come from Blender with a spine of bones. The code lays that spine along a path, so a
 * dragon slithers after its own head and trails behind a hand that moves.
 *
 * @param newModel is called [DRAGON_MODELS] times
 */
fun dragonForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to FingerDragon(
        random, newModel("${Part.ONE_FINGER}_red"), newModel("${Part.ONE_FINGER}_occluder")
    ),
    HandGesture.TWO_FINGERS to DragonPair(
        random, newModel("${Part.TWO_FINGERS}_red"),
        newModel("${Part.TWO_FINGERS}_jade").apply { paint(DragonKind.ICE.paint) }
    ),
    HandGesture.OPEN_PALM to PearlChase(
        random, newModel("${Part.OPEN_PALM}_dragon"), newModel("${Part.OPEN_PALM}_pearl")
    ),
    HandGesture.FIST to DragonEgg(
        random, newModel("${Part.FIST}_egg"), newModel("${Part.FIST}_dragon"),
        newModel("${Part.FIST}_dragon").apply { paint(DragonKind.ICE.paint) },
        List(PEARLS) { newModel("loose_pearl") }
    )
)

private const val PEARLS = 6
const val DRAGON_MODELS = 9 + PEARLS

private val GOLD = DragonKind.FIRE.light
private val CRIMSON = DragonKind.FIRE.glow

/**
 * A small dragon that plays around the index finger. It climbs up the finger, leaps off its tip, flies a
 * loop to either side and comes back, now slowly and now in a rush.
 */
private class FingerDragon(
    random: Random,
    private val dragon: EffectModel,
    /** Stands in for the finger: it is black, so the camera image shows, and hides what is behind it. */
    private val finger: EffectModel
) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.5f, fadeOutSeconds = 0.25f)
    private val embers = Embers(random, DragonKind.FIRE)
    private val breath = DragonBreath(random, DragonKind.FIRE)

    /** Where the head has been, seen from the fingertip, so the whole dragon moves along with the hand. */
    private val trail = DragonTrail(spacing = SIZE * 0.03f, length = SIZE * BODY)
    private var flown = 0f

    override fun update(frame: EffectFrame, lights: LightBatch) {
        embers.update(frame.step, lights)
        breath.update(frame.step, lights)
        val hand = presence.update(frame)
        if (hand == null) {
            trail.clear()
            flown = 0f
            dragon.hide()
            return finger.hide()
        }
        trail.fly(frame.step) { step ->
            flown = (flown + pace(frame.time) * step).mod(LOOP.length)
            wander(LOOP.at(flown), frame.time)
        }
        val along = (hand.indexTip - hand.indexBase).normalizedOrNull() ?: hand.up
        val across = along cross TOWARDS_VIEWER
        val stretch = maxOf((hand.indexTip - hand.indexBase).length / hand.size, 0.5f) / FINGER
        val path = Curve(trail.body(SIZE, frame.time).map {
            val height = if (it.y < 0f) it.y * stretch else it.y
            hand.indexTip + (across * it.x + along * height + TOWARDS_VIEWER * it.z) * hand.size
        })
        val size = hand.size * SIZE
        val spine = path.spine(size) { point ->
            // Backs point away from the finger, and above it away from its tip.
            val height = (point - hand.indexTip) dot along
            point - hand.indexTip - along * (height - maxOf(0f, height) * 0.5f)
        }
        val head = spine(0f)
        lights.spot(hand.indexTip.x, hand.indexTip.y, hand.size * 0.9f, CRIMSON, 0.3f * presence.glow)
        dragon.showAlong(size, presence.glow, spine)
        finger.show(hand.indexTip, across, along, TOWARDS_VIEWER, hand.size, brightness = 1f, phase = 0f)
        lights.whiskers(head, size, frame.time, GOLD, 0.7f * presence.glow)
        if (frame.hand == null) return
        embers.feed(head.position, hand.size * 0.3f, hand.size * 0.8f, frame.step)
        if (flown / LOOP.length in BREATH) breath.blow(head, size, frame.step)
    }

    /** Speed in palm lengths per second. */
    private fun pace(time: Float) = 2.3f + 0.9f * sin(time * 1.7f) + 0.5f * sin(time * 2.9f)

    /** Leads the head off its way, so no two rounds are the same. Close to the finger it keeps to it. */
    private fun wander(place: Vec3, time: Float): Vec3 {
        val freedom = ((hypot(place.x, place.z) - COIL) / 0.5f).coerceIn(0f, 1f)
        return place + Vec3(sin(time * 1.3f), sin(time * 1.9f + 1f), sin(time * 1.1f + 2f)) * (0.16f * freedom)
    }

    private companion object {
        val TOWARDS_VIEWER = Vec3(0f, 0f, 1f)

        /** Size of the dragon in palm lengths. */
        const val SIZE = 1.7f

        /** Length of the finger for which [LOOP] is made, in palm lengths. */
        const val FINGER = 0.9f

        /** How far from the middle of the finger the dragon climbs. */
        const val COIL = 0.24f
        const val COIL_STEPS = 11

        /** The part of the way on which it breathes fire. */
        val BREATH = 0.52f..0.66f

        /** One round. x is across the finger, y along it from the tip, and z towards the viewer. */
        val LOOP: Curve = run {
            val climb = List(COIL_STEPS) { step ->
                val used = step / (COIL_STEPS - 1f)
                val angle = -PI.toFloat() / 2 + TWO_PI * 1.6f * used
                Vec3(cos(angle) * COIL, -FINGER + (FINGER + 0.15f) * used, sin(angle) * COIL)
            }
            val leap = listOf(
                Vec3(-0.05f, 0.5f, 0.35f), Vec3(0.55f, 0.85f, 0.45f), Vec3(1.05f, 0.6f, 0.2f), Vec3(1f, 0.05f, -0.1f),
                Vec3(0.55f, -0.1f, -0.35f), Vec3(0.05f, 0.4f, -0.4f), Vec3(-0.4f, 0.95f, -0.1f), Vec3(-0.95f, 0.85f, 0.25f),
                Vec3(-1.15f, 0.2f, 0.35f), Vec3(-0.75f, -0.45f, 0.4f), Vec3(-0.1f, -0.75f, 0.45f),
                Vec3(0.4f, -0.95f, 0.1f)
            )
            Curve(Curve.smooth(climb + leap + climb.first(), steps = 10))
        }
    }
}

/** A dragon of fire and one of ice that shoot out of two fingertips and chase each other around the screen. */
private class DragonPair(random: Random, fire: EffectModel, ice: EffectModel) : EffectForm {

    private class Flier(val kind: DragonKind, val model: EffectModel, random: Random) {
        val trail = DragonTrail(spacing = 0.05f, length = MAX_LENGTH)
        val embers = Embers(random, kind)
        val breath = DragonBreath(random, kind)
    }

    private val presence = Presence(fadeInSeconds = 0.4f, fadeOutSeconds = 0.6f)
    private val fliers = listOf(Flier(DragonKind.FIRE, fire, random), Flier(DragonKind.ICE, ice, random))

    /** Keeps the dragons of two hands apart. */
    private val start = random.angle()
    private var age = 0f

    override fun update(frame: EffectFrame, lights: LightBatch) {
        for (flier in fliers) {
            flier.embers.update(frame.step, lights)
            flier.breath.update(frame.step, lights)
        }
        val hand = presence.update(frame)
        if (hand == null) {
            age = 0f
            return fliers.forEach {
                it.trail.clear()
                it.model.hide()
            }
        }
        val before = age
        age += frame.step
        fliers.forEachIndexed { index, flier ->
            val fingertip = if (index == 0) hand.indexTip else hand.middleTip
            var time = before
            flier.trail.fly(frame.step) { step ->
                time += step
                val gone = ease((time / LEAVE_SECONDS).coerceAtMost(1f))
                fingertip + (around(time, index, frame.space) - fingertip) * gone
            }
            draw(flier, fingertip, hand.size, frame, lights)
            val isBreathing = age > LEAVE_SECONDS && (age + index * BREATH_EVERY / 2).mod(BREATH_EVERY) < BREATH_SECONDS
            if (isBreathing && frame.hand != null) flier.breath.blow(flier.head(frame), frame.dragonSize, frame.step)
        }
    }

    private fun draw(flier: Flier, fingertip: Vec3, handSize: Float, frame: EffectFrame, lights: LightBatch) {
        val glow = presence.glow
        val size = frame.dragonSize
        val head = flier.head(frame)
        val at = head.position.onScreen()
        // The fingertip burns or freezes for as long as its dragon is out.
        val pulse = 1f + 0.15f * sin(frame.time * 6f + flier.kind.ordinal * 2f)
        lights.spot(fingertip.x, fingertip.y, handSize * 0.55f * pulse, flier.kind.glow, 0.7f * glow)
        lights.spot(fingertip.x, fingertip.y, handSize * 0.16f * pulse, flier.kind.light, glow, heat = 0.7f)
        lights.spot(at.x, at.y, size * 0.5f, flier.kind.glow, 0.45f * glow)
        flier.model.showAlong(size, glow, flier.spine(frame))
        lights.whiskers(head, size, frame.time + flier.kind.ordinal, flier.kind.light, 0.8f * glow)
        if (frame.hand != null) flier.embers.feed(head.position, size * 0.35f, size * 0.55f, frame.step)
    }

    private val EffectFrame.dragonSize get() = minOf(space.height * SIZE, MAX_LENGTH / BODY)

    private fun Flier.head(frame: EffectFrame) = spine(frame)(0f)

    /**
     * Without a side to turn to, backs point to the right of the way that the dragon flies. That is outwards on
     * its rounds, and they do not flip over where it flies straight away from the middle of the screen.
     */
    private fun Flier.spine(frame: EffectFrame) =
        Curve(trail.body(frame.dragonSize, frame.time)).spine(frame.dragonSize) { Vec3(0f, 0f, 0f) }

    /** The way along the edges of the screen. The two are always on opposite sides, and one is nearer in turns. */
    private fun around(time: Float, index: Int, space: ViewSpace): Vec3 {
        val angle = start + index * PI.toFloat() + time * TURN_SPEED + 0.25f * sin(time * 1.1f + index)
        val reach = 0.35f + 0.045f * sin(time * 2.3f + index * 2f)
        val near = 0.35f + 0.75f * sin(time * 0.8f + index * PI.toFloat())
        val far = 1f / Vec3(0f, 0f, near).nearness
        // The head sticks out sideways where the body goes up or down, so the sides need more room.
        return Vec3(cos(angle) * (reach - 0.04f) * space.width * far, sin(angle) * reach * space.height * far, near)
    }

    private companion object {
        /** Size of a dragon as a part of the height of the screen. */
        const val SIZE = 0.38f

        /** The longest that a body gets, in units of the scene. */
        const val MAX_LENGTH = 3.4f
        const val TURN_SPEED = 1.35f
        const val LEAVE_SECONDS = 1.3f
        const val BREATH_EVERY = 4f
        const val BREATH_SECONDS = 1f
    }
}

/** A dragon that chases a pearl around the palm and breathes fire now and then. */
private class PearlChase(
    random: Random,
    private val dragon: EffectModel,
    private val pearl: EffectModel
) : EffectForm {

    private class Moment(val time: Float, val center: Vec3)

    private val presence = Presence(fadeInSeconds = 0.7f, fadeOutSeconds = 0.3f)
    private val embers = Embers(random, DragonKind.FIRE)
    private val breath = DragonBreath(random, DragonKind.FIRE)

    /** Where the hand has been, newest first. The body flies through it, so it trails behind. */
    private val past = ArrayDeque<Moment>()

    override fun update(frame: EffectFrame, lights: LightBatch) {
        embers.update(frame.step, lights)
        breath.update(frame.step, lights)
        val hand = presence.update(frame)
        if (hand == null) {
            past.clear()
            dragon.hide()
            return pearl.hide()
        }
        past.addFirst(Moment(frame.time, hand.center))
        while (past.last().time < frame.time - PATH_POINTS * PATH_STEP) past.removeLast()

        val glow = presence.glow
        val growth = ease(glow)
        drawPearl(hand, frame.time, lights)

        var newest = 0
        val path = Curve(List(PATH_POINTS) { index ->
            val time = frame.time - index * PATH_STEP
            while (newest < past.lastIndex && past[newest].time > time) newest++
            past[newest].center + orbit(time, hand) * (hand.size * (0.3f + 0.7f * growth))
        })
        val size = hand.size * SIZE * growth
        val spine = path.spine(size) { it - hand.center }
        val head = spine(0f)
        val at = head.position.onScreen()
        lights.spot(at.x, at.y, size * 0.45f, CRIMSON, 0.4f * glow)
        dragon.showAlong(size, glow, spine)
        lights.whiskers(head, size, frame.time, GOLD, 0.8f * glow)
        if (frame.hand == null) return
        embers.feed(head.position, size * 0.3f, hand.size, frame.step)
        if (frame.time.mod(BREATH_EVERY) < BREATH_SECONDS && glow == 1f) breath.blow(head, size, frame.step)
    }

    /** The way around the palm, in palm lengths. It never closes, so no two rounds are the same. */
    private fun orbit(time: Float, hand: HandInSpace): Vec3 {
        val angle = time * TURN_SPEED
        val radius = 1.12f + 0.15f * sin(angle * 2.6f) + 0.05f * sin(angle * 8f)
        return hand.right * (cos(angle) * radius) + hand.up * (sin(angle) * radius) +
            Vec3(0f, 0f, 0.35f * sin(angle * 1.7f))
    }

    private fun drawPearl(hand: HandInSpace, time: Float, lights: LightBatch) {
        val glow = presence.glow
        val pulse = 1f + 0.08f * sin(time * 5f)
        val center = hand.center
        lights.spot(center.x, center.y, hand.size * 1.5f, CRIMSON, 0.3f * glow)
        lights.spot(center.x, center.y, hand.size * 0.8f * pulse, GOLD, 0.5f * glow)
        lights.spot(center.x, center.y, hand.size * 0.3f * pulse, GOLD, 1f * glow, heat = 0.8f)
        pearl.showFlat(center, hand.size * 0.24f * ease(glow) * pulse, glow, time * 2f)
    }

    private companion object {
        const val PATH_POINTS = 80
        const val PATH_STEP = 0.045f
        const val SIZE = 2.7f
        const val TURN_SPEED = 1.9f
        const val BREATH_EVERY = 3f
        const val BREATH_SECONDS = 0.9f
    }
}

/** A long stream of fire and one of ice that wind around each other, like dragons in a fight. */
private val TWIN_STREAMS = FistStyle(
    colors = GOLD to CRIMSON,
    stream = Stream(
        perSecond = 15f, seconds = 1.3f, tail = 0.42f, points = 16, halfWidth = 0.08f,
        color = { DragonKind.entries[it.number % 2].light }
    ) { progress, mote ->
        val left = 1f - progress
        val angle = mote.number % 2 * PI.toFloat() + progress * 6.5f + (mote.a - 0.5f) * 0.4f
        val reach = 3f * left + 0.2f * sin(progress * 16f + mote.b * 3f) * left
        Vec3(cos(angle) * reach, sin(angle) * reach * 0.8f, 0f)
    },
    outline = Outline.petals(count = 9, depth = 0.3f),
    spin = 1.2f
)

/**
 * An egg that trembles in the fist and glows red and blue in turns. Opening the hand lets a great dragon out,
 * and only chance knows whether it is one of fire or of ice. The pearls that it guards float across the sky.
 */
private class DragonEgg(
    private val random: Random,
    private val egg: EffectModel,
    fireDragon: EffectModel,
    iceDragon: EffectModel,
    pearls: List<EffectModel>
) : ChargedForm(
    random, TWIN_STREAMS,
    Floaters(pearls, random, Drift(size = 0.42f, sway = 0.12f, bob = 0.2f, rock = 0.2f, circling = 0.16f, gather = Orbit.ATOM)),
    keepsStage = true
) {

    /** A dragon with everything that comes off it. */
    private class Hatchling(val kind: DragonKind, val model: EffectModel, random: Random) {
        val trails = Dust(random, perSecond = 50f, kind.light to kind.glow, fall = kind.fall)
        val embers = Embers(random, kind)
        val breath = DragonBreath(random, kind)
    }

    private val hatchlings = listOf(
        Hatchling(DragonKind.FIRE, fireDragon, random), Hatchling(DragonKind.ICE, iceDragon, random)
    )

    /** The one that came out last. */
    private var hatched = hatchlings.first()
    private val shells = Particles(SHELLS)

    override val waveColors get() = hatched.kind.light to hatched.kind.glow

    /** The way that the dragon flies, from the hand to beyond the edge of the screen. */
    private var route = emptyList<Vec3>()

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val radius = hand.size * (0.95f + 0.2f * full) * glow
        val tremble = hand.right * (hand.size * 0.05f * full * sin(frame.time * 41f))
        val center = hand.center + tremble
        val chill = 0.5f - 0.5f * cos(frame.time * COLOR_SPEED)
        val aura = DragonKind.FIRE.glow.mix(DragonKind.ICE.glow, chill)
        lights.spot(center.x, center.y, radius * 1.5f, aura, (0.3f + 0.3f * full) * glow)
        // Light breaks out of the shell.
        for (ray in 0 until RAYS) {
            val angle = ray * TWO_PI / RAYS + phase * 0.25f
            val flicker = 0.6f + 0.4f * sin(frame.time * 9f + ray * 2.3f)
            val length = radius * (0.6f + 1.1f * full * flicker)
            val middle = center + direction(angle, length)
            val color = DragonKind.entries[ray % 2].light
            lights.streak(middle.x, middle.y, length, radius * 0.09f, angle, color, 0.8f * full * flicker * glow, heat = 0.4f)
        }
        egg.paint(DragonKind.between(chill))
        egg.showOn(hand, center, radius, brightness = 0.7f + 0.6f * full, phase * 0.6f)
        if (frame.hand != null) hatchlings.forEach { it.embers.feed(center, radius, hand.size, frame.step / 2) }
    }

    override fun hideCharge() = egg.hide()

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEach {
        lights.spot(it.center.x, it.center.y, it.radius * 2f, hatched.kind.glow, 0.6f * it.glow)
        hatched.trails.feed(it.center, it.radius, it.radius * 2.2f, frame.step / floaters.size)
    }

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) {
        hatchlings.forEach { it.model.hide() }
        hatched = hatchlings.random(random)
        shells.burst(hand, SHELLS, speed = 6f, waveColors, random)
        // Fly away from the nearer edge first.
        val side = if (hand.center.x > 0f) -1f else 1f
        val stops = ROUTE.map { Vec3(it.x * side * frame.space.width, it.y * frame.space.height, it.z) }
        route = Curve.smooth(listOf(hand.center, hand.center + hand.up * (hand.size * 1.2f)) + stops, steps = 12)
    }

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val used = age / FLIGHT_SECONDS
        if (used >= 1f) {
            hatched.model.hide()
            return false
        }
        val flown = (used * (route.size - 1)).coerceAtLeast(0.01f)
        val last = flown.toInt()
        val head = route[last] + (route[last + 1] - route[last]) * (flown - last)
        val size = minOf(hand.size * 3.6f, frame.space.height * 0.55f)
        val spine = Curve(slither(listOf(head) + route.subList(0, last + 1).asReversed(), size, frame.time))
            .spine(size) { it - Vec3(0f, frame.space.height * 0.12f, it.z - 0.2f) }
        val joint = spine(0f)
        val at = joint.position.onScreen()
        lights.spot(at.x, at.y, size * 0.7f, hatched.kind.glow, 0.45f)
        hatched.model.showAlong(size, brightness = 0.7f, spine)
        lights.whiskers(joint, size, frame.time, hatched.kind.light, 0.9f)
        hatched.embers.feed(joint.position, size * 0.35f, hand.size * 1.4f, frame.step)
        if (used in BREATH) hatched.breath.blow(joint, size, frame.step)
        return true
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) {
        for (hatchling in hatchlings) {
            hatchling.embers.update(frame.step, lights)
            hatchling.breath.update(frame.step, lights)
            hatchling.trails.update(frame.step, lights)
        }
        shells.update(frame.step, drag = 1.8f, fall = 2f)
        shells.draw(lights, brightness = 2f)
    }

    private companion object {
        const val SHELLS = 120
        const val RAYS = 14

        /** How fast the egg turns from red to blue and back, in radians per second. */
        const val COLOR_SPEED = 4f
        const val FLIGHT_SECONDS = 5.2f
        val BREATH = 0.42f..0.68f

        /** Once around the screen and towards the viewer. x and y are relative to the visible area. */
        val ROUTE = listOf(
            Vec3(0.34f, 0.3f, 0.2f), Vec3(0f, 0.38f, 0.6f), Vec3(-0.32f, 0.2f, 1f), Vec3(-0.24f, -0.1f, 1.5f),
            Vec3(0.1f, -0.2f, 1.7f), Vec3(0.3f, 0.02f, 1.4f), Vec3(0.16f, 0.3f, 0.9f), Vec3(-0.2f, 0.62f, 0.5f),
            Vec3(-0.5f, 1.1f, 0.2f), Vec3(-0.6f, 1.7f, 0f)
        )
    }
}
