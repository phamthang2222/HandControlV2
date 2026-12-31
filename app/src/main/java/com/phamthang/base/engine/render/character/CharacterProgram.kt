package com.phamthang.base.engine.render.character

import android.opengl.GLES20
import com.phamthang.base.engine.render.linkProgram
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/** Draws a [CharacterPicture]. Belongs to the GL context that created it. */
internal class CharacterProgram {

    /** Two shaders, so that the characters on the fingers do not pay for the patterns of the effects. */
    private val plain = Shader(FRAGMENT_SHADER)
    private val patterns = Shader(PATTERN_SHADER)
    private var buffer: FloatBuffer = allocate(INITIAL_FLOATS)

    private class Shader(source: String) {
        val program = linkProgram(VERTEX_SHADER, source)
        val point = GLES20.glGetAttribLocation(program, "aPoint")
        val coord = GLES20.glGetAttribLocation(program, "aCoord")
        val color = GLES20.glGetAttribLocation(program, "aColor")
        val upward = GLES20.glGetUniformLocation(program, "uUpward")
        val kind = GLES20.glGetUniformLocation(program, "uKind")
        val sheet = GLES20.glGetUniformLocation(program, "uSheet")
        val time = GLES20.glGetUniformLocation(program, "uTime")
    }

    /** Draws over what is there, and leaves unit 0 active, as CameraView expects. */
    fun draw(picture: CharacterPicture, isUpsideDown: Boolean) {
        if (buffer.capacity() < picture.vertices.size) buffer = allocate(picture.vertices.size)
        buffer.position(0)
        buffer.put(picture.vertices)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        GLES20.glEnable(GLES20.GL_BLEND)
        // The colors are already multiplied by their opacity.
        GLES20.glBlendFuncSeparate(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA, GLES20.GL_ZERO, GLES20.GL_ONE)
        var used: Shader? = null
        for (part in picture.parts) {
            val shader = if (part.kind <= CharacterPicture.Kind.CHARACTER) plain else patterns
            if (shader != used) {
                used?.let(::stop)
                start(shader, picture.seconds, isUpsideDown)
                used = shader
            }
            GLES20.glUniform1f(shader.kind, part.kind.ordinal.toFloat())
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, part.texture)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, part.first, part.count)
        }
        used?.let(::stop)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ZERO)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    }

    private fun start(shader: Shader, seconds: Float, isUpsideDown: Boolean) {
        GLES20.glUseProgram(shader.program)
        GLES20.glUniform1f(shader.upward, if (isUpsideDown) -1f else 1f)
        GLES20.glUniform1f(shader.time, seconds)
        GLES20.glUniform1i(shader.sheet, 1)
        point(shader.point, size = 2, offset = 0)
        point(shader.coord, size = 2, offset = 2)
        point(shader.color, size = 4, offset = 4)
    }

    private fun stop(shader: Shader) {
        GLES20.glDisableVertexAttribArray(shader.point)
        GLES20.glDisableVertexAttribArray(shader.coord)
        GLES20.glDisableVertexAttribArray(shader.color)
    }

    private fun point(attribute: Int, size: Int, offset: Int) {
        buffer.position(offset)
        GLES20.glEnableVertexAttribArray(attribute)
        GLES20.glVertexAttribPointer(
            attribute, size, GLES20.GL_FLOAT, false, CharacterPicture.FLOATS_PER_VERTEX * Float.SIZE_BYTES, buffer
        )
    }

    fun release() {
        GLES20.glDeleteProgram(plain.program)
        GLES20.glDeleteProgram(patterns.program)
    }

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

        // The other kinds. Shapes go from -1 to 1. Speeds are whole numbers, so that time can start again.
        const val PATTERN_SHADER = """
            precision mediump float;
            varying highp vec2 vCoord;
            varying vec4 vColor;
            uniform float uKind;
            uniform highp float uTime;

            // 1 inside of a box with round corners, and 0 outside.
            float box(vec2 point, vec2 side, float corner) {
                vec2 away = max(abs(point) - side + corner, 0.0);
                return 1.0 - smoothstep(corner - 0.05, corner, length(away));
            }

            // Colored light that stays colored where several of them meet.
            vec4 cloud(float r) {
                float near = max(1.0 - r * r, 0.0);
                float light = near * near * 0.8;
                return vec4(vColor.rgb * light, light);
            }

            vec4 ball(float r) {
                highp float turn = atan(vCoord.y, vCoord.x);
                float swirl = 0.5 + 0.5 * sin(3.0 * turn + 7.0 * r - 5.0 * uTime);
                float near = max(1.0 - r, 0.0);
                float core = 1.0 - smoothstep(0.0, 0.36, r);
                float edge = smoothstep(0.45, 0.66, r) * (1.0 - smoothstep(0.66, 0.8, r));
                float light = clamp(core + near * swirl * 0.5 + edge * (0.3 + 0.5 * swirl), 0.0, 1.0);
                return vec4(vec3(1.0) * light, light * 0.8);
            }

            vec4 ring(float r) {
                float line = max(1.0 - abs(r - 0.82) / 0.17, 0.0);
                float light = line * line;
                return vec4(mix(vColor.rgb, vec3(1.0), 0.6 * light) * light, light * 0.7);
            }

            vec4 spark(float r) {
                vec2 point = abs(vCoord);
                float star = max(1.0 - sqrt(point.x) - sqrt(point.y), 0.0);
                float near = max(1.0 - r, 0.0);
                float core = clamp(star * 2.5 + near * near * near, 0.0, 1.0);
                float light = clamp(core + near * near * 0.55, 0.0, 1.0);
                return vec4(mix(vColor.rgb, vec3(1.0), 0.75 * core) * light, light * 0.85);
            }

            vec4 bubble(float r) {
                float shape = 1.0 - smoothstep(0.95, 1.0, r);
                float rim = smoothstep(0.6, 0.97, r);
                vec3 film = 0.6 + 0.4 * cos(3.0 * vCoord.x + 4.0 * vCoord.y + 2.0 * uTime + vec3(0.0, 2.1, 4.2));
                float shine = 1.0 - smoothstep(0.1, 0.2, length((vCoord - vec2(-0.42, 0.5)) * vec2(0.8, 1.3)));
                shine += 0.6 * (1.0 - smoothstep(0.04, 0.09, length(vCoord - vec2(0.5, -0.52))));
                float cover = clamp(0.08 + 0.75 * rim * rim + shine, 0.0, 1.0) * shape;
                return vec4(mix(mix(vColor.rgb, film, 0.55), vec3(1.0), clamp(shine, 0.0, 1.0)) * cover, cover * 0.9);
            }

            vec4 portal(float r) {
                highp float turn = atan(vCoord.y, vCoord.x);
                float arms = 0.5 + 0.5 * sin(4.0 * turn + 11.0 * r + 6.0 * uTime);
                float shape = 1.0 - smoothstep(0.86, 1.0, r);
                float rim = smoothstep(0.6, 0.82, r);
                vec3 deep = vColor.rgb * 0.12 + vec3(0.03, 0.0, 0.07);
                vec3 color = mix(deep, mix(vec3(0.6, 0.25, 1.0), vColor.rgb, smoothstep(0.25, 0.75, r)), arms * smoothstep(0.05, 0.45, r));
                color = mix(color, mix(vColor.rgb, vec3(1.0), 0.6), rim * (0.55 + 0.45 * arms));
                return vec4(color * shape, shape * mix(0.92, 0.75, rim));
            }

            vec4 gift() {
                float shape = box(vCoord, vec2(1.0), 0.16);
                float ribbon = 1.0 - smoothstep(0.15, 0.18, abs(vCoord.x));
                vec3 color = mix(vColor.rgb * (0.82 + 0.18 * vCoord.y), vec3(1.0, 0.93, 0.72), ribbon);
                color *= 1.0 - 0.3 * smoothstep(0.7, 1.0, vCoord.y);
                return vec4(color, 1.0) * shape;
            }

            vec4 lid() {
                float shape = box(vCoord + vec2(0.0, 0.55), vec2(1.0, 0.42), 0.14);
                float ribbon = 1.0 - smoothstep(0.14, 0.17, abs(vCoord.x));
                vec3 gold = vec3(1.0, 0.93, 0.72);
                vec3 color = mix(mix(vColor.rgb, vec3(1.0), 0.12), gold, ribbon);
                vec2 loop = (vec2(abs(vCoord.x), vCoord.y) - vec2(0.24, 0.33)) * vec2(2.0, 1.0);
                loop = vec2(0.8 * loop.x + 0.6 * loop.y, 0.8 * loop.y - 0.6 * loop.x) / vec2(0.62, 0.38);
                float bow = 1.0 - smoothstep(0.93, 1.0, length(loop));
                float hole = 1.0 - smoothstep(0.42, 0.5, length(loop));
                float knot = 1.0 - smoothstep(0.93, 1.0, length((vCoord - vec2(0.0, 0.0)) / vec2(0.12, 0.24)));
                color = mix(color, gold * (1.0 - 0.35 * hole), bow);
                color = mix(color, gold * 0.92, knot);
                return vec4(color, 1.0) * max(shape, max(bow, knot));
            }

            void main() {
                float r = length(vCoord);
                vec4 color;
                if (uKind > 10.5) color = cloud(r);
                else if (uKind > 9.5) color = lid();
                else if (uKind > 8.5) color = gift();
                else if (uKind > 7.5) color = vec4(vColor.rgb, 1.0);
                else if (uKind > 6.5) color = portal(r);
                else if (uKind > 5.5) color = bubble(r);
                else if (uKind > 4.5) color = spark(r);
                else if (uKind > 3.5) color = ring(r);
                else color = ball(r);
                gl_FragColor = color * vColor.a;
            }
        """
    }
}
