package com.phamthang.base.engine.render.effect.camera

import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.EffectModel
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.TWO_PI
import com.phamthang.base.engine.render.effect.direction
import com.phamthang.base.engine.render.effect.shared.ChargedForm
import com.phamthang.base.engine.render.effect.shared.Drift
import com.phamthang.base.engine.render.effect.shared.Floaters
import com.phamthang.base.engine.render.effect.shared.Joint
import com.phamthang.base.engine.render.effect.shared.LightBatch
import com.phamthang.base.engine.render.effect.shared.LightColor
import com.phamthang.base.engine.render.effect.shared.LinePoint
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

internal val ORIGIN = Vec3(0f, 0f, 0f)

/** Turns a vector on the screen, counterclockwise. */
internal fun Vec3.turned(angle: Float) = Vec3(x * cos(angle) - y * sin(angle), x * sin(angle) + y * cos(angle), z)

/** Which way a hand points on the screen. */
internal val HandInSpace.pointing: Vec3 get() = Vec3(up.x, up.y, 0f).normalizedOrNull() ?: Vec3(0f, 1f, 0f)

/** The corners of an even shape around 0. The first one points up. */
internal fun corners(count: Int, radius: Float, turn: Float = 0f): List<Vec3> =
    List(count) { direction(it * TWO_PI / count + TWO_PI / 4 + turn, radius) }

/**
 * Lays a piece of the camera image on the screen.
 *
 * @param corners around [center]
 * @param from the place in the image that its middle shows
 * @param zoom how much of the image it shows. Below 1 it magnifies.
 * @param turn how far the image is turned in it, in radians
 * @param shade above 1 makes the image brighter
 */
internal fun CameraMesh.facet(
    center: Vec3, corners: List<Vec3>, from: Vec3 = center, zoom: Float = 1f, turn: Float = 0f, shade: Float = 1f
) = piece(corners.map { corner ->
    val source = corner.turned(turn) * zoom
    MeshPoint(center.x + corner.x, center.y + corner.y, from.x + source.x, from.y + source.y, shade)
})

/** Draws the outline of a [facet]. */
internal fun LightBatch.frame(center: Vec3, corners: List<Vec3>, halfWidth: Float, color: LightColor, brightness: Float) =
    line(
        corners.map { LinePoint(center.x + it.x, center.y + it.y, halfWidth, color, brightness, heat = 0.35f * brightness) },
        isClosed = true
    )

/** A smooth line. [point] gets the part of the way, from 0 to 1. */
internal inline fun LightBatch.curve(points: Int, isClosed: Boolean = false, point: (Float) -> LinePoint) =
    line(List(points) { point(it / (if (isClosed) points else points - 1).toFloat()) }, isClosed)

/** A loose shape that [ChargedForm.drawAround] draws, instead of a model from Blender. */
private object DrawnShape : EffectModel {
    override fun show(center: Vec3, right: Vec3, up: Vec3, normal: Vec3, radius: Float, brightness: Float, phase: Float) = Unit
    override fun showAlong(size: Float, brightness: Float, spine: (behindHead: Float) -> Joint) = Unit
    override fun hide() = Unit
}

/** Loose shapes without models. */
internal fun drawnFloaters(count: Int, random: Random, drift: Drift) = Floaters(List(count) { DrawnShape }, random, drift)

/** Where a hand has been in the last [seconds], the newest place first. */
internal class Trail(private val seconds: Float) {

    class Step(val place: Vec3, val size: Float) {
        /** From 0 when it is new to 1 when it goes away. */
        var age = 0f
            internal set
    }

    private val steps = ArrayDeque<Step>()
    val places: List<Step> get() = steps

    /** How fast the hand moves now, in palm lengths per second. */
    var speed = 0f
        private set

    /** The way it moves now, as a unit vector. It stays as it was while the hand rests. */
    var way = Vec3(0f, 1f, 0f)
        private set

    fun update(place: Vec3?, size: Float, step: Float) {
        steps.forEach { it.age += step / seconds }
        while (steps.isNotEmpty() && steps.last().age >= 1f) steps.removeLast()
        if (place == null) {
            speed = 0f
            return
        }
        val last = steps.firstOrNull()
        if (last != null && step > 0f) {
            val moved = place - last.place
            val now = moved.length / (size * step)
            speed += (now - speed) * 0.4f
            if (now > MOVING) way = (way * 0.6f + (moved.normalizedOrNull() ?: way) * 0.4f).normalizedOrNull() ?: way
        }
        steps.addFirst(Step(Vec3(place.x, place.y, 0f), size))
    }

    fun clear() = steps.clear()

    private companion object {
        const val MOVING = 0.6f
    }
}

/** A swing that dies down: 1 at the start, then back and forth around 0. */
internal fun settling(age: Float, pace: Float, calm: Float): Float = kotlin.math.exp(-age * calm) * cos(age * pace)

/** Goes up and down between 0 and 1 in straight lines, once for every whole number. */
internal fun zigzag(value: Float): Float = 1f - abs(2f * value.mod(1f) - 1f)
