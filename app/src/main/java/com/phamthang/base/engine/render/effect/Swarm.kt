package com.phamthang.base.engine.render.effect

import com.phamthang.base.domain.hand.Vec3
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * How the shapes of a [Swarm] fly. Lengths are in palm lengths and times in seconds.
 *
 * @param reach how far they get from the hand
 * @param size radius of the biggest ones
 * @param climb how fast they gain height. Below 0 they fall.
 * @param sway how far they swing from side to side on the way
 * @param tumble how fast they turn over, in radians per second. 0 keeps their front to the viewer.
 * @param speed how fast they play their animation
 */
class Flight(
    val seconds: Float,
    val reach: Float,
    val size: Float,
    val climb: Float = 0f,
    val sway: Float = 0f,
    val tumble: Float = 0f,
    val speed: Float = 1f
)

/** Shapes that fly out of a hand together, each on a path of its own. */
class Swarm(private val models: List<EffectModel>, private val random: Random, private val flight: Flight) {

    private class Path(val angle: Float, val reach: Float, val size: Float, val delay: Float, val turn: Float)

    private var paths = emptyList<Path>()

    fun start() {
        val first = random.angle()
        paths = models.indices.map { index ->
            Path(
                angle = first + (index + 0.6f * random.nextFloat()) * TWO_PI / models.size,
                reach = 0.45f + 0.55f * random.nextFloat(),
                size = 0.6f + 0.4f * random.nextFloat(),
                delay = 0.12f * random.nextFloat(),
                turn = random.angle()
            )
        }
    }

    fun hide() = models.forEach(EffectModel::hide)

    /**
     * Draws the shapes on their way.
     *
     * @param onEach adds light to a shape, given its place, its radius and how bright it is
     * @return false once all of them are gone
     */
    fun draw(hand: HandInSpace, age: Float, onEach: (Vec3, Float, Float) -> Unit = { _, _, _ -> }): Boolean {
        val progress = age / flight.seconds
        if (progress >= 1f) {
            hide()
            return false
        }
        paths.zip(models) { path, model ->
            val time = age - path.delay
            if (time <= 0f) return@zip model.hide()
            val out = flight.reach * path.reach * (1f - exp(-time * SLOWDOWN))
            val swing = flight.sway * sin(time * SWING_SPEED + path.turn)
            val center = hand.center + Vec3(
                cos(path.angle) * out + swing,
                sin(path.angle) * out + flight.climb * time * time,
                0f
            ) * hand.size
            val glow = minOf(1f, time * 8f, (1f - progress) * 4f)
            val radius = hand.size * flight.size * path.size * (0.35f + 0.65f * minOf(1f, time * 4f))
            onEach(center, radius, glow)
            show(model, path, time, center, radius, glow)
        }
        return true
    }

    private fun show(model: EffectModel, path: Path, time: Float, center: Vec3, radius: Float, glow: Float) {
        val roll = (path.turn - HALF_TURN) * 0.25f + 0.35f * sin(time * 2.5f + path.turn)
        val turn = path.turn + time * flight.tumble
        val lean = if (flight.tumble == 0f) 0f else turn
        // Rolls on the screen first and then turns around its own height.
        val up = Vec3(-sin(roll), cos(roll), 0f)
        val right = Vec3(cos(roll) * cos(lean), sin(roll) * cos(lean), -sin(lean))
        model.show(center, right, up, right cross up, radius, glow, time * flight.speed + path.turn)
    }

    private companion object {
        const val SLOWDOWN = 2.6f
        const val SWING_SPEED = 3.2f
        const val HALF_TURN = TWO_PI / 2
    }
}
