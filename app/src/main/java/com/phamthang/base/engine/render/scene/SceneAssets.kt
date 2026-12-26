package com.phamthang.base.engine.render.scene

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.opengl.GLES20
import android.opengl.GLUtils
import com.phamthang.base.engine.render.newTexture
import java.io.IOException

/** Reads the shaders and pictures in assets/scenes. */
class SceneAssets(private val assets: AssetManager) {

    /** The fragment shader that draws [scene]. */
    fun shader(scene: Scene): String = text("common.glsl") + text("${scene.id}.glsl") + text("main.glsl")

    /** The fragment shader that lays a scene over the camera image. */
    fun composite(): String = COMPOSITE_HEAD + text("composite.glsl")

    /** Loads a picture with its bottom row first, as OpenGL counts them. Must run on a GL thread. */
    fun texture(name: String, repeats: Boolean, hasMipmaps: Boolean): Int {
        val image = assets.open("$FOLDER/$name").use(BitmapFactory::decodeStream)
            ?: throw IOException("Cannot read $name")
        val flipped = Bitmap.createBitmap(
            image, 0, 0, image.width, image.height, Matrix().apply { setScale(1f, -1f) }, false
        )
        val texture = newTexture(GLES20.GL_TEXTURE_2D)
        if (repeats) {
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
        }
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, flipped, 0)
        if (hasMipmaps) {
            GLES20.glTexParameteri(
                GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR
            )
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
        }
        if (flipped !== image) flipped.recycle()
        image.recycle()
        return texture
    }

    private fun text(name: String): String =
        assets.open("$FOLDER/$name").bufferedReader().use { it.readText() }

    private companion object {
        const val FOLDER = "scenes"

        const val COMPOSITE_HEAD = """#extension GL_OES_EGL_image_external : require
            precision highp float;
            varying vec2 vTextureCoord;
            varying vec2 vView;
            uniform samplerExternalOES sTexture;
            vec3 cameraColor() { return texture2D(sTexture, vTextureCoord).rgb; }
        """
    }
}
