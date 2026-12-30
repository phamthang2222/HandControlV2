package com.phamthang.base.engine.render.character

import android.opengl.GLES20
import com.otaliastudios.cameraview.filter.BaseFilter
import com.phamthang.base.engine.render.PictureTurn
import com.phamthang.base.engine.render.turnedOver

/**
 * Shows the characters on top of the camera image.
 *
 * CameraView runs the filter for the preview and runs a copy of it for photos and videos, so all of
 * them show the same picture.
 */
class CharacterFilter private constructor(
    private val layer: CharacterLayer,
    private val turn: PictureTurn,
    private val isPreview: Boolean
) : BaseFilter() {

    constructor(layer: CharacterLayer) : this(layer, PictureTurn(), isPreview = true)

    private var width = 1
    private var height = 1
    private var upward = -1
    private var isUpsideDown = false
    private var characters: CharacterProgram? = null

    override fun onCopy(): BaseFilter = CharacterFilter(layer, turn, isPreview = false)

    override fun getVertexShader(): String = VERTEX_SHADER

    override fun getFragmentShader(): String = FRAGMENT_SHADER

    override fun setSize(width: Int, height: Int) {
        super.setSize(width, height)
        this.width = width
        this.height = height
    }

    override fun onCreate(programHandle: Int) {
        super.onCreate(programHandle)
        upward = GLES20.glGetUniformLocation(programHandle, "uUpward")
        characters = CharacterProgram()
        if (isPreview) layer.create()
    }

    override fun draw(timestampUs: Long, transformMatrix: FloatArray) {
        if (isPreview) {
            turn.onPreview(transformMatrix)
            layer.update(width / height.toFloat())
        }
        isUpsideDown = turn.isUpsideDown(transformMatrix)
        super.draw(timestampUs, if (isUpsideDown) transformMatrix.turnedOver() else transformMatrix)
        layer.picture?.let { characters?.draw(it, isUpsideDown) }
    }

    override fun onPreDraw(timestampUs: Long, transformMatrix: FloatArray) {
        super.onPreDraw(timestampUs, transformMatrix)
        GLES20.glUniform1f(upward, if (isUpsideDown) -1f else 1f)
    }

    override fun onDestroy() {
        if (isPreview) layer.release()
        characters?.release()
        characters = null
        super.onDestroy()
    }

    private companion object {
        const val VERTEX_SHADER = """
            uniform mat4 uMVPMatrix;
            uniform mat4 uTexMatrix;
            uniform float uUpward;
            attribute vec4 aPosition;
            attribute vec4 aTextureCoord;
            varying vec2 vTextureCoord;
            void main() {
                gl_Position = uMVPMatrix * aPosition;
                gl_Position.y *= uUpward;
                vTextureCoord = (uTexMatrix * aTextureCoord).xy;
            }
        """

        const val FRAGMENT_SHADER = """#extension GL_OES_EGL_image_external : require
            precision mediump float;
            varying vec2 vTextureCoord;
            uniform samplerExternalOES sTexture;
            void main() {
                gl_FragColor = texture2D(sTexture, vTextureCoord);
            }
        """
    }
}
