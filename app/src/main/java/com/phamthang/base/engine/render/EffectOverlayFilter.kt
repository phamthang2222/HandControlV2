package com.phamthang.base.engine.render

import android.opengl.GLES20
import com.otaliastudios.cameraview.filter.BaseFilter
import com.phamthang.base.engine.render.effect.camera.CameraLook
import com.phamthang.base.engine.render.effect.camera.CameraMesh
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.ShortBuffer

/**
 * Draws the effect on top of the camera image, which some effects bend, cut or freeze.
 *
 * CameraView runs the filter for the preview and runs a copy of it for photos and videos, so all of
 * them show the same picture.
 */
class EffectOverlayFilter private constructor(
    private val layer: EffectLayer,
    private val turn: PictureTurn,
    private val isPreview: Boolean
) : BaseFilter() {

    constructor(layer: EffectLayer) : this(layer, PictureTurn(), isPreview = true)

    @Volatile
    private var outputWidth = DEFAULT_WIDTH

    @Volatile
    private var outputHeight = DEFAULT_HEIGHT

    private var effectSampler = -1
    private var effectOpacity = -1
    private var cameraBrightness = -1
    private var stillSampler = -1
    private var stillCircle = -1
    private var viewAspect = -1
    private var isBent = -1
    private var imageMatrix = -1
    private var upward = -1
    private var position = -1
    private var source = -1
    private var shade = -1

    /** Read once per frame, so that all of a frame belongs together. */
    private var mesh: CameraMeshQueue.Frame? = null
    private var isUpsideDown = false
    private var gridIndices: ShortBuffer? = null

    /** The styles that effects have asked for so far. Null for one that this phone cannot draw. */
    private val looks = mutableMapOf<CameraLook.Style, LookProgram?>()

    override fun onCopy(): BaseFilter = EffectOverlayFilter(layer, turn, isPreview = false)

    override fun getVertexShader(): String = VERTEX_SHADER

    override fun getFragmentShader(): String = FRAGMENT_SHADER

    override fun setSize(width: Int, height: Int) {
        super.setSize(width, height)
        outputWidth = width
        outputHeight = height
    }

    override fun onCreate(programHandle: Int) {
        super.onCreate(programHandle)
        effectSampler = GLES20.glGetUniformLocation(programHandle, "uEffect")
        effectOpacity = GLES20.glGetUniformLocation(programHandle, "uEffectOpacity")
        cameraBrightness = GLES20.glGetUniformLocation(programHandle, "uCameraBrightness")
        stillSampler = GLES20.glGetUniformLocation(programHandle, "uStill")
        stillCircle = GLES20.glGetUniformLocation(programHandle, "uStillCircle")
        viewAspect = GLES20.glGetUniformLocation(programHandle, "uViewAspect")
        isBent = GLES20.glGetUniformLocation(programHandle, "uIsBent")
        imageMatrix = GLES20.glGetUniformLocation(programHandle, "uImageMatrix")
        upward = GLES20.glGetUniformLocation(programHandle, "uUpward")
        position = GLES20.glGetAttribLocation(programHandle, "aPosition")
        source = GLES20.glGetAttribLocation(programHandle, "aTextureCoord")
        shade = GLES20.glGetAttribLocation(programHandle, "aShade")
        if (isPreview) {
            val scale = minOf(1f, MAX_EFFECT_WIDTH / outputWidth.toFloat())
            layer.create((outputWidth * scale).toInt(), (outputHeight * scale).toInt())
        }
    }

    override fun draw(timestampUs: Long, transformMatrix: FloatArray) {
        if (isPreview) {
            turn.onPreview(transformMatrix)
            layer.latch()
            layer.keepStill(transformMatrix)
        }
        mesh = layer.cameraMesh
        isUpsideDown = turn.isUpsideDown(transformMatrix)
        val transform = if (isUpsideDown) transformMatrix.turnedOver() else transformMatrix
        if (!drawLook(transform)) super.draw(timestampUs, transform)
    }

    /** Draws the camera image in the style that the effect asks for. Returns false if it is to look as usual. */
    private fun drawLook(transform: FloatArray): Boolean {
        val frame = mesh ?: return false
        val look = frame.look ?: return false
        val program = looks.getOrPut(look.style) { runCatching { LookProgram(look.style) }.getOrNull() }
        // Preparing a style changes neither the program in use nor unit 0, which has the camera image.
        if (program == null || look.amount <= 0f) return false
        program.use(look, layer, outputWidth / outputHeight.toFloat(), transform, isUpsideDown)
        val attributes = intArrayOf(program.position, program.source, program.shade)
        attributes.forEach(GLES20::glEnableVertexAttribArray)
        drawMesh(frame, program.position, program.source, program.shade)
        attributes.forEach(GLES20::glDisableVertexAttribArray)
        return true
    }

    override fun onPreDraw(timestampUs: Long, transformMatrix: FloatArray) {
        super.onPreDraw(timestampUs, transformMatrix)
        layer.bind(GLES20.GL_TEXTURE1)
        GLES20.glUniform1i(effectSampler, 1)
        GLES20.glUniform1f(effectOpacity, if (layer.isReady) 1f else 0f)
        GLES20.glUniform1f(cameraBrightness, 1f - layer.darkness)
        GLES20.glUniform1f(isBent, if (mesh == null) 0f else 1f)
        GLES20.glUniform1f(upward, if (isUpsideDown) -1f else 1f)
        GLES20.glUniformMatrix4fv(imageMatrix, 1, false, transformMatrix, 0)
        setStill()
        // The camera texture lives in unit 0 and CameraView expects it to stay active.
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    }

    private fun setStill() {
        val still = mesh?.still?.takeIf { layer.stillTexture != 0 }
        layer.bindStill(GLES20.GL_TEXTURE2)
        GLES20.glUniform1i(stillSampler, 2)
        GLES20.glUniform1f(viewAspect, outputWidth / outputHeight.toFloat())
        if (still == null) {
            GLES20.glUniform4f(stillCircle, 0f, 0f, 0f, 0f)
        } else {
            GLES20.glUniform4f(stillCircle, still.center.x, still.center.y, still.radius, still.amount)
        }
    }

    override fun onDraw(timestampUs: Long) {
        val frame = mesh
        if (frame == null) {
            GLES20.glDisableVertexAttribArray(shade)
            GLES20.glVertexAttrib1f(shade, 1f)
            return super.onDraw(timestampUs)
        }
        GLES20.glEnableVertexAttribArray(shade)
        drawMesh(frame, position, source, shade)
        GLES20.glDisableVertexAttribArray(shade)
    }

    private fun drawMesh(frame: CameraMeshQueue.Frame, position: Int, source: Int, shade: Int) {
        setPoints(frame.grid, position, source, shade)
        val indices = gridIndices ?: createGridIndices().also { gridIndices = it }
        GLES20.glDrawElements(GLES20.GL_TRIANGLES, indices.capacity(), GLES20.GL_UNSIGNED_SHORT, indices)
        if (frame.pieceVertices > 0) {
            setPoints(frame.pieces, position, source, shade)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, frame.pieceVertices)
        }
    }

    /** The base class has enabled the first two, and sets them again for the next frame. */
    private fun setPoints(points: CameraMeshQueue.Points, position: Int, source: Int, shade: Int) {
        val stride = CameraMesh.FLOATS_PER_POINT * Float.SIZE_BYTES
        GLES20.glVertexAttribPointer(position, 2, GLES20.GL_FLOAT, false, stride, points.position)
        GLES20.glVertexAttribPointer(source, 2, GLES20.GL_FLOAT, false, stride, points.source)
        GLES20.glVertexAttribPointer(shade, 1, GLES20.GL_FLOAT, false, stride, points.shade)
    }

    /** Two triangles for every cell of the grid. */
    private fun createGridIndices(): ShortBuffer {
        val (columns, rows) = layer.gridSize
        val indices = ByteBuffer.allocateDirect(columns * rows * 6 * Short.SIZE_BYTES)
            .order(ByteOrder.nativeOrder())
            .asShortBuffer()
        for (row in 0 until rows) for (column in 0 until columns) {
            val corner = row * (columns + 1) + column
            val above = corner + columns + 1
            for (point in intArrayOf(corner, corner + 1, above, above, corner + 1, above + 1)) indices.put(point.toShort())
        }
        indices.position(0)
        return indices
    }

    override fun onDestroy() {
        if (isPreview) layer.release()
        looks.values.forEach { it?.release() }
        looks.clear()
        super.onDestroy()
    }

    private companion object {
        const val MAX_EFFECT_WIDTH = 720
        const val DEFAULT_WIDTH = 720
        const val DEFAULT_HEIGHT = 1280

        const val VERTEX_SHADER = """
            uniform mat4 uMVPMatrix;
            uniform mat4 uTexMatrix;
            uniform float uUpward;
            attribute vec4 aPosition;
            attribute vec4 aTextureCoord;
            attribute float aShade;
            varying vec2 vTextureCoord;
            varying vec2 vEffectCoord;
            varying highp vec2 vImageCoord;
            varying float vShade;
            void main() {
                gl_Position = uMVPMatrix * aPosition;
                gl_Position.y *= uUpward;
                vTextureCoord = (uTexMatrix * aTextureCoord).xy;
                vEffectCoord = aPosition.xy * 0.5 + 0.5;
                vImageCoord = aTextureCoord.xy;
                vShade = aShade;
            }
        """

        // Effects are light on a black background, so how bright a pixel is tells how much of the
        // camera image it hides: bright shapes hide nearly all of it and keep their color in front
        // of a white wall, a faint glow lets it through, and black leaves it untouched.
        // Where the camera image stands still it looks like an old print in blue ink.
        const val FRAGMENT_SHADER = """#extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vTextureCoord;
            varying vec2 vEffectCoord;
            varying highp vec2 vImageCoord;
            varying float vShade;
            uniform samplerExternalOES sTexture;
            uniform sampler2D uEffect;
            uniform sampler2D uStill;
            uniform vec4 uStillCircle;
            uniform highp mat4 uImageMatrix;
            uniform float uIsBent;
            uniform float uViewAspect;
            uniform float uEffectOpacity;
            uniform float uCameraBrightness;
            const float OPACITY = 0.95;
            const float SATURATION = 1.2;
            const vec3 LUMA = vec3(0.3, 0.59, 0.11);
            void main() {
                highp vec2 place = vTextureCoord;
                highp vec2 mirrored = vImageCoord;
                if (uIsBent > 0.0) {
                    // Bent far enough, the image shows what is beyond its edges.
                    mirrored = 1.0 - abs(1.0 - mod(vImageCoord, 2.0));
                    place = (uImageMatrix * vec4(mirrored, 0.0, 1.0)).xy;
                }
                vec3 camera = texture2D(sTexture, place).rgb;
                if (uStillCircle.w > 0.0) {
                    vec2 away = (vEffectCoord - uStillCircle.xy) * vec2(uViewAspect, 1.0);
                    float inside = 1.0 - smoothstep(uStillCircle.z - 0.006, uStillCircle.z, length(away));
                    vec3 still = texture2D(uStill, mirrored).rgb;
                    vec3 print = mix(vec3(0.05, 0.13, 0.36), vec3(0.98, 0.95, 0.86), smoothstep(0.08, 0.85, dot(still, LUMA)));
                    camera = mix(camera, mix(still, print, 0.85), inside * uStillCircle.w);
                }
                camera *= uCameraBrightness * vShade;
                vec3 light = texture2D(uEffect, vEffectCoord).rgb * uEffectOpacity;
                float brightest = max(light.r, max(light.g, light.b));
                float clear = 1.0 - brightest * brightest;
                float hidden = OPACITY * (1.0 - clear * clear * clear);
                float gray = dot(light, LUMA);
                vec3 color = max(mix(vec3(gray), light, SATURATION), 0.0);
                gl_FragColor = vec4(min(camera * (1.0 - hidden) + color, 1.0), 1.0);
            }
        """
    }
}
