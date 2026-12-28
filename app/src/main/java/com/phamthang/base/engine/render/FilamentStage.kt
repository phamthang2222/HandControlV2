package com.phamthang.base.engine.render

import android.content.res.AssetManager
import android.view.Surface
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Filament
import com.google.android.filament.Renderer
import com.google.android.filament.Scene
import com.google.android.filament.SwapChain
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.gltfio.Gltfio
import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.HandPose
import com.phamthang.base.domain.hand.HandsTracker
import com.phamthang.base.domain.hand.TrackingReport
import com.phamthang.base.engine.render.effect.EffectDirector
import com.phamthang.base.engine.render.effect.EffectForm
import com.phamthang.base.engine.render.effect.PoseGlide
import com.phamthang.base.engine.render.effect.ViewSpace
import com.phamthang.base.engine.render.effect.camera.CameraDimmer
import com.phamthang.base.engine.render.effect.camera.CameraMesh
import com.phamthang.base.engine.render.effect.design
import com.phamthang.base.engine.render.effect.shared.LightBatch
import java.io.File
import kotlin.math.tan

/** Renders the effects with Filament, as light on a black background. Main thread only. */
class FilamentStage(assets: AssetManager, private val report: TrackingReport) : EffectProducer {

    private val engine: Engine
    private val renderer: Renderer
    private val scene: Scene
    private val view: View
    private val camera: Camera
    private val cameraEntity: Int
    private val loader: ModelLoader
    private val lights = LightBatch()
    private val lightMesh: LightMesh
    /** Loaded when an effect is shown for the first time. */
    private val models = mutableMapOf<Effect, ModelCopies>()

    /** One for each hand, so that every hand has its own gesture and its own charge. */
    private val directors = List(HandsTracker.MAX_HANDS) { EffectDirector(::formsOf) }

    private val glides = List(HandsTracker.MAX_HANDS) { PoseGlide() }
    private val dimmer = CameraDimmer()
    private val cameraMesh = CameraMesh()

    private var swapChain: SwapChain? = null
    private var isDestroyed = false
    private var space = ViewSpace(1f, 1f)
    private val startNanos = System.nanoTime()
    private var lastFrameNanos = startNanos

    /** The hands that carry the effect. Each one keeps its place in the list, which is null without it. */
    var hands: List<HandPose?> = emptyList()

    /** Null until the first call of [show]. */
    private var effect: Effect? = null

    override val darkness: Float get() = dimmer.darkness
    override val cameraMeshes = CameraMeshQueue(cameraMesh.columns, cameraMesh.rows, cameraMesh.pieceCapacity)

    init {
        Filament.init()
        Gltfio.init()
        engine = Engine.create()
        renderer = engine.createRenderer().apply {
            clearOptions = Renderer.ClearOptions().apply {
                clear = true
                clearColor = doubleArrayOf(0.0, 0.0, 0.0, 1.0)
            }
        }
        scene = engine.createScene()
        cameraEntity = EntityManager.get().create()
        camera = engine.createCamera(cameraEntity).apply {
            lookAt(0.0, 0.0, CAMERA_DISTANCE, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0)
        }
        view = engine.createView()
        view.scene = scene
        view.camera = camera
        view.bloomOptions = View.BloomOptions().apply {
            enabled = true
            strength = BLOOM_STRENGTH
            threshold = false
        }
        // The effects are opaque light on black. Half the bits per pixel hold that as well, and big glows
        // that lie on top of each other are read and written many times.
        view.renderQuality = View.RenderQuality().apply { hdrColorBuffer = View.QualityLevel.MEDIUM }
        // Draws fewer pixels while the GPU cannot keep up. Phones that cannot measure that ignore it.
        view.dynamicResolutionOptions = View.DynamicResolutionOptions().apply {
            enabled = true
            homogeneousScaling = true
            minScale = MIN_SCALE
        }
        loader = ModelLoader(engine)
        lightMesh = LightMesh(engine, scene, assets, lights.capacity)
    }

    /**
     * Puts [chosen] in the hands.
     *
     * @param model the file from Blender, if the effect needs one. If it cannot be read, the last effect stays.
     */
    fun show(chosen: Effect, model: File?) {
        if (isDestroyed || chosen == effect) return
        if (chosen.design.hasModel && chosen !in models) {
            runCatching {
                val file = requireNotNull(model) { "The file is missing" }
                models[chosen] =
                    ModelCopies(engine, scene, loader, file, chosen.design.modelCount * HandsTracker.MAX_HANDS)
            }.onFailure {
                report.onFailure("Cannot load the model of $chosen", it)
                return
            }
        }
        effect = chosen
    }

    private fun formsOf(effect: Effect): Map<HandGesture, EffectForm> =
        effect.design.newForms { part -> models.getValue(effect).take(part) }

    override fun onSurfaceAvailable(surface: Surface, width: Int, height: Int) {
        if (isDestroyed) return
        releaseSwapChain()
        swapChain = engine.createSwapChain(surface)
        view.viewport = Viewport(0, 0, width, height)
        val visibleHeight = 2 * CAMERA_DISTANCE * tan(Math.toRadians(FIELD_OF_VIEW / 2))
        space = ViewSpace((visibleHeight * width / height).toFloat(), visibleHeight.toFloat())
        camera.setProjection(FIELD_OF_VIEW, width.toDouble() / height, NEAR, FAR, Camera.Fov.VERTICAL)
    }

    override fun onFrameRequested() {
        val target = swapChain ?: return
        val now = System.nanoTime()
        val step = ((now - lastFrameNanos) / NANOS_PER_SECOND).coerceAtMost(MAX_STEP_SECONDS)
        lastFrameNanos = now
        dimmer.update(step, hands)
        // Light has soft edges of its own. Only the shapes from Blender need theirs smoothed.
        view.antiAliasing = if (effect?.design?.hasModel == true) View.AntiAliasing.FXAA else View.AntiAliasing.NONE
        lights.clear()
        cameraMesh.clear(space)
        val time = (now - startNanos) / NANOS_PER_SECOND
        val poses = glides.mapIndexed { index, glide -> glide.update(hands.getOrNull(index), step) }
        effect?.let { chosen ->
            directors.forEachIndexed { index, director ->
                director.update(time, step, poses[index], poses.getOrNull(1 - index), chosen, space, lights, cameraMesh)
            }
            report.onEffectDrawn(chosen.name, System.nanoTime() - now, lights.shapeCount)
        }
        if (renderer.beginFrame(target, now)) {
            lightMesh.show(lights)
            renderer.render(view)
            renderer.endFrame()
            cameraMeshes.add(cameraMesh)
        }
    }

    override fun onSurfaceDestroyed() = releaseSwapChain()

    fun destroy() {
        if (isDestroyed) return
        isDestroyed = true
        releaseSwapChain()
        models.values.forEach(ModelCopies::destroy)
        lightMesh.destroy()
        loader.destroy()
        engine.destroyView(view)
        engine.destroyScene(scene)
        engine.destroyRenderer(renderer)
        engine.destroyCameraComponent(cameraEntity)
        EntityManager.get().destroy(cameraEntity)
        engine.destroy()
    }

    private fun releaseSwapChain() {
        val target = swapChain ?: return
        swapChain = null
        engine.destroySwapChain(target)
        // The surface is released right after this, so Filament has to be done with it.
        engine.flushAndWait()
    }

    private companion object {
        const val CAMERA_DISTANCE = ViewSpace.VIEWER_DISTANCE.toDouble()
        const val FIELD_OF_VIEW = 45.0
        const val NEAR = 0.1
        const val FAR = 50.0
        /** Part of the full width and height. */
        const val MIN_SCALE = 0.5f
        const val BLOOM_STRENGTH = 0.5f
        const val MAX_STEP_SECONDS = 0.1f
        const val NANOS_PER_SECOND = 1_000_000_000f
    }
}
