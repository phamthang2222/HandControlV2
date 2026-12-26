package com.phamthang.base.engine.render.scene

import android.opengl.GLES20
import com.phamthang.base.domain.hand.ViewPoint
import com.phamthang.base.engine.render.linkProgram
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/** The shader of one [scene], with the picture that it reads. */
internal class SceneProgram(val scene: Scene, assets: SceneAssets) {

    private val program = linkProgram(VERTEX_SHADER, assets.shader(scene))
    private val sprites = scene.sprites?.let { assets.texture(it, repeats = false, hasMipmaps = true) } ?: 0
    private val position = GLES20.glGetAttribLocation(program, "aPosition")
    private val range = uniform("uRange")
    private val time = uniform("uTime")
    private val pan = uniform("uPan")
    private val cameraMap = uniform("uCameraMap")
    private val corners = uniform("uCorners")
    private val presence = uniform("uPresence")
    private val noiseSampler = uniform("uNoise")
    private val cameraSampler = uniform("uCamera")
    private val spriteSampler = uniform("uSprites")
    private val quad: FloatBuffer = ByteBuffer.allocateDirect(QUAD.size * Float.SIZE_BYTES)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .put(QUAD)
        .apply { position(0) }

    /** Fills the bound framebuffer. [camera] is a copy of the camera image, or 0 without one. */
    fun draw(geometry: SceneGeometry, frame: ShownFrame, seconds: Float, noise: Int, camera: Int) {
        val toView = geometry.toView
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glUseProgram(program)
        glUniform4f(range, geometry.range)
        glUniform4f(cameraMap, toView)
        GLES20.glUniform1f(time, seconds)
        GLES20.glUniform2f(pan, toView.offsetX * 2 - 1, toView.offsetY * 2 - 1)
        GLES20.glUniform2fv(corners, frame.corners.size, geometry.local(frame.corners).toFloats(), 0)
        GLES20.glUniform1f(presence, frame.presence)
        bind(noiseSampler, NOISE_UNIT, noise)
        bind(cameraSampler, CAMERA_UNIT, camera)
        bind(spriteSampler, SPRITE_UNIT, sprites)

        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glEnableVertexAttribArray(position)
        GLES20.glVertexAttribPointer(position, 2, GLES20.GL_FLOAT, false, 0, quad)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, QUAD.size / 2)
        GLES20.glDisableVertexAttribArray(position)
    }

    fun release() {
        GLES20.glDeleteProgram(program)
        if (sprites != 0) GLES20.glDeleteTextures(1, intArrayOf(sprites), 0)
    }

    private fun uniform(name: String) = GLES20.glGetUniformLocation(program, name)

    private fun bind(sampler: Int, unit: Int, texture: Int) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0 + unit)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture)
        GLES20.glUniform1i(sampler, unit)
    }

    private companion object {
        // Unit 0 belongs to CameraView, and unit 1 to the filter that shows the scene.
        const val NOISE_UNIT = 2
        const val CAMERA_UNIT = 3
        const val SPRITE_UNIT = 4
        val QUAD = floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f)

        const val VERTEX_SHADER = """
            attribute vec2 aPosition;
            varying vec2 vPoint;
            uniform vec4 uRange;
            void main() {
                gl_Position = vec4(aPosition * 2.0 - 1.0, 0.0, 1.0);
                vPoint = aPosition * uRange.xy + uRange.zw;
            }
        """
    }
}

/** x, y, x, y and so on, as OpenGL takes them. */
internal fun List<ViewPoint>.toFloats(): FloatArray =
    FloatArray(size * 2) { index -> this[index / 2].let { if (index % 2 == 0) it.x else it.y } }

internal fun glUniform4f(location: Int, map: PlaneMap) =
    GLES20.glUniform4f(location, map.scaleX, map.scaleY, map.offsetX, map.offsetY)
