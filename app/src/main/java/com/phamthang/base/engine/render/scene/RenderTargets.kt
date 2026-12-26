package com.phamthang.base.engine.render.scene

import android.opengl.GLES20
import com.phamthang.base.engine.render.newTexture

/**
 * Textures to draw into, used in turn, because the video encoder may still be reading the last one
 * while the next is drawn.
 */
internal class RenderTargets(val width: Int, val height: Int) {

    private val textures = IntArray(COUNT) { newTexture(GLES20.GL_TEXTURE_2D) }
    private val framebuffers = IntArray(COUNT).also { GLES20.glGenFramebuffers(COUNT, it, 0) }
    private var next = 0

    init {
        for (index in 0 until COUNT) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[index])
            GLES20.glTexImage2D(
                GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0,
                GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null
            )
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffers[index])
            GLES20.glFramebufferTexture2D(
                GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0,
                GLES20.GL_TEXTURE_2D, textures[index], 0
            )
        }
    }

    /** Makes the next texture the one that is drawn into, and returns it. */
    fun bindNext(): Int {
        val index = next
        next = (next + 1) % COUNT
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffers[index])
        GLES20.glViewport(0, 0, width, height)
        return textures[index]
    }

    fun release() {
        GLES20.glDeleteFramebuffers(COUNT, framebuffers, 0)
        GLES20.glDeleteTextures(COUNT, textures, 0)
    }

    private companion object {
        const val COUNT = 3
    }
}
