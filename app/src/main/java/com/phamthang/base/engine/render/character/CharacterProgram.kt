package com.phamthang.base.engine.render.character

import android.opengl.GLES20
import com.phamthang.base.engine.render.linkProgram
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/** Draws a [CharacterPicture]. Belongs to the GL context that created it. */
internal class CharacterProgram {

    private val program = linkProgram(VERTEX_SHADER, FRAGMENT_SHADER)
    private val point = GLES20.glGetAttribLocation(program, "aPoint")
    private val coord = GLES20.glGetAttribLocation(program, "aCoord")
    private val color = GLES20.glGetAttribLocation(program, "aColor")
    private val upward = GLES20.glGetUniformLocation(program, "uUpward")
    private val kind = GLES20.glGetUniformLocation(program, "uKind")
    private val sheet = GLES20.glGetUniformLocation(program, "uSheet")
    private var buffer: FloatBuffer = allocate(INITIAL_FLOATS)

    /** Draws over what is there, and leaves unit 0 active, as CameraView expects. */
    fun draw(picture: CharacterPicture, isUpsideDown: Boolean) {
        if (buffer.capacity() < picture.vertices.size) buffer = allocate(picture.vertices.size)
        buffer.position(0)
        buffer.put(picture.vertices)
        GLES20.glUseProgram(program)
        GLES20.glUniform1f(upward, if (isUpsideDown) -1f else 1f)
        GLES20.glUniform1i(sheet, 1)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        point(point, size = 2, offset = 0)
        point(coord, size = 2, offset = 2)
        point(color, size = 4, offset = 4)
        GLES20.glEnable(GLES20.GL_BLEND)
        // The colors are already multiplied by their opacity.
        GLES20.glBlendFuncSeparate(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA, GLES20.GL_ZERO, GLES20.GL_ONE)
        for (part in picture.parts) {
            GLES20.glUniform1f(kind, part.kind.ordinal.toFloat())
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, part.texture)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, part.first, part.count)
        }
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ZERO)
        intArrayOf(point, coord, color).forEach(GLES20::glDisableVertexAttribArray)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    }

    private fun point(attribute: Int, size: Int, offset: Int) {
        buffer.position(offset)
        GLES20.glEnableVertexAttribArray(attribute)
        GLES20.glVertexAttribPointer(
            attribute, size, GLES20.GL_FLOAT, false, CharacterPicture.FLOATS_PER_VERTEX * Float.SIZE_BYTES, buffer
        )
    }

    fun release() = GLES20.glDeleteProgram(program)

    private fun allocate(floats: Int): FloatBuffer =
        ByteBuffer.allocateDirect(floats * Float.SIZE_BYTES).order(ByteOrder.nativeOrder()).asFloatBuffer()

    private companion object {
        const val INITIAL_FLOATS = 8 * 1024

        const val VERTEX_SHADER = """
            uniform float uUpward;
            attribute vec2 aPoint;
            attribute vec2 aCoord;
            attribute vec4 aColor;
            varying highp vec2 vCoord;
            varying vec4 vColor;
            void main() {
                gl_Position = vec4(aPoint.x, aPoint.y * uUpward, 0.0, 1.0);
                vCoord = aCoord;
                vColor = aColor;
            }
        """

        // Kinds as in CharacterPicture.Kind. Light covers what is behind it for the most part, because
        // it would not show in front of a white wall if it was only added to it.
        const val FRAGMENT_SHADER = """
            precision mediump float;
            varying highp vec2 vCoord;
            varying vec4 vColor;
            uniform float uKind;
            uniform sampler2D uSheet;
            void main() {
                if (uKind > 1.5) {
                    gl_FragColor = texture2D(uSheet, vCoord) * vColor.a;
                } else if (uKind > 0.5) {
                    float near = max(1.0 - length(vCoord), 0.0);
                    float light = near * near * vColor.a;
                    vec3 color = mix(vColor.rgb, vec3(1.0), 0.6 * near);
                    gl_FragColor = vec4(color * light, light * 0.7);
                } else {
                    float away = abs(vCoord.y);
                    float light = (1.0 - away * away) * (1.0 - 0.45 * away) * vColor.a;
                    float core = 1.0 - smoothstep(0.0, 0.42, away);
                    vec3 color = mix(vColor.rgb, vec3(1.0), 0.75 * core * vColor.a);
                    gl_FragColor = vec4(color * light, light * 0.85);
                }
            }
        """
    }
}
