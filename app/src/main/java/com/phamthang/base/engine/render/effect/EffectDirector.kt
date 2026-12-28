package com.phamthang.base.engine.render.effect

import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.HandPose
import com.phamthang.base.engine.render.effect.camera.CameraMesh
import com.phamthang.base.engine.render.effect.shared.LightBatch

/**
 * Gives a hand to the form of the chosen effect for its gesture, and lets all others fade out.
 *
 * @param newForms is called when an effect is chosen for the first time
 */
class EffectDirector(private val newForms: (Effect) -> Map<HandGesture, EffectForm>) {

    private val effects = mutableMapOf<Effect, Map<HandGesture, EffectForm>>()

    fun update(
        time: Float,
        step: Float,
        pose: HandPose?,
        /** The other hand, for effects that join both. */
        other: HandPose?,
        chosen: Effect,
        space: ViewSpace,
        lights: LightBatch,
        camera: CameraMesh
    ) {
        val hand = pose?.let { HandInSpace(it, space) }
        val otherHand = other?.let { HandInSpace(it, space) }
        val forms = effects.getOrPut(chosen) { newForms(chosen) }
        val finishing = forms.values.firstOrNull { it.isFinishing }
        val onStage = pose?.let { forms[it.gesture] }?.takeIf { finishing == null || finishing === it }
        for ((effect, all) in effects) {
            for (form in all.values) {
                val frame = EffectFrame(
                    time, step, hand.takeIf { form === onStage }, pose?.gesture, space, camera, otherHand,
                    isChosen = effect == chosen
                )
                form.update(frame, lights)
            }
        }
    }
}
