package com.phamthang.base.engine.render.effect.tech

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
import com.phamthang.base.engine.render.effect.shared.Gathering
import com.phamthang.base.engine.render.effect.shared.HeldForm
import com.phamthang.base.engine.render.effect.shared.LightBatch
import com.phamthang.base.engine.render.effect.shared.LightColor
import com.phamthang.base.engine.render.effect.shared.LinePoint
import com.phamthang.base.engine.render.effect.shared.Outline
import com.phamthang.base.engine.render.effect.shared.SPIN_MODELS
import com.phamthang.base.engine.render.effect.shared.Spin
import com.phamthang.base.engine.render.effect.shared.Stream
import com.phamthang.base.engine.render.effect.shared.TWIN_SPIN_MODELS
import com.phamthang.base.engine.render.effect.shared.halo
import com.phamthang.base.engine.render.effect.shared.overFingers
import com.phamthang.base.engine.render.effect.shared.overIndex
import com.phamthang.base.engine.render.effect.shared.star
import com.phamthang.base.engine.render.effect.shared.withSpin
import com.phamthang.base.engine.render.effect.shared.withTwinSpin
import com.phamthang.base.engine.render.effect.showOn
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

/**
 * An old video game made of cubes: a coin, a ship that shoots at aliens, a hero with treasures and a
 * bomb that throws out coins. They come from Blender; shots and square sparks are drawn here.
 *
 * @param newModel is called [ARCADE_MODELS] times
 */
fun arcadeForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to SpinningCoin(random, newModel(Part.ONE_FINGER))
        .withSpin(newModel, Spin(radius = 0.35f, colors = COIN to MAGENTA, lights = 1, turns = 0.45f)),
    HandGesture.TWO_FINGERS to AlienFight(random, newModel(SHIP), ALIENS.map(newModel))
        .withTwinSpin(newModel, Spin(radius = 0.29f, colors = AQUA to INDIGO, lights = 1)),
    HandGesture.OPEN_PALM to Hero(random, newModel(Part.OPEN_PALM)),
    HandGesture.FIST to PixelBomb(random, newModel(BOMB), newModel(BLAST), List(LOOT) { newModel(if (it % 2 == 0) Part.ONE_FINGER else HEART) })
)

private const val LOOT = 9
const val ARCADE_MODELS = 8 + LOOT + SPIN_MODELS + TWIN_SPIN_MODELS
private const val HEART = "loose_heart"
private const val SHIP = "${Part.TWO_FINGERS}_ship"
private val ALIENS = listOf("a", "b", "a").map { "${Part.TWO_FINGERS}_alien_$it" }
private const val BOMB = "${Part.FIST}_bomb"
private const val BLAST = "${Part.FIST}_blast"

private val COIN = LightColor(1f, 0.6f, 0.08f)
private val MAGENTA = LightColor(1f, 0.15f, 0.6f)
private val AQUA = LightColor(0.05f, 0.75f, 1f)
private val INDIGO = LightColor(0.18f, 0.1f, 0.9f)

/** A small square with hard edges. */
private fun LightBatch.pixel(x: Float, y: Float, half: Float, color: LightColor, brightness: Float) = line(
    listOf(
        LinePoint(x - half, y, half * 1.5f, color, brightness, heat = 0.3f * brightness),
        LinePoint(x + half, y, half * 1.5f, color, brightness, heat = 0.3f * brightness)
    )
)

/** Square sparks that move in steps, as on an old screen. */
private class PixelSparks(private val random: Random, capacity: Int) {

    private class Spark(
        val x: Float, val y: Float, val speedX: Float, val speedY: Float, val half: Float, val color: LightColor, val seconds: Float
    ) {
        var age = 0f
    }

    private val sparks = ArrayDeque<Spark>()
    private val most = capacity

    fun add(center: Vec3, count: Int, size: Float, speed: Float, colors: List<LightColor>) = repeat(count) {
        if (sparks.size == most) sparks.removeFirst()
        val way = direction(random.angle(), size * speed * (0.3f + 0.7f * random.nextFloat()))
        sparks.addLast(
            Spark(
                center.x, center.y, way.x, way.y, size * (0.018f + 0.022f * random.nextFloat()),
                colors[random.nextInt(colors.size)], 0.5f + 0.5f * random.nextFloat()
            )
        )
    }

    fun update(step: Float, lights: LightBatch) {
        sparks.forEach { it.age += step }
        sparks.removeAll { it.age >= it.seconds }
        for (spark in sparks) {
            val grid = spark.half * 2f
            val time = spark.age * (1f - 0.35f * spark.age / spark.seconds)
            val x = floor((spark.x + spark.speedX * time) / grid) * grid
            val y = floor((spark.y + spark.speedY * time - spark.half * 25f * time * time) / grid) * grid
            lights.pixel(x, y, spark.half, spark.color, 1.6f * (1f - spark.age / spark.seconds))
        }
    }
}

/** A coin that spins and hops. Every hop knocks off sparks. */
private class SpinningCoin(random: Random, model: EffectModel) : HeldForm(model, radius = 0.42f, speed = 2.4f) {

    private val sparks = PixelSparks(random, capacity = 40)
    private var lastHop = 0

    override fun place(hand: HandInSpace, time: Float) = hand.overIndex(0.55f)

    override fun drawLights(
        hand: HandInSpace, center: Vec3, size: Float, glow: Float, frame: EffectFrame, lights: LightBatch
    ) {
        lights.halo(center, size * 0.9f, COIN, 0.35f * glow)
        // Blocks in a ring that light up one after the other.
        for (block in 0 until BLOCKS) {
            val angle = block * TWO_PI / BLOCKS
            val at = center + direction(angle, size * 1.5f)
            val behind = ((frame.time * 0.9f) - block / BLOCKS.toFloat()).mod(1f)
            lights.pixel(at.x, at.y, hand.size * 0.022f, if (block % 2 == 0) COIN else MAGENTA, (0.3f + 1.5f * (1f - behind)) * glow)
        }
        val hop = (frame.time * HOPS_PER_SECOND).toInt()
        if (hop != lastHop && frame.hand != null) {
            sparks.add(center - hand.up * size, count = 7, hand.size, speed = 1.8f, listOf(COIN, MAGENTA))
        }
        lastHop = hop
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) = sparks.update(frame.step, lights)

    private companion object {
        const val BLOCKS = 16
        const val HOPS_PER_SECOND = 1.2f
    }
}

/** A ship above two fingers that shoots at a row of aliens. Those that are hit come back later. */
private class AlienFight(private val random: Random, private val ship: EffectModel, private val aliens: List<EffectModel>) :
    EffectForm {

    /** A shot on its way up. [height] is in palm lengths above the ship. */
    private class Shot(val x: Float) {
        var height = 0.35f
    }

    private val presence = Presence(fadeInSeconds = 0.35f)
    private val sparks = PixelSparks(random, capacity = 90)
    private val shots = ArrayDeque<Shot>()
    private val emitter = Emitter(SHOTS_PER_SECOND)

    /** Seconds until each alien is back. */
    private val missing = FloatArray(aliens.size)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        sparks.update(frame.step, lights)
        val hand = presence.update(frame)
        if (hand == null) {
            shots.clear()
            ship.hide()
            aliens.forEach(EffectModel::hide)
            return
        }
        val glow = presence.glow
        val base = hand.overFingers(0.42f)
        val steer = 0.55f * sin(frame.time * 1.5f)
        val at = base + hand.right * (hand.size * steer)
        val radius = hand.size * SHIP_RADIUS * ease(glow)
        lights.halo(at, radius, INDIGO, 0.5f * glow)
        ship.showOn(hand, at, radius, glow, frame.time)
        val flame = at - hand.up * (radius * 0.95f)
        val flicker = if ((frame.time * 12f).toInt() % 2 == 0) 1f else 0.6f
        for (side in listOf(-1f, 1f)) {
            val jet = flame + hand.right * (radius * 0.28f * side)
            lights.streak(jet.x, jet.y, radius * 0.3f * flicker, radius * 0.1f, TWO_PI / 4, COIN, 1.5f * glow, heat = 0.6f)
        }
        if (frame.hand != null) repeat(emitter.count(frame.step)) { shots.addLast(Shot(steer)) }
        showAliens(hand, base, frame, lights)
        moveShots(hand, base, frame, lights)
    }

    /** Aliens march to and fro in steps. */
    private fun alienAcross(index: Int, time: Float): Float {
        val march = floor(sin(time * 0.9f) * 4f) / 4f
        return (index - (aliens.size - 1) / 2f) * 0.62f + 0.28f * march
    }

    private fun showAliens(hand: HandInSpace, base: Vec3, frame: EffectFrame, lights: LightBatch) =
        aliens.forEachIndexed { index, alien ->
            missing[index] = (missing[index] - frame.step).coerceAtLeast(0f)
            if (missing[index] > 0f) return@forEachIndexed alien.hide()
            val at = base + (hand.right * alienAcross(index, frame.time) + hand.up * ALIENS_ABOVE) * hand.size
            alien.showOn(hand, at, hand.size * ALIEN_RADIUS * ease(presence.glow), presence.glow, frame.time + index * 0.7f)
            lights.spot(at.x, at.y, hand.size * 0.42f, MAGENTA, 0.28f * presence.glow)
        }

    private fun moveShots(hand: HandInSpace, base: Vec3, frame: EffectFrame, lights: LightBatch) {
        for (shot in shots) {
            shot.height += frame.step * SHOT_SPEED
            val at = base + (hand.right * shot.x + hand.up * shot.height) * hand.size
            lights.streak(at.x, at.y, hand.size * 0.1f, hand.size * 0.03f, TWO_PI / 4, AQUA, 2f * presence.glow, heat = 1f)
            val hit = aliens.indices.firstOrNull {
                missing[it] == 0f && shot.height >= ALIENS_ABOVE && abs(alienAcross(it, frame.time) - shot.x) < 0.24f
            }
            if (hit != null) {
                missing[hit] = RETURN_SECONDS
                shot.height = Float.MAX_VALUE
                sparks.add(at, count = 22, hand.size, speed = 2.2f, listOf(MAGENTA, COIN, AQUA))
            }
        }
        shots.removeAll { it.height > HIGHEST_SHOT }
    }

    private companion object {
        const val SHIP_RADIUS = 0.42f
        const val ALIEN_RADIUS = 0.26f
        const val ALIENS_ABOVE = 1.45f
        const val SHOTS_PER_SECOND = 3.5f
        const val SHOT_SPEED = 3f
        const val HIGHEST_SHOT = 3f
        const val RETURN_SECONDS = 1.1f
    }
}

private class Hero(random: Random, model: EffectModel) : HeldForm(model, radius = 1.4f, speed = 1.5f) {

    private val sparks = PixelSparks(random, capacity = 50)
    private val emitter = Emitter(perSecond = 26f)

    override fun place(hand: HandInSpace, time: Float) = hand.center

    override fun drawLights(
        hand: HandInSpace, center: Vec3, size: Float, glow: Float, frame: EffectFrame, lights: LightBatch
    ) {
        lights.halo(center, size, INDIGO, 0.32f * glow)
        lights.halo(center, size * 0.55f, AQUA, 0.2f * glow)
        if (frame.hand == null) return
        repeat(emitter.count(frame.step)) {
            sparks.add(center, count = 1, hand.size, speed = 2.6f, listOf(AQUA, MAGENTA, COIN))
        }
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) = sparks.update(frame.step, lights)
}

/** Snakes of pixels that crawl to the bomb in steps, as on an old screen. */
private val SNAKES = FistStyle(
    colors = COIN to MAGENTA,
    stream = Stream(perSecond = 17f, seconds = 1.3f, tail = 0.3f, points = 12, halfWidth = 0.06f) { progress, mote ->
        val steps = floor((1f - progress) * 14f)
        // Every other step goes along, and the ones in between go across.
        val along = ceil(steps / 2f) * 0.46f
        val across = floor(steps / 2f) * 0.46f * (0.3f + 0.7f * mote.b) * if (mote.a < 0.5f) 1f else -1f
        when (mote.number % 4) {
            0 -> Vec3(along, across, 0f)
            1 -> Vec3(across, along, 0f)
            2 -> Vec3(-along, across, 0f)
            else -> Vec3(across, -along, 0f)
        }
    },
    outline = Outline.polygon(4)
)

/** They march around the bomb in a square. */
private val MARCHING: Gathering = { seat, full, phase ->
    val way = (seat.share + phase * 0.14f).mod(1f) * 4f
    val half = 1.9f - 0.8f * full
    val on = (way % 1f * 2f - 1f) * half
    when (way.toInt()) {
        0 -> Vec3(on, half, 0f)
        1 -> Vec3(half, -on, 0f)
        2 -> Vec3(-on, -half, 0f)
        else -> Vec3(-half, on, 0f)
    }
}

/**
 * A bomb that blinks faster and faster. Opening the hand sets it off. Coins and lives hop about on the
 * screen, ready to be collected.
 */
private class PixelBomb(
    random: Random,
    private val bomb: EffectModel,
    private val blast: EffectModel,
    loot: List<EffectModel>
) : ChargedForm(
    random, SNAKES,
    Floaters(
        loot, random,
        Drift(size = 0.36f, sway = 0.2f, bob = 0.26f, pace = 2f, rock = 0f, exit = 2f, stride = 0.07f, speed = 3f, gather = MARCHING)
    )
) {

    private val sparks = PixelSparks(random, capacity = 120)
    private val emitter = Emitter(perSecond = 50f)

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val isLit = (phase * phase * 0.9f).mod(1f) < 0.5f
        val radius = hand.size * (1.05f + 0.15f * full) * glow
        lights.halo(hand.center, radius * 0.9f, if (isLit) MAGENTA else INDIGO, (0.25f + 0.2f * full) * glow)
        bomb.showOn(hand, hand.center, radius, brightness = if (isLit) 1.3f else 0.75f, phase)
        val fuse = hand.center + (hand.right * 0.25f + hand.up * 0.97f) * radius
        lights.star(fuse, radius * 0.45f, COIN, glow, turn = floor(phase * 8f) * TWO_PI / 16)
        if (frame.hand != null) {
            repeat(emitter.count(frame.step)) { sparks.add(fuse, count = 1, hand.size, speed = 1.6f, listOf(COIN, MAGENTA)) }
        }
    }

    override fun hideCharge() = bomb.hide()

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEach {
        val color = if (it.seat.number % 2 == 0) COIN else MAGENTA
        lights.spot(it.center.x, it.center.y, it.radius * 1.6f, INDIGO, 0.6f * it.glow)
        // Four pixels that blink around it in turn.
        val turn = (frame.time * 6f + it.seat.number).toInt()
        for (corner in 0 until 4) {
            val light = if ((turn + corner) % 4 == 0) 1.6f else 0.35f
            val x = if (corner == 0 || corner == 3) -1.25f else 1.25f
            val y = if (corner < 2) 1.25f else -1.25f
            lights.pixel(it.center.x + x * it.radius, it.center.y + y * it.radius, it.radius * 0.1f, color, light * it.glow)
        }
    }

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) {
        sparks.add(hand.center, count = 90, hand.size, speed = 5.5f, listOf(COIN, MAGENTA, AQUA))
    }

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val left = 1f - age / BLAST_SECONDS
        if (left > 0f) {
            blast.showOn(
                hand, hand.center, hand.size * (0.6f + 2.4f * (1f - left * left)), brightness = 1.3f * left, age * 1.5f
            )
            for (echo in 0 until ECHOES) drawSquare(hand, age - echo * 0.1f, if (echo % 2 == 0) COIN else MAGENTA, lights)
        } else {
            blast.hide()
        }
        return left > 0f
    }

    /** A square that grows in steps. */
    private fun drawSquare(hand: HandInSpace, age: Float, color: LightColor, lights: LightBatch) {
        val progress = age / BLAST_SECONDS
        if (progress !in 0f..1f) return
        val half = hand.size * 3.2f * floor(progress * 9f + 1f) / 9f
        val corners = listOf(-half to -half, half to -half, half to half, -half to half)
        corners.forEachIndexed { index, (x, y) ->
            val (toX, toY) = corners[(index + 1) % corners.size]
            lights.line(listOf(x to y, toX to toY).map { (cornerX, cornerY) ->
                LinePoint(
                    hand.center.x + cornerX, hand.center.y + cornerY, hand.size * 0.06f, color, 1.5f * (1f - progress), heat = 0.3f
                )
            })
        }
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) = sparks.update(frame.step, lights)

    private companion object {
        const val BLAST_SECONDS = 0.8f
        const val ECHOES = 3
    }
}
