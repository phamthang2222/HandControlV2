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

    /** How the camera image is bent behind the effect. */
    val cameraMeshes: CameraMeshQueue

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

    /** How to bend the camera image behind the newest effect frame, or null to show it as it is. */
    val cameraMesh: CameraMeshQueue.Frame? get() = producer.cameraMeshes.current

    /** Columns and rows of the grid on which the camera image lies. */
    val gridSize: Pair<Int, Int> get() = producer.cameraMeshes.let { it.columns to it.rows }

    /** A picture that the camera took a while ago, for effects that make it stand still, or 0. */
    @Volatile
    var stillTexture = 0
        private set
    private var stillCopy: TextureCopy? = null
    private var stillShot: Int? = null
    private var stillWidth = 0
    private var stillHeight = 0

    fun create(width: Int, height: Int) = preservingGlState {
        externalTexture = newTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES)
        copy = TextureCopy(width, height)
        stillWidth = width
        stillHeight = height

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
            producer.cameraMeshes.advance(frames)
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

    /** Keeps the camera image that is bound to the active texture unit, if the effect asks for a new picture. */
    fun keepStill(cameraTransform: FloatArray) {
        val shot = cameraMesh?.still?.shot ?: return
        if (shot == stillShot || stillWidth == 0) return
        stillShot = shot
        val cameraTexture = getInteger(GLES11Ext.GL_TEXTURE_BINDING_EXTERNAL_OES)
        preservingGlState {
            val copy = stillCopy ?: TextureCopy(stillWidth, stillHeight, copies = 1).also { stillCopy = it }
            stillTexture = copy.draw(cameraTexture, cameraTransform)
        }
    }

    fun bindStill(textureUnit: Int) {
        GLES20.glActiveTexture(textureUnit)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, stillTexture)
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
        stillCopy?.release()
        stillCopy = null
        stillShot = null
        stillTexture = 0
        GLES20.glDeleteTextures(1, intArrayOf(externalTexture), 0)
        externalTexture = 0
        mainHandler.post {
            producer.onSurfaceDestroyed()
            oldSurface?.release()
            oldTexture.release()
        }
    }
}
