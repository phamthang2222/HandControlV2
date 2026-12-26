package com.phamthang.base.engine.render

import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.os.Handler
import android.os.Looper
import android.view.Surface
import java.util.concurrent.atomic.AtomicInteger

/** Draws effect frames into the surface it is given. All functions are called on the main thread. */
interface EffectProducer {
    /** How much darker the camera image gets behind the effect, from 0 to 1. Read on the GL threads. */
    val darkness: Float

    fun onSurfaceAvailable(surface: Surface, width: Int, height: Int)

    /** The previous frame was picked up, so the next one can be drawn. */
    fun onFrameRequested()

    /** The surface must not be used after this call returns. */
    fun onSurfaceDestroyed()
}

/**
 * Carries effect frames from an [EffectProducer] to the camera's OpenGL context.
 *
 * Frames arrive in an external texture. Each new one is copied to a regular texture right away, so
 * the last frame stays valid for as long as it is needed and the camera image is the only external
 * texture in use while drawing.
 *
 * One effect frame is requested per camera frame. That keeps the two in step, and the producer can
 * never block on a full buffer queue while the camera is stopped.
 *
 * [create], [latch] and [release] run on the camera's GL thread. [bind] may also run on the video
 * encoder's thread, whose GL context shares textures with the camera's.
 */
class EffectLayer(private val producer: EffectProducer) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val pendingFrames = AtomicInteger(0)

    private var externalTexture = 0
    private var copy: TextureCopy? = null
    private var surfaceTexture: SurfaceTexture? = null
    private val transform = FloatArray(16)

    @Volatile
    private var surface: Surface? = null

    /** The texture that holds the newest effect frame, or 0 until the first one arrives. */
    @Volatile
    private var frontTexture = 0

    val isReady: Boolean get() = frontTexture != 0

    val darkness: Float get() = producer.darkness

    fun create(width: Int, height: Int) = preservingGlState {
        externalTexture = newTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES)
        copy = TextureCopy(width, height)

        val newTexture = SurfaceTexture(externalTexture).apply {
            setDefaultBufferSize(width, height)
            setOnFrameAvailableListener({ pendingFrames.incrementAndGet() }, mainHandler)
        }
        val newSurface = Surface(newTexture)
        surfaceTexture = newTexture
        surface = newSurface
        mainHandler.post {
            producer.onSurfaceAvailable(newSurface, width, height)
            producer.onFrameRequested()
        }
    }

    /** Takes the newest effect frame, if there is one, and asks for the next. */
    fun latch() {
        val source = surfaceTexture ?: return
        val frames = pendingFrames.getAndSet(0)
        if (frames > 0) {
            preservingGlState {
                // Buffers come out in order, so older ones have to be passed over to reach the
                // newest. This also binds the external texture to the active texture unit, which
                // is where CameraView has bound the camera image: preservingGlState puts it back.
                repeat(frames) { source.updateTexImage() }
                source.getTransformMatrix(transform)
                copy?.let { frontTexture = it.draw(externalTexture, transform) }
            }
        }
        mainHandler.post { if (surface != null) producer.onFrameRequested() }
    }

    fun bind(textureUnit: Int) {
        GLES20.glActiveTexture(textureUnit)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, frontTexture)
    }

    fun release() {
        val oldTexture = surfaceTexture ?: return
        val oldSurface = surface
        pendingFrames.set(0)
        frontTexture = 0
        surfaceTexture = null
        surface = null
        copy?.release()
        copy = null
        GLES20.glDeleteTextures(1, intArrayOf(externalTexture), 0)
        externalTexture = 0
        mainHandler.post {
            producer.onSurfaceDestroyed()
            oldSurface?.release()
            oldTexture.release()
        }
    }
}
