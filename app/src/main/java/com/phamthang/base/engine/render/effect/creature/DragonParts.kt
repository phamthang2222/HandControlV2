package com.phamthang.base.engine.render.effect.creature

import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.TWO_PI
import com.phamthang.base.engine.render.effect.angle
import com.phamthang.base.engine.render.effect.direction
import com.phamthang.base.engine.render.effect.nearness
import com.phamthang.base.engine.render.effect.onScreen
import com.phamthang.base.engine.render.effect.shared.Emitter
import com.phamthang.base.engine.render.effect.shared.Joint
import com.phamthang.base.engine.render.effect.shared.LightBatch
import com.phamthang.base.engine.render.effect.shared.LightColor
import com.phamthang.base.engine.render.effect.shared.LinePoint
import com.phamthang.base.engine.render.effect.shared.Particles
import kotlin.math.ceil
import kotlin.math.sin
import kotlin.random.Random

/**
 * What a dragon is made of.
 *
 * @param light color of its sparks and whiskers
 * @param glow color of the air around it
 * @param fall how fast its sparks sink. Those of fire rise.
 * @param paint colors of its body, by the last word of the names of its materials in Blender
 */
internal enum class DragonKind(
    val light: LightColor,
    val glow: LightColor,
    val fall: Float,
    val paint: Map<String, LightColor>
) {
    FIRE(
        light = LightColor(1f, 0.5f, 0.08f), glow = LightColor(1f, 0.07f, 0.02f), fall = -0.6f,
        paint = mapOf(
            "dark" to LightColor(0.25f, 0.004f, 0.002f), "mid" to LightColor(0.62f, 0.028f, 0.007f),
            "rim" to LightColor(1f, 0.42f, 0.06f), "eye" to LightColor(1f, 0.95f, 0.6f)
        )
    ),
    ICE(
        light = LightColor(0.4f, 0.8f, 1f), glow = LightColor(0.05f, 0.25f, 1f), fall = 0.3f,
        paint = mapOf(
            "dark" to LightColor(0.003f, 0.03f, 0.22f), "mid" to LightColor(0.012f, 0.13f, 0.62f),
            "rim" to LightColor(0.25f, 0.75f, 1f), "eye" to LightColor(0.75f, 1f, 1f),
            "belly" to LightColor(0.3f, 0.55f, 0.85f), "bone" to LightColor(0.8f, 0.95f, 1f),
            "flame" to LightColor(0.05f, 0.35f, 1f), "tip" to LightColor(0.5f, 0.88f, 1f)
        )
    );

    companion object {
        /** Colors between those of fire at 0 and those of ice at 1. */
        fun between(chill: Float): Map<String, LightColor> =
            FIRE.paint.mapValues { (name, color) -> color.mix(ICE.paint.getValue(name), chill) }
    }
}

/** Length of a dragon from Blender, compared to its size. */
internal const val BODY = 1.75f

/** The way that the head of a dragon has flown. The body follows it. */
internal class DragonTrail(private val spacing: Float, private val length: Float) {

    /** Newest first. */
    private val past = ArrayDeque<Vec3>()
    private var head: Vec3? = null

    fun clear() {
        past.clear()
        head = null
    }

    /** Flies on for [seconds]. [next] moves the head on by a short time and tells where it is then. */
    fun fly(seconds: Float, next: (step: Float) -> Vec3) {
        val steps = ceil(seconds / LONGEST_STEP).toInt().coerceAtLeast(1)
        repeat(steps) {
            val place = next(seconds / steps)
            head = place
            if (past.isEmpty() || (place - past.first()).length >= spacing) past.addFirst(place)
        }
        while (past.size > length / spacing + 2) past.removeLast()
    }

    /** The line on which a dragon of this [size] lies. */
    fun body(size: Float, time: Float): List<Vec3> {
        val front = head ?: return emptyList()
        // A point right behind the head would make it look aside.
        val rest = if (past.size > 1 && (past.first() - front).length < spacing / 2) past.drop(1) else past
        return slither(listOf(front) + rest, size, time)
    }

    private companion object {
        const val LONGEST_STEP = 0.02f
    }
}

/** Sends waves through a body that lies along [line], from the head to the tail, so that it swims through the air. */
internal fun slither(line: List<Vec3>, size: Float, time: Float): List<Vec3> {
    var behind = 0f
    return line.mapIndexed { index, point ->
        if (index > 0) behind += (point - line[index - 1]).length
        val way = line[maxOf(index - 2, 0)] - line[minOf(index + 2, line.lastIndex)]
        val aside = Vec3(-way.y, way.x, 0f).normalizedOrNull() ?: return@mapIndexed point
        val along = behind / size
        val swing = size * 0.055f * (0.35f + 0.65f * minOf(1f, along * 2f))
        point + aside * (swing * sin(along * WAVES - time * WAVE_SPEED))
    }
}

private const val WAVES = 8.5f
private const val WAVE_SPEED = 6.5f

/** What comes off a dragon as it flies: sparks that rise, or snow that sinks with some great flakes in it. */
internal class Embers(private val random: Random, private val kind: DragonKind) {

    private class Flake(val place: Vec3, val size: Float, val turn: Float) {
        var age = 0f
    }

    private val embers = Particles(MAX_EMBERS)
    private val emitter = Emitter(EMBERS_PER_SECOND)
    private val flakes = ArrayDeque<Flake>()
    private val flakeEmitter = Emitter(FLAKES_PER_SECOND)

    fun update(step: Float, lights: LightBatch) {
        embers.update(step, drag = 1.2f, fall = kind.fall)
        embers.draw(lights, brightness = 1.4f, heat = 0.5f)
        flakes.forEach { it.age += step / FLAKE_SECONDS }
        flakes.removeAll { it.age >= 1f }
        for (flake in flakes) {
            val glow = sin(flake.age * TWO_PI / 2)
            val center = flake.place - Vec3(0f, flake.size * 2.5f * flake.age, 0f)
            lights.snowflake(center, flake.size, kind.light, 1.3f * glow, flake.turn + flake.age)
        }
    }

    fun feed(center: Vec3, radius: Float, size: Float, step: Float) {
        repeat(emitter.count(step)) {
            val at = center.onScreen() + direction(random.angle(), radius * random.nextFloat())
            val speed = direction(random.angle(), size * 0.4f)
            embers.add(
                at.x, at.y, speed.x, speed.y, radius = size * (0.015f + 0.03f * random.nextFloat()),
                color = kind.light, lifetime = 0.5f + 0.7f * random.nextFloat(), endColor = kind.glow
            )
        }
        if (kind == DragonKind.ICE) repeat(flakeEmitter.count(step)) {
            val at = center.onScreen() + direction(random.angle(), radius * (0.4f + random.nextFloat()))
            flakes.addLast(Flake(at, size * (0.07f + 0.08f * random.nextFloat()), random.angle()))
        }
    }

    private companion object {
        const val MAX_EMBERS = 70
        const val EMBERS_PER_SECOND = 45f
        const val FLAKES_PER_SECOND = 9f
        const val FLAKE_SECONDS = 1.6f
    }
}

/** Six arms, each with two twigs. */
private fun LightBatch.snowflake(center: Vec3, size: Float, color: LightColor, brightness: Float, turn: Float) {
    for (arm in 0 until 6) {
        val angle = turn + arm * TWO_PI / 6
        val middle = center + direction(angle, size * 0.5f)
        streak(middle.x, middle.y, size * 0.55f, size * 0.07f, angle, color, brightness, heat = 0.5f)
        for (side in listOf(-1f, 1f)) {
            val way = angle + side * TWO_PI / 6
            val twig = center + direction(angle, size * 0.6f) + direction(way, size * 0.16f)
            streak(twig.x, twig.y, size * 0.2f, size * 0.05f, way, color, brightness, heat = 0.3f)
        }
    }
}

/** Fire or frost that shoots out of a dragon's mouth. */
internal class DragonBreath(private val random: Random, private val kind: DragonKind) {

    private val flames = Particles(MAX_FLAMES)
    private val emitter = Emitter(FLAMES_PER_SECOND)

    fun update(step: Float, lights: LightBatch) {
        flames.update(step, drag = 1.6f, fall = kind.fall * 0.8f)
        flames.draw(lights, brightness = 0.42f, heat = 0.08f)
    }

    /** @param size size of the dragon */
    fun blow(head: Joint, size: Float, step: Float) {
        val nearness = head.position.nearness
        val from = head.mouth(size)
        repeat(emitter.count(step)) {
            val spread = (random.nextFloat() - 0.5f) * 0.4f
            val way = head.forward + head.back * (spread - 0.12f)
            val speed = size * nearness * (1.7f + 1.9f * random.nextFloat())
            flames.add(
                from.x, from.y, way.x * speed, way.y * speed,
                radius = size * nearness * (0.04f + 0.06f * random.nextFloat()),
                color = kind.light, lifetime = 0.3f + 0.45f * random.nextFloat(), endColor = kind.glow
            )
        }
    }

    private companion object {
        const val MAX_FLAMES = 170
        const val FLAMES_PER_SECOND = 230f
    }
}

/** The place in front of the teeth, as seen on the screen. */
private fun Joint.mouth(size: Float) = (position + forward * (size * 0.2f) - back * (size * 0.03f)).onScreen()

/** Two long whiskers that stream back from the nose and wave. */
internal fun LightBatch.whiskers(head: Joint, size: Float, time: Float, color: LightColor, brightness: Float) {
    for (side in listOf(-1f, 1f)) {
        line(List(WHISKER_POINTS) { index ->
            val along = index / (WHISKER_POINTS - 1f)
            val wave = 0.07f * sin(time * 6f - along * 5f + side) * along
            val point = head.position + head.forward * (size * (0.19f - 0.42f * along)) +
                head.back * (size * (0.03f + side * 0.16f * sin(along * 2.2f) + wave))
            val at = point.onScreen()
            LinePoint(at.x, at.y, size * 0.011f * (1.2f - along), color, brightness * (1.2f - along), heat = 0.3f)
        })
    }
}

private const val WHISKER_POINTS = 12
