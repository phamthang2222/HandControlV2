package com.phamthang.base.engine.render.scene

import com.phamthang.base.domain.hand.ViewPoint
import com.phamthang.base.domain.template.TemplateKind

/** A scale and an offset: x * [scaleX] + [offsetX], y * [scaleY] + [offsetY]. */
data class PlaneMap(val scaleX: Float, val scaleY: Float, val offsetX: Float, val offsetY: Float) {
    fun inverse() = PlaneMap(1 / scaleX, 1 / scaleY, -offsetX / scaleX, -offsetY / scaleY)

    /** This map first, then [next]. */
    infix fun then(next: PlaneMap) = PlaneMap(
        scaleX * next.scaleX,
        scaleY * next.scaleY,
        offsetX * next.scaleX + next.offsetX,
        offsetY * next.scaleY + next.offsetY
    )
}

/**
 * Where a scene lies in the view. Here, y points up, as in OpenGL.
 *
 * @property range from the scene texture, 0 to 1, to the points that the shader works with
 * @property toView from those points to the view, 0 to 1
 */
data class SceneGeometry(val range: PlaneMap, val toView: PlaneMap) {

    /** From the view to the scene texture. */
    val viewToTexture: PlaneMap get() = toView.inverse() then range.inverse()

    /** [corners] of the view as the shader sees them. */
    fun local(corners: List<ViewPoint>): List<ViewPoint> = toView.inverse().let { map ->
        corners.map { ViewPoint(it.x * map.scaleX + map.offsetX, it.y * map.scaleY + map.offsetY) }
    }

    companion object {
        /** The frame lies within these limits of the shader's points, with some room to spare. */
        private const val FRAME_X = 1.5f
        private const val FRAME_Y = 1.1f
        private val WINDOW = PlaneMap(3.2f, 2.4f, -1.6f, -1.2f)

        /** Smaller frames show a part of the scene instead of all of it. */
        private const val MIN_SCALE = 0.12f

        fun of(kind: TemplateKind, corners: List<ViewPoint>, aspect: Float): SceneGeometry = when (kind) {
            TemplateKind.REVERSE_EFFECTS -> SceneGeometry(
                range = PlaneMap(2 * aspect, 2f, -aspect, -1f),
                toView = PlaneMap(0.5f / aspect, 0.5f, 0.5f, 0.5f)
            )

            // The texture covers just the frame, so it is sharp and costs the same at any size.
            TemplateKind.HAND_TRACKING -> {
                val left = corners.minOf { it.x }
                val right = corners.maxOf { it.x }
                val bottom = corners.minOf { it.y }
                val top = corners.maxOf { it.y }
                // In units of half the view height.
                val scale = maxOf((right - left) * aspect / FRAME_X, (top - bottom) / FRAME_Y, MIN_SCALE)
                SceneGeometry(
                    range = WINDOW,
                    toView = PlaneMap(scale / aspect / 2, scale / 2, (left + right) / 2, (bottom + top) / 2)
                )
            }
        }
    }
}
