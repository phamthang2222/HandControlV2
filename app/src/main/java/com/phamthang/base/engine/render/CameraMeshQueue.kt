package com.phamthang.base.engine.render

import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.ViewSpace
import com.phamthang.base.engine.render.effect.camera.CameraLook
import com.phamthang.base.engine.render.effect.camera.CameraMesh
import com.phamthang.base.engine.render.effect.camera.Still
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Hands the bent camera images from the main thread to the threads that draw them.
 *
 * The light of an effect takes a frame or two to get there. The camera image waits for it, so that both
 * stay together: the drawing thread tells with [advance] how many frames of light have arrived.
 */
class CameraMeshQueue(val columns: Int, val rows: Int, pieceCapacity: Int) {

    /** What to draw for one frame. Its buffers are not to be moved, as two threads may read them. */
    class Frame internal constructor(gridFloats: Int, pieceFloats: Int) {
        internal val gridData = FloatArray(gridFloats)
        internal val gridBuffer = floatBuffer(gridFloats)
        internal val pieceBuffer = floatBuffer(pieceFloats)

        val grid = Points(gridBuffer)
        val pieces = Points(pieceBuffer)
        var pieceVertices = 0
            internal set
        var still: Still? = null
            internal set
        var look: CameraLook? = null
            internal set
        var isPlain = true
            internal set
    }

    /** The parts of a corner, as OpenGL takes them. */
    class Points(buffer: FloatBuffer) {
        val position: FloatBuffer = buffer.duplicate().apply { position(0) }
        val source: FloatBuffer = buffer.duplicate().apply { position(2) }
        val shade: FloatBuffer = buffer.duplicate().apply { position(4) }
    }

    private val frames = List(FRAMES) {
        Frame((columns + 1) * (rows + 1) * CameraMesh.FLOATS_PER_POINT, pieceCapacity * 3 * CameraMesh.FLOATS_PER_POINT)
    }

    @Volatile
    private var written = 0

    @Volatile
    private var shown = 0

    /** The frame that belongs to the light on the screen, or null while the camera image is shown as it is. */
    val current: Frame? get() = shown.let { if (it == 0) null else frames[it % FRAMES].takeUnless(Frame::isPlain) }

    /** Adds the image that belongs to the frame of light that was just drawn. */
    fun add(mesh: CameraMesh) {
        val frame = frames[(written + 1) % FRAMES]
        frame.isPlain = mesh.isPlain
        if (!mesh.isPlain) {
            mesh.writeGrid(frame.gridData)
            frame.gridBuffer.clear()
            frame.gridBuffer.put(frame.gridData)
            frame.pieceBuffer.clear()
            frame.pieceBuffer.put(mesh.pieces, 0, mesh.pieceFloats)
            frame.pieceVertices = mesh.pieceFloats / CameraMesh.FLOATS_PER_POINT
            frame.still = mesh.still?.inView(mesh.space)
            frame.look = mesh.look?.inView(mesh.space)
        }
        written++
    }

    /** Moves on by [count] frames of light. Never falls far behind, in case one of them got lost. */
    fun advance(count: Int) {
        val newest = written
        shown = (shown + count).coerceIn(maxOf(0, newest - LONGEST_WAIT), newest)
    }

    /** The middle goes from 0 to 1 across the view, and the radius is relative to its height. */
    private fun Still.inView(space: ViewSpace) =
        copy(center = center.inView(space), radius = radius / space.height)

    /** The same, but the radius is relative to half the height. */
    private fun CameraLook.inView(space: ViewSpace) =
        copy(center = center.inView(space), hole = hole * 2 / space.height)

    private fun Vec3.inView(space: ViewSpace) = Vec3(x / space.width + 0.5f, y / space.height + 0.5f, 0f)

    companion object {
        /** One is being written, two may wait, and two may still be read. */
        private const val FRAMES = 6
        private const val LONGEST_WAIT = 2

        private fun floatBuffer(floats: Int): FloatBuffer =
            ByteBuffer.allocateDirect(floats * Float.SIZE_BYTES).order(ByteOrder.nativeOrder()).asFloatBuffer()
    }
}
