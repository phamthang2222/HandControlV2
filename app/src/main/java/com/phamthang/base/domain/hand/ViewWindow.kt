package com.phamthang.base.domain.hand

/** Goes between the view and the luma image. The view crops the image at the sides or at the top and bottom. */
internal class ViewWindow(val luma: LumaPyramid, private val turn: ImageTurn, val viewAspect: Float) {
    private val sensorAspect = luma.width / luma.height.toFloat()

    /** Width divided by height of the upright image. */
    val imageAspect = if (turn.isSideways) 1 / sensorAspect else sensorAspect
    private val visibleWidth = minOf(1f, viewAspect / imageAspect)

    /** The part of the height of the image that the view shows. */
    val visibleHeight = minOf(1f, imageAspect / viewAspect)

    fun toView(x: Float, y: Float): ViewPoint {
        val upright = turn.toUpright((x + 0.5f) / luma.width, (y + 0.5f) / luma.height)
        return ViewPoint((upright.x - 0.5f) / visibleWidth + 0.5f, (upright.y - 0.5f) / visibleHeight + 0.5f)
    }

    fun toLuma(point: ViewPoint, into: FloatArray, at: Int) =
        uprightToLuma((point.x - 0.5f) * visibleWidth + 0.5f, (point.y - 0.5f) * visibleHeight + 0.5f, into, at)

    /** Takes a point of the whole upright image, as the detection gives it. */
    fun uprightToLuma(x: Float, y: Float, into: FloatArray, at: Int) {
        val sensor = turn.toSensor(x, y)
        into[at] = sensor.x * luma.width - 0.5f
        into[at + 1] = sensor.y * luma.height - 0.5f
    }
}
