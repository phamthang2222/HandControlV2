package com.phamthang.base.engine.render

import android.opengl.GLES11Ext
import android.opengl.GLES20

/** Runs [block] on texture unit 0 and then restores what CameraView had set up for drawing. */
internal inline fun preservingGlState(block: () -> Unit) {
    val unit = getInteger(GLES20.GL_ACTIVE_TEXTURE)
    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    val external = getInteger(GLES11Ext.GL_TEXTURE_BINDING_EXTERNAL_OES)
    val regular = getInteger(GLES20.GL_TEXTURE_BINDING_2D)
    val program = getInteger(GLES20.GL_CURRENT_PROGRAM)
    val framebuffer = getInteger(GLES20.GL_FRAMEBUFFER_BINDING)
    val viewport = IntArray(4).also { GLES20.glGetIntegerv(GLES20.GL_VIEWPORT, it, 0) }
    try {
        block()
    } finally {
        GLES20.glViewport(viewport[0], viewport[1], viewport[2], viewport[3])
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, framebuffer)
        GLES20.glUseProgram(program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, regular)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, external)
        GLES20.glActiveTexture(unit)
    }
}

internal fun getInteger(name: Int): Int =
    IntArray(1).also { GLES20.glGetIntegerv(name, it, 0) }[0]
