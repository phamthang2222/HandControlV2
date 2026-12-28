package com.phamthang.base.engine.render.effect.shared

import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.angle
import com.phamthang.base.engine.render.effect.direction
import kotlin.random.Random

/**
 * Small lights that come off a shape and drift away.
 *
 * @param colors each light has a colour between these two
 * @param fall how fast they sink. Below 0 they rise.
 * @param endColor what they turn into as they burn out, if that is another colour
 */
class Dust(
    private val random: Random,
    perSecond: Float,
    private val colors: Pair<LightColor, LightColor>,
    private val fall: Float,
    private val endColor: LightColor? = null
) {
    private val particles = Particles((perSecond * LONGEST_SECONDS).toInt() + 1)
    private val emitter = Emitter(perSecond)

    /** Moves the lights on and draws them. */
    fun update(step: Float, lights: LightBatch) {
        particles.update(step, drag = 1.1f, fall = fall)
        particles.draw(lights, brightness = 1.8f, heat = 0.65f)
    }

    /**
     * Adds new lights.
     *
     * @param spread how far from [center] they appear
     * @param size length of the palm, which sets how big they are
     */
    fun feed(center: Vec3, spread: Float, size: Float, step: Float) = repeat(emitter.count(step)) {
        val way = direction(random.angle(), spread * (0.25f + 0.75f * random.nextFloat()))
        val color = colors.first.mix(colors.second, random.nextFloat())
        particles.add(
            center.x + way.x, center.y + way.y,
            speedX = way.x * 0.2f + (random.nextFloat() - 0.5f) * size * 0.5f,
            speedY = way.y * 0.2f - fall * size * 0.5f * random.nextFloat(),
            radius = size * (0.013f + 0.03f * random.nextFloat()),
            color = color,
            lifetime = SHORTEST_SECONDS + (LONGEST_SECONDS - SHORTEST_SECONDS) * random.nextFloat(),
            endColor = endColor ?: color
        )
    }

    private companion object {
        const val SHORTEST_SECONDS = 0.5f
        const val LONGEST_SECONDS = 1.5f
    }
}
