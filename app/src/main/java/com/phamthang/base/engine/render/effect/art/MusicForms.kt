package com.phamthang.base.engine.render.effect.art

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.EffectForm
import com.phamthang.base.engine.render.effect.EffectFrame
import com.phamthang.base.engine.render.effect.EffectModel
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.NewModel
import com.phamthang.base.engine.render.effect.Part
import com.phamthang.base.engine.render.effect.Presence
import com.phamthang.base.engine.render.effect.TWO_PI
import com.phamthang.base.engine.render.effect.ease
import com.phamthang.base.engine.render.effect.shared.ChargedForm
import com.phamthang.base.engine.render.effect.shared.Curve
import com.phamthang.base.engine.render.effect.shared.Drift
import com.phamthang.base.engine.render.effect.shared.FistStyle
import com.phamthang.base.engine.render.effect.shared.Floater
import com.phamthang.base.engine.render.effect.shared.Floaters
import com.phamthang.base.engine.render.effect.shared.Gathering
import com.phamthang.base.engine.render.effect.shared.LightBatch
import com.phamthang.base.engine.render.effect.shared.LightColor
import com.phamthang.base.engine.render.effect.shared.LinePoint
import com.phamthang.base.engine.render.effect.shared.Orbit
import com.phamthang.base.engine.render.effect.shared.Outline
import com.phamthang.base.engine.render.effect.shared.Stream
import com.phamthang.base.engine.render.effect.shared.ring
import com.phamthang.base.engine.render.effect.showOn
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random

/**
 * Music: waves of many fine lines that dance to a steady beat. The notes, the record and the
 * loudspeaker come from Blender. The waves are drawn here, as they never look the same twice.
 *
 * @param newModel is called [MUSIC_MODELS] times
 */
fun musicForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to SingingNote(newModel(Part.ONE_FINGER)),
    HandGesture.TWO_FINGERS to SoundRibbon(newModel(Part.TWO_FINGERS)),
    HandGesture.OPEN_PALM to RecordPlayer(newModel(Part.OPEN_PALM)),
    HandGesture.FIST to Loudspeaker(random, newModel(Part.FIST), List(FLYING_NOTES) { newModel(Part.ONE_FINGER) })
)

private const val FLYING_NOTES = 8
const val MUSIC_MODELS = 4 + FLYING_NOTES

private val SILVER = LightColor(0.75f, 0.85f, 1f)
private val AQUA = LightColor(0.15f, 0.7f, 1f)
private val VIOLET = LightColor(0.55f, 0.2f, 1f)

/** The strength of the beat, from 1 when it hits down to 0. */
private fun beat(time: Float): Float {
    val beats = time * BEATS_PER_SECOND
    return exp(-4f * (beats - floor(beats)))
}

private const val BEATS_PER_SECOND = 2f

/**
 * A wave made of many lines. The first and the last line follow two different curves and the others
 * lie in between, so the wave looks like a net that folds over itself wherever the curves cross.
 */
private class SoundWave(private val lineCount: Int, private val pointCount: Int) {

    /**
     * @param size palm length, which sets how thick the lines are
     * @param place turns a position along the wave, from 0 to 1, and a height of about -1 to 1 into a point
     * @param fade how bright the wave is at each position, from 0 to 1
     */
    fun draw(
        lights: LightBatch,
        time: Float,
        size: Float,
        brightness: Float,
        isClosed: Boolean = false,
        fade: (Float) -> Float = { 1f },
        place: (along: Float, height: Float) -> Vec3
    ) {
        val steps = if (isClosed) pointCount else pointCount - 1
        val first = FloatArray(pointCount) { curve(it / steps.toFloat(), time, seed = 0f) }
        val last = FloatArray(pointCount) { curve(it / steps.toFloat(), time * 0.8f, seed = 2.4f) }
        for (line in 0 until lineCount) {
            val share = line / (lineCount - 1f)
            val isEdge = line == 0 || line == lineCount - 1
            val light = brightness * if (isEdge) 1.1f else 0.5f
            lights.line(List(pointCount) { index ->
                val along = index / steps.toFloat()
                val point = place(along, first[index] + (last[index] - first[index]) * share)
                val color = SILVER.mix(if (share < 0.5f) AQUA else VIOLET, abs(share - 0.5f) * 1.2f)
                LinePoint(point.x, point.y, size * LINE_WIDTH, color, light * fade(along), heat = 0.15f)
            }, isClosed)
        }
    }

    /** Repeats after 1, so that a closed wave has no seam. */
    private fun curve(along: Float, time: Float, seed: Float): Float {
        val angle = along * TWO_PI
        val swell = 0.55f + 0.45f * sin(angle * 2 - time * 1.3f + seed * 3)
        val peaks = 0.6f * sin(angle * 4 + time * 2.1f + seed) + 0.4f * sin(angle * 7 - time * 3.2f + seed * 2) +
            0.16f * sin(angle * 11 + time * 4.3f + seed * 5)
        return peaks * swell + 0.12f * sin(angle + time + seed)
    }

    private companion object {
        /** In palm lengths. */
        const val LINE_WIDTH = 0.012f
    }
}

/** A note that bounces on one fingertip, inside a small ring of sound. */
private class SingingNote(private val note: EffectModel) : EffectForm {

    private val presence = Presence()
    private val wave = SoundWave(lineCount = 7, pointCount = 48)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return note.hide()
        val glow = presence.glow
        val beat = beat(frame.time)
        val center = hand.indexTip + hand.up * (hand.size * (0.45f + 0.12f * beat))
        lights.spot(center.x, center.y, hand.size * 0.6f, AQUA, (0.2f + 0.25f * beat) * glow)
        note.showOn(hand, center, hand.size * (0.36f + 0.05f * beat) * ease(glow), glow, frame.time)
        wave.draw(lights, frame.time, hand.size, glow, isClosed = true) { along, height ->
            val radius = hand.size * ease(glow) * (0.5f + 0.09f * height * (0.5f + beat))
            val angle = along * TWO_PI
            // Seen from the side, like a ring around the finger.
            hand.indexTip + hand.right * (cos(angle) * radius) +
                hand.up * (sin(angle) * radius * 0.35f + hand.size * 0.12f * height * (0.4f + beat))
        }
    }
}

/** A wide ribbon of sound that runs through two fingertips. */
private class SoundRibbon(private val notes: EffectModel) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.35f)
    private val wave = SoundWave(lineCount = 22, pointCount = 64)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return notes.hide()
        val glow = presence.glow
        val beat = beat(frame.time)
        val middle = (hand.indexTip + hand.middleTip) * 0.5f
        val center = middle + hand.up * (hand.size * (0.95f + 0.1f * beat))
        lights.spot(center.x, center.y, hand.size * 0.7f, VIOLET, 0.3f * glow)
        notes.showOn(hand, center, hand.size * (0.42f + 0.05f * beat) * ease(glow), glow, frame.time)
        val height = hand.size * (0.8f + 0.4f * beat) * ease(glow)
        wave.draw(lights, frame.time, hand.size, 0.5f * glow, fade = ::fadeAtEnds) { along, rise ->
            // Flat at both ends, as in a recording.
            middle + hand.right * ((along - 0.5f) * hand.size * LENGTH * ease(glow)) +
                hand.up * (rise * height * fadeAtEnds(along))
        }
    }

    private companion object {
        /** In palm lengths. */
        const val LENGTH = 4.4f
    }
}

private fun fadeAtEnds(along: Float) = sin(along * PI.toFloat())

/** A record that spins on the open palm, inside a ring of sound and bars that jump to the beat. */
private class RecordPlayer(private val record: EffectModel) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.35f)
    private val wave = SoundWave(lineCount = 10, pointCount = 72)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return record.hide()
        val glow = presence.glow
        val beat = beat(frame.time)
        val growth = ease(glow)
        lights.spot(hand.center.x, hand.center.y, hand.size * 1.4f, VIOLET, (0.2f + 0.2f * beat) * glow)
        record.showOn(hand, hand.center, hand.size * (0.85f + 0.04f * beat) * growth, glow, frame.time * 2f)
        wave.draw(lights, frame.time, hand.size, 0.7f * glow, isClosed = true) { along, height ->
            val angle = along * TWO_PI
            val radius = growth * (1.08f + 0.26f * height * (0.5f + 0.8f * beat))
            hand.onPalm(cos(angle) * radius, sin(angle) * radius)
        }
        for (bar in 0 until BARS) {
            val angle = bar * TWO_PI / BARS
            val level = 0.5f + 0.5f * sin(bar * 2.7f + frame.time * 6f) * sin(bar * 1.3f - frame.time * 3.7f)
            val length = 0.06f + 0.4f * level * (0.35f + 0.65f * beat)
            fun point(distance: Float, light: Float): LinePoint {
                val at = hand.onPalm(cos(angle) * distance * growth, sin(angle) * distance * growth)
                return LinePoint(at.x, at.y, hand.size * 0.03f, AQUA.mix(VIOLET, level), light * glow, heat = 0.4f)
            }
            lights.line(listOf(point(1.36f, 1.5f), point(1.36f + length, 1.5f)))
        }
    }

    private companion object {
        const val BARS = 44
    }
}

/** Sound that flows in from both sides on the five lines of a staff. */
private val STAFF = FistStyle(
    colors = AQUA to VIOLET,
    stream = Stream(perSecond = 50f, seconds = 1f, tail = 0.4f, points = 10, halfWidth = 0.026f) { progress, mote ->
        val left = 1f - progress
        val side = if (mote.number % 2 == 0) 1f else -1f
        val x = side * 3.4f * left
        Vec3(x, ((mote.number % 5 - 2) * 0.26f + 0.34f * sin(x * 1.7f + side * progress * 3f)) * minOf(1f, left * 2.2f), 0f)
    },
    // Bars of different heights, like those of an equalizer.
    outline = Outline { angle -> 0.6f + 0.4f * abs(sin(floor(angle * BARS / TWO_PI) * 2.4f)) }
)

private const val BARS = 24

/** The notes hop on their way around the speaker. */
private val HOPPING: Gathering = { seat, full, phase ->
    Orbit.TILTED(seat, full, phase) + Vec3(0f, 0.5f * abs(sin(phase * 2.6f + seat.number * 2.1f)) - 0.2f, 0f)
}

/**
 * A loudspeaker that gets louder in the fist. Opening the hand sends its sound across the screen, and the
 * notes stay to dance on a melody.
 */
private class Loudspeaker(random: Random, private val speaker: EffectModel, notes: List<EffectModel>) :
    ChargedForm(
        random, STAFF,
        Floaters(
            notes, random,
            Drift(size = 0.46f, sway = 0.1f, bob = 0.24f, pace = BEATS_PER_SECOND * 2f, rock = 0.35f, gather = HOPPING)
        )
    ) {

    private val wave = SoundWave(lineCount = 20, pointCount = 60)

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val beat = beat(frame.time)
        val radius = hand.size * (0.95f + 0.2f * full + 0.1f * beat * (0.3f + full)) * glow
        lights.spot(hand.center.x, hand.center.y, radius * 1.3f, VIOLET, (0.25f + 0.3f * full * beat) * glow)
        speaker.showOn(hand, hand.center, radius, brightness = 0.7f + 0.5f * full, frame.time)
        for (ring in 0 until RINGS) {
            // Rings of sound leave the speaker with every beat.
            val way = (frame.time * BEATS_PER_SECOND + ring).mod(RINGS.toFloat()) / RINGS
            lights.ring(
                hand.center, radius * (0.9f + 0.9f * way), hand.size * 0.04f, AQUA.mix(VIOLET, way),
                (0.3f + 0.9f * full) * (1f - way) * glow
            )
        }
    }

    override fun hideCharge() = speaker.hide()

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) {
        val beat = beat(frame.time)
        for (floater in floaters) {
            val color = AQUA.mix(VIOLET, floater.share)
            lights.spot(floater.center.x, floater.center.y, floater.radius * (1.3f + 0.4f * beat), color, 0.6f * floater.glow)
        }
        // The melody: a line that winds from the lowest note to the highest.
        val free = floaters.filter { it.age > 0f }.sortedBy { it.center.y }
        if (free.size < 2) return
        val light = free.minOf { it.age - 0.6f }.coerceIn(0f, 1f) * free.maxOf { it.glow }
        val size = free.maxOf { it.radius }
        lights.line(Curve.smooth(free.map { it.center }, steps = MELODY_STEPS).mapIndexed { index, at ->
            val along = index / (free.size * MELODY_STEPS.toFloat())
            val quiver = size * 0.16f * sin(index * 1.3f - frame.time * 9f) * beat
            LinePoint(at.x, at.y + quiver, size * 0.06f, AQUA.mix(VIOLET, along), 1.1f * light, heat = 0.3f)
        })
    }

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val left = 1f - age / SECONDS
        if (left <= 0f) return false
        val spread = 1f - left * left
        val width = 2.2f * frame.space.width * (0.35f + 0.65f * spread)
        wave.draw(lights, frame.time, hand.size, 0.9f * left, fade = ::fadeAtEnds) { along, height ->
            Vec3(
                hand.center.x + (along - 0.5f) * width,
                hand.center.y + height * hand.size * 1.9f * fadeAtEnds(along) * (0.35f + 0.65f * left),
                0f
            )
        }
        return true
    }

    private companion object {
        const val RINGS = 3
        const val MELODY_STEPS = 8
        const val SECONDS = 1.3f
    }
}
