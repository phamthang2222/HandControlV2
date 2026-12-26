package com.phamthang.base.engine.render.scene

import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.os.SystemClock
import com.phamthang.base.domain.hand.HandFrame
import com.phamthang.base.domain.hand.TrackingReport
import com.phamthang.base.domain.hand.ViewPoint
import com.phamthang.base.domain.template.TemplateKind
import com.phamthang.base.engine.render.TextureCopy
import com.phamthang.base.engine.render.getInteger
import com.phamthang.base.engine.render.preservingGlState
import kotlinx.coroutines.flow.StateFlow

/** A finished picture of a scene, and all that is needed to lay it over the camera image. */
internal class ScenePicture(
    val texture: Int,
    val viewToTexture: PlaneMap,
    /** Corners of the frame in the view, with y up. */
    val corners: List<ViewPoint>,
    val presence: Float,
    val seconds: Float,
    val scene: Scene
)

/**
 * Draws the chosen [scene] into a texture, once for every camera frame.
 *
 * The texture is smaller than the view. That is what makes these scenes affordable on a phone: the
 * camera image, the glowing edge of the frame and its outline stay sharp, as they are drawn later.
 *
 * [create], [draw] and [release] run on the camera's GL thread. [picture] may also be read on the
 * video encoder's thread, whose GL context shares textures with the camera's.
 *
 * @param handFrames the frame between the hands. It is read just before drawing, so it does not have to
 * wait for the main thread.
 */
class SceneLayer(
    internal val assets: SceneAssets,
    private val handFrames: StateFlow<HandFrame?>,
    private val report: TrackingReport
) {

    @Volatile
    var scene: Scene? = null

    @Volatile
    internal var picture: ScenePicture? = null
        private set

    private val opening = FrameOpening()
    private val governor = ResolutionGovernor()
    private var program: SceneProgram? = null
    private var failedScene: Scene? = null
    private var targets: RenderTargets? = null
    /** Kept a while longer, because the video encoder may still read from them. */
    private var oldTargets: RenderTargets? = null
    private var cameraCopy: TextureCopy? = null
    private var noise = 0
    private var startNanos = 0L
    private var lastNanos = 0L

    internal fun create() = preservingGlState {
        // The GL context may be new, so nothing from before is valid.
        forget()
        noise = assets.texture("noise.png", repeats = true, hasMipmaps = false)
        startNanos = SystemClock.elapsedRealtimeNanos()
        lastNanos = startNanos
        report.note("gpu: ${GLES20.glGetString(GLES20.GL_RENDERER)}")
    }

    /**
     * Call it while the camera image is bound to the active texture unit.
     *
     * @param aspect width divided by height of the view
     * @param cameraTransform from the view to the camera texture
     */
    internal fun draw(aspect: Float, cameraTransform: FloatArray) {
        val wanted = scene ?: return
        val now = SystemClock.elapsedRealtimeNanos()
        val step = ((now - lastNanos) / NANOS).coerceIn(0f, MAX_STEP_SECONDS)
        lastNanos = now
        val handFrame = handFrames.value
        val shown = opening.update(handFrame, step)
        report.onDrawn(handFrame)
        if (noise == 0 || wanted == failedScene) return
        preservingGlState {
            val current = programFor(wanted)
            if (current == null) {
                picture = null
            } else {
                val corners = shown.corners.map { ViewPoint(it.x, 1 - it.y) }
                drawScene(current, ShownFrame(corners, shown.presence), aspect, cameraTransform, now)
            }
        }
    }

    private fun drawScene(
        current: SceneProgram,
        frame: ShownFrame,
        aspect: Float,
        cameraTransform: FloatArray,
        now: Long
    ) {
        val scene = current.scene
        val seconds = (now - startNanos) / NANOS
        val geometry = SceneGeometry.of(scene.kind, frame.corners, aspect)
        // Without a frame, there is no window to look through.
        if (scene.kind == TemplateKind.HAND_TRACKING && frame.presence == 0f) {
            picture = null
            return
        }
        val camera = if (scene.usesCamera) copyCamera(cameraTransform) else 0
        val target = targetsFor(scene.kind, aspect)
        val isMeasured = governor.nextFrame()
        if (isMeasured) GLES20.glFinish()
        val before = SystemClock.elapsedRealtimeNanos()
        val texture = target.bindNext()
        current.draw(geometry, frame, seconds, noise, camera)
        if (isMeasured) {
            GLES20.glFinish()
            val millis = (SystemClock.elapsedRealtimeNanos() - before) / 1_000_000f
            report.onSceneMeasured(millis, governor.scale)
            if (governor.onMeasured(millis)) {
                report.note("${scene.id} took $millis ms, so its size goes to ${governor.scale}")
            }
        } else {
            // Makes the picture visible to the encoder's GL context.
            GLES20.glFlush()
        }
        picture = ScenePicture(texture, geometry.viewToTexture, frame.corners, frame.presence, seconds, scene)
    }

    /** Returns null if this phone cannot run the shader. The camera then goes on without a scene. */
    private fun programFor(wanted: Scene): SceneProgram? {
        program?.let { if (it.scene == wanted) return it }
        program?.release()
        program = null
        governor.reset()
        startNanos = SystemClock.elapsedRealtimeNanos()
        return runCatching { SceneProgram(wanted, assets) }
            .onFailure {
                report.onFailure("Cannot draw ${wanted.id}", it)
                failedScene = wanted
            }
            .getOrNull()
            .also { program = it }
    }

    private fun copyCamera(transform: FloatArray): Int {
        val copy = cameraCopy
            ?: TextureCopy(CAMERA_WIDTH, CAMERA_HEIGHT, hasMipmaps = true).also { cameraCopy = it }
        return copy.draw(getInteger(GLES11Ext.GL_TEXTURE_BINDING_EXTERNAL_OES), transform)
    }

    private fun targetsFor(kind: TemplateKind, aspect: Float): RenderTargets {
        val (fullWidth, fullHeight) = when (kind) {
            TemplateKind.HAND_TRACKING -> WINDOW_WIDTH to WINDOW_HEIGHT
            TemplateKind.REVERSE_EFFECTS -> SCREEN_WIDTH to (SCREEN_WIDTH / aspect).toInt()
        }
        val width = (fullWidth * governor.scale).toInt().coerceAtLeast(1)
        val height = (fullHeight * governor.scale).toInt().coerceAtLeast(1)
        targets?.let { if (it.width == width && it.height == height) return it }
        oldTargets?.release()
        oldTargets = targets
        return RenderTargets(width, height).also { targets = it }
    }

    internal fun release() {
        program?.release()
        targets?.release()
        oldTargets?.release()
        cameraCopy?.release()
        GLES20.glDeleteTextures(1, intArrayOf(noise), 0)
        forget()
    }

    private fun forget() {
        picture = null
        program = null
        failedScene = null
        targets = null
        oldTargets = null
        cameraCopy = null
        noise = 0
        governor.reset()
    }

    private companion object {
        const val NANOS = 1_000_000_000f
        const val MAX_STEP_SECONDS = 0.1f

        const val WINDOW_WIDTH = 640
        const val WINDOW_HEIGHT = 480
        const val SCREEN_WIDTH = 480

        // Powers of two, which all phones can make smaller versions of.
        const val CAMERA_WIDTH = 512
        const val CAMERA_HEIGHT = 1024
    }
}
