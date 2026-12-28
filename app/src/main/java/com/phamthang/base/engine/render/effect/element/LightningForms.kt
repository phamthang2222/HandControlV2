package com.phamthang.base.engine.render.effect.element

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
import com.phamthang.base.engine.render.effect.shared.LightBatch
import com.phamthang.base.engine.render.effect.shared.LightColor
import com.phamthang.base.engine.render.effect.shared.LinePoint
import com.phamthang.base.engine.render.effect.shared.Outline
import com.phamthang.base.engine.render.effect.shared.Particles
import com.phamthang.base.engine.render.effect.shared.Stream
import com.phamthang.base.engine.render.effect.shared.ring
import com.phamthang.base.engine.render.effect.showOn
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Lightning: the more fingers, the more of it. A thunderbolt, a tree of lightning, a ball and a wheel
 * of thunderbolts come from Blender. The bolts that flicker are drawn here, as each one is different
 * and has to end at the fingers.
 *
 * @param newModel is called [LIGHTNING_MODELS] times
 */
fun lightningForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to FingerSparks(random, newModel(Part.ONE_FINGER)),
    HandGesture.TWO_FINGERS to LightningTree(random, newModel(Part.TWO_FINGERS)),
    HandGesture.OPEN_PALM to LightningBall(random, newModel(Part.OPEN_PALM)),
    HandGesture.FIST to ThunderCharge(random, newModel(Part.FIST), List(THUNDERBOLTS) { newModel(Part.ONE_FINGER) })
)

private const val THUNDERBOLTS = 7
const val LIGHTNING_MODELS = 4 + THUNDERBOLTS

private val BLUE = LightColor(0.12f, 0.3f, 1f)
private val ICE = LightColor(0.35f, 0.7f, 1f)

/** A jagged path. Points are relative to its ends, so a bolt moves with the hand. */
private class Bolt(random: Random, halvings: Int = 5) {

    private val away = FloatArray((1 shl halvings) + 1)

    init {
        // Halves the path again and again, moving each new middle by about half as much as the last.
        var stride = away.size - 1
        var reach = 1f
        while (stride > 1) {
            for (start in 0 until away.size - 1 step stride) {
                val middle = (away[start] + away[start + stride]) / 2
                away[start + stride / 2] = middle + (random.nextFloat() - 0.5f) * reach
            }
            stride /= 2
            reach *= 0.55f
        }
    }

    /**
     * @param size palm length, which sets how thick the bolt is
     * @param arch how far the middle of the bolt is pushed aside
     */
    fun draw(
        lights: LightBatch,
        from: Vec3,
        to: Vec3,
        size: Float,
        brightness: Float,
        arch: Vec3 = Vec3(0f, 0f, 0f),
        width: Float = 1f
    ) {
        val path = to - from
        val reach = path.length * 0.35f + size * 0.05f + arch.length * 0.3f
        val across = path.normalizedOrNull()?.let { Vec3(-it.y, it.x, 0f) } ?: Vec3(0f, 1f, 0f)
        fun points(halfWidth: Float, color: LightColor, light: Float, heat: Float) = away.indices.map { index ->
            val along = index / (away.size - 1f)
            val point = from + path * along + across * (away[index] * reach) + arch * (4 * along * (1 - along))
            LinePoint(point.x, point.y, size * halfWidth * width, color, light * brightness, heat)
        }
        lights.line(points(0.1f, BLUE, light = 0.35f, heat = 0f))
        lights.line(points(0.022f, ICE, light = 1.8f, heat = 1f))
    }
}

/** Says when it is time to replace the bolts with new ones, which makes them flicker. */
private class Strikes {
    private var since = Float.MAX_VALUE

    fun isDue(step: Float): Boolean {
        since += step
        if (since < SECONDS) return false
        since = 0f
        return true
    }

    private companion object {
        const val SECONDS = 0.055f
    }
}

private fun LightBatch.tip(tip: Vec3, size: Float, brightness: Float) {
    spot(tip.x, tip.y, size * 0.3f, BLUE, 0.45f * brightness)
    spot(tip.x, tip.y, size * 0.09f, ICE, 1.6f * brightness, heat = 1.2f)
}

/** A small thunderbolt that turns above one fingertip, with sparks that lick up to it. */
private class FingerSparks(private val random: Random, private val thunderbolt: EffectModel) : EffectForm {

    private class Wisp(val bolt: Bolt, val angle: Float, val length: Float)

    private val presence = Presence()
    private val strikes = Strikes()
    private var wisps = emptyList<Wisp>()

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return thunderbolt.hide()
        if (strikes.isDue(frame.step)) {
            wisps = List(WISPS) {
                Wisp(Bolt(random, halvings = 4), (random.nextFloat() - 0.5f) * PI.toFloat() * 1.3f, 0.25f + 0.4f * random.nextFloat())
            }
        }
        val upwards = atan2(hand.up.y, hand.up.x)
        for (wisp in wisps) {
            val end = hand.indexTip + direction(upwards + wisp.angle, hand.size * wisp.length)
            wisp.bolt.draw(lights, hand.indexTip, end, hand.size, presence.glow * 0.8f, width = 0.8f)
        }
        lights.tip(hand.indexTip, hand.size, presence.glow)
        val center = hand.indexTip + hand.up * (hand.size * 0.5f)
        lights.spot(center.x, center.y, hand.size * 0.5f, BLUE, 0.35f * presence.glow)
        thunderbolt.showOn(hand, center, hand.size * 0.36f * ease(presence.glow), brightness = 1f, frame.time * 1.5f)
    }

    private companion object {
        const val WISPS = 4
    }
}

/** A tree of lightning that grows out of two fingers, with arcs that jump between their tips. */
private class LightningTree(private val random: Random, private val tree: EffectModel) : EffectForm {

    private class Arc(val bolt: Bolt, val height: Float)
    private class Wisp(val bolt: Bolt, val angle: Float, val length: Float)

    private val presence = Presence()
    private val strikes = Strikes()
    private var arcs = emptyList<Arc>()
    private var wisps = emptyList<Wisp>()
    private var flicker = 1f
    private val sparks = Particles(MAX_SPARKS)
    private val sparkEmitter = Emitter(SPARKS_PER_SECOND)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        sparks.update(frame.step, drag = 2.5f, fall = 2f)
        sparks.draw(lights, brightness = 2f)
        val hand = presence.update(frame) ?: return tree.hide()
        if (strikes.isDue(frame.step)) strike()
        if (frame.hand != null) throwSparks(hand, frame.step)

        val tips = listOf(hand.indexTip, hand.middleTip)
        arcs.forEachIndexed { index, arc ->
            // The arcs rise away from the hand, or they would hide between the fingers.
            val arch = Vec3(hand.up.x, hand.up.y, 0f) * (arc.height * hand.size)
            arc.bolt.draw(lights, tips[0], tips[1], hand.size, presence.glow * (1f - 0.18f * index), arch, width = 1.25f)
        }
        val upwards = atan2(hand.up.y, hand.up.x)
        wisps.forEachIndexed { index, wisp ->
            val start = tips[index % 2]
            val end = start + direction(upwards + wisp.angle, hand.size * wisp.length)
            wisp.bolt.draw(lights, start, end, hand.size, presence.glow * 0.6f)
        }
        tips.forEach { lights.tip(it, hand.size, presence.glow) }
        val radius = hand.size * TREE_RADIUS * ease(presence.glow)
        // The foot of the tree stands between the fingertips.
        val center = (tips[0] + tips[1]) * 0.5f + hand.up * radius
        lights.spot(center.x, center.y, radius * 1.2f, BLUE, 0.35f * flicker * presence.glow)
        tree.showOn(hand, center, radius, flicker * presence.glow, frame.time * 2f)
    }

    private fun strike() {
        flicker = 0.75f + 0.4f * random.nextFloat()
        arcs = List(ARCS) { index -> Arc(Bolt(random), 0.08f + 0.3f * index * (0.7f + 0.6f * random.nextFloat())) }
        wisps = List(WISPS) {
            Wisp(Bolt(random, halvings = 4), (random.nextFloat() - 0.5f) * PI.toFloat(), 0.45f + 0.75f * random.nextFloat())
        }
    }

    private fun throwSparks(hand: HandInSpace, step: Float) = repeat(sparkEmitter.count(step)) {
        val tip = if (random.nextBoolean()) hand.indexTip else hand.middleTip
        val speed = direction(random.angle(), hand.size * (0.8f + 2f * random.nextFloat()))
        sparks.add(
            tip.x, tip.y, speed.x, speed.y,
            radius = hand.size * 0.03f, color = ICE, lifetime = 0.2f + 0.35f * random.nextFloat()
        )
    }

    private companion object {
        const val TREE_RADIUS = 0.85f
        const val ARCS = 3
        const val WISPS = 4
        const val MAX_SPARKS = 90
        const val SPARKS_PER_SECOND = 70f
    }
}

/** A ball of lightning on the open palm, with bolts that run from its core to its shell. */
private class LightningBall(private val random: Random, private val ball: EffectModel) : EffectForm {

    private class Ray(val bolt: Bolt, val angle: Float, val reach: Float)
    private class Crack(val bolt: Bolt, val from: Float, val span: Float)

    private val presence = Presence(fadeInSeconds = 0.35f)
    private val strikes = Strikes()
    private var rays = emptyList<Ray>()
    private var cracks = emptyList<Crack>()

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return ball.hide()
        if (strikes.isDue(frame.step)) {
            rays = List(RAYS) { index ->
                // A few bolts break out of the shell.
                val reach = if (index < 3) 1.4f + 0.5f * random.nextFloat() else 0.75f + 0.25f * random.nextFloat()
                Ray(Bolt(random), random.angle(), reach)
            }
            cracks = List(CRACKS) { Crack(Bolt(random, halvings = 4), random.angle(), 0.5f + 0.9f * random.nextFloat()) }
        }
        val glow = presence.glow
        val center = hand.center
        val radius = hand.size * RADIUS * ease(glow) * (1f + 0.03f * sin(frame.time * 19f))
        lights.spot(center.x, center.y, radius * 1.7f, BLUE, 0.4f * glow)
        lights.spot(center.x, center.y, radius * 0.4f, ICE, 1.8f * glow, heat = 1.3f)
        lights.ring(center, radius, hand.size * 0.14f, BLUE, 0.6f * glow)
        ball.showOn(hand, center, radius, brightness = glow, frame.time * 2f)
        for (ray in rays) {
            ray.bolt.draw(lights, center, center + direction(ray.angle, radius * ray.reach), hand.size, glow * 0.75f)
        }
        for (crack in cracks) {
            val from = center + direction(crack.from, radius)
            val to = center + direction(crack.from + crack.span, radius)
            val arch = direction(crack.from + crack.span / 2, radius * (1f - cos(crack.span / 2)))
            crack.bolt.draw(lights, from, to, hand.size, glow * 0.8f, arch)
        }
    }

    private companion object {
        const val RADIUS = 0.95f
        const val RAYS = 9
        const val CRACKS = 3
    }
}

/** Short zigzags that shoot straight into the fist. */
private val ZIGZAGS = FistStyle(
    colors = ICE to BLUE,
    stream = Stream(perSecond = 34f, seconds = 0.42f, tail = 0.4f, points = 7, halfWidth = 0.03f) { progress, mote ->
        val kink = (if ((progress * 9f).toInt() % 2 == 0) 0.16f else -0.16f) * (1f - progress)
        val way = direction(mote.a * TWO_PI, 1f)
        way * ((2.2f + 1.4f * mote.b) * (1f - progress)) + Vec3(-way.y, way.x, 0f) * kink
    },
    outline = Outline.torn(teeth = 17, depth = 0.55f)
)

/**
 * A turning wheel of lightning around the fist, which draws bolts out of the sky. Opening the hand sends
 * lightning to all sides. Thunderbolts stay in the air, and sparks jump between them.
 */
private class ThunderCharge(private val random: Random, private val wheel: EffectModel, thunderbolts: List<EffectModel>) :
    ChargedForm(random, ZIGZAGS, Floaters(thunderbolts, random, Drift(size = 0.4f, sway = 0.1f, bob = 0.16f, pace = 2.2f, tumble = 1.6f))) {

    private class Crawler(val bolt: Bolt, val from: Float, val span: Float, val distance: Float)
    private class Jump(val bolt: Bolt, val pair: Int)
    private class Strike(val angle: Float) {
        lateinit var trunk: Bolt
        lateinit var branch: Bolt
        var fork = 0f
        var bend = 0f
    }

    private val strikes = Strikes()
    private var isStriking = false
    private var crawlers = emptyList<Crawler>()
    private var called = emptyList<Strike>()
    private var thunder = emptyList<Strike>()
    private var jumps = emptyList<Jump>()

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val radius = hand.size * (0.95f + 0.35f * full) * glow
        wheel.showOn(hand, hand.center, radius, brightness = 0.4f + 0.8f * full, phase)
        if (isStriking) {
            crawlers = List(2 + (3 * full).toInt()) {
                Crawler(
                    Bolt(random, halvings = 4), random.angle(), 0.8f + 1.4f * random.nextFloat(),
                    distance = 0.55f + 0.5f * random.nextFloat()
                )
            }
            called = List((3.4f * full).toInt()) { Strike(random.angle()).also(::reshape) }
        }
        lights.spot(hand.center.x, hand.center.y, hand.size * (0.9f + 0.8f * full), BLUE, 0.5f * glow)
        lights.spot(hand.center.x, hand.center.y, hand.size * 0.45f * full, ICE, glow, heat = 1f)
        for (crawler in crawlers) {
            val distance = hand.size * crawler.distance * (0.9f + 0.3f * full)
            val from = hand.center + direction(crawler.from, distance)
            val to = hand.center + direction(crawler.from + crawler.span, distance)
            val arch = direction(crawler.from + crawler.span / 2, distance * (1f - cos(crawler.span / 2)))
            crawler.bolt.draw(lights, from, to, hand.size, glow * (0.4f + 0.6f * full), arch)
        }
        for (strike in called) {
            val from = hand.center + direction(strike.angle, hand.size * 5f)
            val to = hand.center + direction(strike.angle, hand.size * 0.5f)
            strike.trunk.draw(lights, from, to, hand.size, 0.9f * full * glow, width = 1.2f)
        }
    }

    override fun hideCharge() = wheel.hide()

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) {
        isStriking = strikes.isDue(frame.step)
        for (floater in floaters) {
            lights.spot(floater.center.x, floater.center.y, floater.radius * 1.5f, BLUE, 0.55f * floater.glow)
        }
        if (floaters.size < 2) return
        if (isStriking) jumps = List(JUMPS) { Jump(Bolt(random, halvings = 4), random.nextInt(floaters.size)) }
        for (jump in jumps) {
            val from = floaters[jump.pair % floaters.size]
            val to = floaters.filter { it !== from }.minBy { (it.center - from.center).length }
            jump.bolt.draw(lights, from.center, to.center, from.radius * 2.4f, 0.8f * minOf(from.glow, to.glow))
        }
    }

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) {
        thunder = List(STRIKES) { Strike(angle = (it + random.nextFloat() * 0.7f) * TWO_PI / STRIKES).also(::reshape) }
    }

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val left = 1f - age / THUNDER_SECONDS
        if (left <= 0f) return false
        // Far enough to leave the screen wherever the hand is.
        val reach = frame.space.width + frame.space.height
        for (strike in thunder) {
            if (isStriking) reshape(strike)
            val end = hand.center + direction(strike.angle + strike.bend, reach * 0.6f)
            strike.trunk.draw(lights, hand.center, end, hand.size, 1.2f * left, width = 1.8f)
            val fork = hand.center + (end - hand.center) * 0.25f
            val branchEnd = fork + direction(strike.angle + strike.fork, reach * 0.18f)
            strike.branch.draw(lights, fork, branchEnd, hand.size, 0.7f * left)
        }
        return true
    }

    private fun reshape(strike: Strike) {
        strike.trunk = Bolt(random, halvings = 6)
        strike.branch = Bolt(random)
        strike.fork = (random.nextFloat() - 0.5f) * 2f
        strike.bend = (random.nextFloat() - 0.5f) * 0.25f
    }

    private companion object {
        const val STRIKES = 8
        const val JUMPS = 3
        const val THUNDER_SECONDS = 0.7f
    }
}
