package com.phamthang.base.engine.render.scene

import android.opengl.GLES20
import com.otaliastudios.cameraview.filter.BaseFilter
import com.phamthang.base.domain.template.TemplateKind
import com.phamthang.base.engine.render.PictureTurn
import com.phamthang.base.engine.render.turnedOver

/**
 * Shows a scene inside the frame between the hands, or everywhere outside of it.
 *
 * CameraView runs the filter for the preview and runs a copy of it for photos and videos, so all of
 * them show the same picture.
 */
class SceneFilter private constructor(
    private val layer: SceneLayer,
    private val turn: PictureTurn,
    private val isPreview: Boolean
) : BaseFilter() {

    constructor(layer: SceneLayer) : this(layer, PictureTurn(), isPreview = true)

    private var width = 1
    private var height = 1
    private var sceneSampler = -1
    private var sceneMap = -1
    private var frame = -1
    private var units = -1
    private var inside = -1
    private var opacity = -1
    private var rim = -1
    private var rimOpacity = -1
    private var time = -1
    private var upward = -1
    private var isUpsideDown = false

    override fun onCopy(): BaseFilter = SceneFilter(layer, turn, isPreview = false)

    override fun getVertexShader(): String = VERTEX_SHADER

    override fun getFragmentShader(): String = layer.assets.composite()

    override fun setSize(width: Int, height: Int) {
        super.setSize(width, height)
        this.width = width
        this.height = height
    }

    override fun onCreate(programHandle: Int) {
        super.onCreate(programHandle)
        fun uniform(name: String) = GLES20.glGetUniformLocation(programHandle, name)
        sceneSampler = uniform("uScene")
        sceneMap = uniform("uSceneMap")
        frame = uniform("uFrame")
        units = uniform("uUnits")
        inside = uniform("uInside")
        opacity = uniform("uOpacity")
        rim = uniform("uRim")
        rimOpacity = uniform("uRimOpacity")
        time = uniform("uTime")
        upward = uniform("uUpward")
        if (isPreview) layer.create()
    }

    override fun draw(timestampUs: Long, transformMatrix: FloatArray) {
        if (isPreview) {
            turn.onPreview(transformMatrix)
            layer.draw(aspect(), transformMatrix)
        }
        isUpsideDown = turn.isUpsideDown(transformMatrix)
        super.draw(timestampUs, if (isUpsideDown) transformMatrix.turnedOver() else transformMatrix)
    }

    override fun onPreDraw(timestampUs: Long, transformMatrix: FloatArray) {
        super.onPreDraw(timestampUs, transformMatrix)
        GLES20.glUniform1f(upward, if (isUpsideDown) -1f else 1f)
        GLES20.glUniform1i(sceneSampler, 1)
        val picture = layer.picture
        if (picture == null) {
            GLES20.glUniform1f(opacity, 0f)
            GLES20.glUniform1f(rimOpacity, 0f)
            return
        }
        val scene = picture.scene
        val isWindow = scene.kind == TemplateKind.HAND_TRACKING
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, picture.texture)
        // The camera texture lives in unit 0 and CameraView expects it to stay active.
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        glUniform4f(sceneMap, picture.viewToTexture)
        val corners = picture.corners.toFloats()
        for (index in corners.indices) corners[index] *= if (index % 2 == 0) aspect() * 2 else 2f
        GLES20.glUniform2fv(frame, picture.corners.size, corners, 0)
        GLES20.glUniform2f(units, aspect() * 2, 2f)
        GLES20.glUniform1f(inside, if (isWindow) 1f else -1f)
        // Outside the frame, the scene covers the screen even while there are no hands.
        GLES20.glUniform1f(opacity, if (isWindow) picture.presence else 1f)
        GLES20.glUniform1f(rimOpacity, picture.presence)
        GLES20.glUniform3fv(rim, 1, scene.rim.toFloatArray(), 0)
        GLES20.glUniform1f(time, picture.seconds)
    }

    override fun onDestroy() {
        if (isPreview) layer.release()
        super.onDestroy()
    }

    private fun aspect() = width / height.toFloat()

    private companion object {
        const val VERTEX_SHADER = """
            uniform mat4 uMVPMatrix;
            uniform mat4 uTexMatrix;
            uniform float uUpward;
            attribute vec4 aPosition;
            attribute vec4 aTextureCoord;
            varying vec2 vTextureCoord;
            varying vec2 vView;
            void main() {
                gl_Position = uMVPMatrix * aPosition;
                gl_Position.y *= uUpward;
                vTextureCoord = (uTexMatrix * aTextureCoord).xy;
                vView = aTextureCoord.xy;
            }
        """
    }
}
