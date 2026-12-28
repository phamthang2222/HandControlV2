package com.phamthang.base.engine.render

import android.opengl.GLES20
import com.phamthang.base.engine.render.effect.camera.CameraLook
import java.nio.ByteBuffer
import kotlin.random.Random

/** Draws the camera image in the style of a [CameraLook]. Belongs to the GL context that created it. */
internal class LookProgram(style: CameraLook.Style) {

    private val program = linkProgram(
        VERTEX_SHADER,
        when (style) {
            CameraLook.Style.INK -> INK_SHADER
            CameraLook.Style.BLAST -> BLAST_SHADER
        }
    )
    private val noise = createNoise()
    private val cameraSampler = uniform("sTexture")
    private val effectSampler = uniform("uEffect")
    private val noiseSampler = uniform("uNoise")
    private val effectOpacity = uniform("uEffectOpacity")
    private val cameraBrightness = uniform("uCameraBrightness")
    private val viewAspect = uniform("uViewAspect")
    private val imageMatrix = uniform("uImageMatrix")
    private val upward = uniform("uUpward")
    private val center = uniform("uCenter")
    private val look = uniform("uLook")
    private val seconds = uniform("uSeconds")

    val position = GLES20.glGetAttribLocation(program, "aPosition")
    val source = GLES20.glGetAttribLocation(program, "aTextureCoord")
    val shade = GLES20.glGetAttribLocation(program, "aShade")

    /** Sets up the program, with the camera image bound to unit 0. Leaves unit 0 active. */
    fun use(shown: CameraLook, layer: EffectLayer, aspect: Float, transform: FloatArray, isUpsideDown: Boolean) {
        GLES20.glUseProgram(program)
        layer.bind(GLES20.GL_TEXTURE1)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE2)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, noise)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glUniform1i(cameraSampler, 0)
        GLES20.glUniform1i(effectSampler, 1)
        GLES20.glUniform1i(noiseSampler, 2)
        GLES20.glUniform1f(effectOpacity, if (layer.isReady) 1f else 0f)
        GLES20.glUniform1f(cameraBrightness, 1f - layer.darkness)
        GLES20.glUniform1f(viewAspect, aspect)
        GLES20.glUniformMatrix4fv(imageMatrix, 1, false, transform, 0)
        GLES20.glUniform1f(upward, if (isUpsideDown) -1f else 1f)
        GLES20.glUniform2f(center, shown.center.x, shown.center.y)
        GLES20.glUniform3f(look, shown.amount, shown.hole, shown.progress)
        GLES20.glUniform1f(seconds, shown.seconds)
    }

    fun release() {
        GLES20.glDeleteProgram(program)
        GLES20.glDeleteTextures(1, intArrayOf(noise), 0)
    }

    private fun uniform(name: String) = GLES20.glGetUniformLocation(program, name)

    /** Random colors. Reading between them gives soft, uneven values that repeat without a seam. */
    private fun createNoise(): Int {
        val texture = newTexture(GLES20.GL_TEXTURE_2D)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
        val pixels = ByteBuffer.allocateDirect(NOISE_SIZE * NOISE_SIZE * 4)
        pixels.put(Random(NOISE_SEED).nextBytes(pixels.capacity())).position(0)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, NOISE_SIZE, NOISE_SIZE, 0,
            GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels
        )
        return texture
    }

    private companion object {
        const val NOISE_SIZE = 64
        const val NOISE_SEED = 7

        const val VERTEX_SHADER = """
            uniform float uUpward;
            attribute vec2 aPosition;
            attribute vec2 aTextureCoord;
            attribute float aShade;
            varying highp vec2 vView;
            varying highp vec2 vImageCoord;
            varying float vShade;
            void main() {
                gl_Position = vec4(aPosition.x, aPosition.y * uUpward, 0.0, 1.0);
                vView = aPosition * 0.5 + 0.5;
                vImageCoord = aTextureCoord;
                vShade = aShade;
            }
        """

        // Distances are relative to half the height of the view. Angles go from 0 to 1, so that whole
        // numbers of repeats around the middle leave no seam.
        const val SHARED = """#extension GL_OES_EGL_image_external : require
            precision highp float;
            varying highp vec2 vView;
            varying highp vec2 vImageCoord;
            varying float vShade;
            uniform samplerExternalOES sTexture;
            uniform sampler2D uEffect;
            uniform sampler2D uNoise;
            uniform mat4 uImageMatrix;
            uniform float uViewAspect;
            uniform float uEffectOpacity;
            uniform float uCameraBrightness;
            uniform vec2 uCenter;
            uniform vec3 uLook;
            uniform float uSeconds;
            const vec3 LUMA = vec3(0.3, 0.59, 0.11);

            vec2 imagePlace() {
                vec2 mirrored = 1.0 - abs(1.0 - mod(vImageCoord, 2.0));
                return (uImageMatrix * vec4(mirrored, 0.0, 1.0)).xy;
            }
            // How far to go in the texture for a way across the view.
            vec2 imageWay(vec2 way) {
                return (uImageMatrix * vec4(way / vec2(uViewAspect, 1.0) * 0.5, 0.0, 0.0)).xy;
            }
            vec3 camera(vec2 place) { return texture2D(sTexture, place).rgb * uCameraBrightness; }
            vec2 fromCenter() { return (vView - uCenter) * vec2(uViewAspect, 1.0) * 2.0; }
            float turnOf(vec2 away) { return atan(away.y, away.x + 1e-5) / 6.2831853; }
            // Uneven beams of light, seen from the middle.
            float beams(float turn) {
                return texture2D(uNoise, vec2(turn * 2.0, 0.13 + uSeconds * 0.05)).r * 0.5
                    + texture2D(uNoise, vec2(turn * 5.0, 0.61 - uSeconds * 0.09)).g * 0.5;
            }
            vec3 screen(vec3 below, vec3 light) { return below + light * (1.0 - min(below, 1.0)); }
            vec4 finish(vec3 color) {
                vec3 light = texture2D(uEffect, vView).rgb * uEffectOpacity;
                return vec4(min(screen(color * vShade, light), 1.0), 1.0);
            }
        """

        // Bright parts of the image are paper and dark ones are ink. Outlines and lines take the other color
        // of the two, so they show in front of a white wall as well as at night.
        const val INK_SHADER = SHARED + """
            void main() {
                vec2 place = imagePlace();
                vec2 across = imageWay(vec2(0.0035, 0.0));
                vec2 up = imageWay(vec2(0.0, 0.0035));
                float left = dot(camera(place - across), LUMA);
                float right = dot(camera(place + across), LUMA);
                float below = dot(camera(place - up), LUMA);
                float above = dot(camera(place + up), LUMA);
                float gray = (left + right + below + above) * 0.25;
                float outline = smoothstep(0.05, 0.13, length(vec2(right - left, above - below)));
                float paper = smoothstep(0.58, 0.68, gray);
                float ink = mix(max(paper, outline), 1.0 - outline, smoothstep(0.68, 0.80, gray));

                vec2 away = fromCenter();
                float far = length(away);
                float beam = beams(turnOf(away));
                float reach = smoothstep(0.22, 0.75, far);
                ink *= 1.0 - smoothstep(0.42, 0.36, beam) * reach;
                ink = max(ink, smoothstep(0.56, 0.62, beam) * reach);
                vec3 color = vec3(ink) * smoothstep(uLook.y, uLook.y * 1.06 + 0.001, far);
                float rim = smoothstep(uLook.y * 0.9, uLook.y, far) * exp(-max(far - uLook.y, 0.0) * 30.0);
                color = mix(color, vec3(0.55, 0.22, 1.0), rim * 0.85);
                gl_FragColor = finish(mix(camera(place), color, uLook.x));
            }
        """

        const val BLAST_SHADER = SHARED + """
            vec3 ring(float far, float turn, float size, float row) {
                float bolt = texture2D(uNoise, vec2(turn, row + uSeconds * 0.4)).b
                    + texture2D(uNoise, vec2(turn * 2.0, row + 0.3 - uSeconds * 0.7)).r * 0.6 - 0.8;
                float off = abs(far - size - bolt * 0.055);
                return vec3(1.0, 0.82, 1.0) * (exp(-off * 170.0) + 0.4 * exp(-off * 26.0));
            }
            void main() {
                vec2 place = imagePlace();
                vec2 away = fromCenter();
                float far = length(away);
                float turn = turnOf(away);
                float left = 1.0 - uLook.z;
                // Smears the image away from the middle.
                vec2 smear = imageWay(away) * -0.028 * left;
                vec3 seen = camera(place);
                vec3 color = (seen + camera(place + smear) + camera(place + smear * 2.0)
                    + camera(place + smear * 3.0) + camera(place + smear * 4.0)) * 0.2;
                color = dot(color, LUMA) * vec3(1.4, 0.62, 1.55) + color * 0.3 + vec3(0.18, 0.02, 0.27);
                float beam = beams(turn);
                color *= 1.0 - 0.45 * smoothstep(0.46, 0.30, beam) * smoothstep(0.1, 0.5, far);
                color = screen(color, vec3(1.0, 0.60, 1.0) * smoothstep(0.42, 0.72, beam) * 0.85);
                float ball = far * (1.0 + (beam - 0.5) * 0.5) / (0.25 + 0.12 * uLook.z);
                color = screen(color, vec3(1.0, 0.92, 1.0) * exp(-ball * ball) * 1.7 * min(left * 2.0, 1.0));
                float spread = 1.0 - left * left;
                color = screen(color, ring(far, turn, 0.12 + 1.5 * spread, 0.2) * left);
                color = screen(color, ring(far, turn, 2.3 * spread - 0.25, 0.7) * left);
                gl_FragColor = finish(mix(seen, color, uLook.x));
            }
        """
    }
}
