package com.phamthang.base.engine.render.character

import android.opengl.GLES20
import android.opengl.GLUtils
import android.os.SystemClock
import com.phamthang.base.domain.character.CastMember
import com.phamthang.base.domain.character.FingerSlot
import com.phamthang.base.domain.hand.SeenFingers
import com.phamthang.base.domain.hand.TrackingReport
import com.phamthang.base.engine.render.newTexture
import com.phamthang.base.engine.render.preservingGlState
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlinx.coroutines.flow.StateFlow

/**
 * Works out where the characters are, once for every camera frame.
 *
 * [create], [update] and [release] run on the camera's GL thread. [picture] may also be read on the
 * video encoder's thread, whose GL context shares textures with the camera's.
 *
 * @param fingers read just before drawing, so they do not have to wait for the main thread
 */
class CharacterLayer(
    private val fingers: StateFlow<SeenFingers>,
    private val report: TrackingReport
) {
    /** The character for each finger. More of them can come in later. */
    @Volatile
    var cast: Map<FingerSlot, CastMember> = emptyMap()

    @Volatile
    internal var picture: CharacterPicture? = null
        private set

    private val stage = CharacterStage()
    private val reader = Executors.newSingleThreadExecutor { Thread(it, "character-reader") }

    /** Read by [reader], and waiting to become a texture. */
    private val sheets = ConcurrentHashMap<String, CharacterSheet>()

    /** By the id of the character, like all of these. */
    private val looks = mutableMapOf<String, CharacterLook>()
    private val asked = mutableSetOf<String>()
    private var lastNanos = 0L

    internal fun create() {
        // The GL context may be new, so nothing from before is valid.
        forget()
        lastNanos = SystemClock.elapsedRealtimeNanos()
        report.note("gpu: ${GLES20.glGetString(GLES20.GL_RENDERER)}")
    }

    /** @param aspect width divided by height of the view */
    internal fun update(aspect: Float) {
        val now = SystemClock.elapsedRealtimeNanos()
        val step = ((now - lastNanos) / NANOS).coerceIn(0f, MAX_STEP_SECONDS)
        lastNanos = now
        val cast = cast
        load(cast.values)
        val seen = fingers.value
        picture = stage.draw(seen, aspect, now / 1_000_000, step) { slot -> cast[slot]?.let { looks[it.character.id] } }
        report.onDrawn(seen.timeMillis.takeIf { seen.hands.isNotEmpty() })
        val nanos = SystemClock.elapsedRealtimeNanos() - now
        report.onEffectDrawn("finger characters", nanos, shapes = picture?.parts?.size ?: 0)
    }

    /** Takes one step at a time, so that the camera image does not halt. */
    private fun load(members: Collection<CastMember>) {
        for (member in members) {
            val id = member.character.id
            if (id in looks) continue
            val sheet = sheets.remove(id)
            if (sheet != null) {
                looks[id] = CharacterLook(upload(sheet), sheet.layout, member.character.color.toColor())
                return
            }
            if (asked.add(id)) read(member)
        }
    }

    private fun read(member: CastMember) {
        // It refuses once the screen is closed, and then nobody needs the character any more.
        runCatching {
            reader.execute {
                runCatching { CharacterSheet.read(member.animation) }
                    .onSuccess { sheets[member.character.id] = it }
                    .onFailure { report.onFailure("Cannot read character ${member.character.id}", it) }
            }
        }
    }

    private fun upload(sheet: CharacterSheet): Int {
        var texture = 0
        preservingGlState {
            texture = newTexture(GLES20.GL_TEXTURE_2D)
            GLES20.glTexParameteri(
                GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR
            )
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, sheet.bitmap, 0)
            GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
            // Makes it visible to the encoder's GL context.
            GLES20.glFlush()
        }
        sheet.bitmap.recycle()
        return texture
    }

    private fun Int.toColor() = floatArrayOf(
        (this shr 16 and 0xFF) / 255f, (this shr 8 and 0xFF) / 255f, (this and 0xFF) / 255f
    )

    internal fun release() {
        val textures = looks.values.map { it.texture }.toIntArray()
        GLES20.glDeleteTextures(textures.size, textures, 0)
        forget()
    }

    private fun forget() {
        picture = null
        looks.clear()
        // What is read but not shown yet is still good. Everything else has to be read again.
        asked.retainAll(sheets.keys)
        stage.clear()
    }

    /** Call it when the screen is closed. */
    fun close() {
        reader.shutdown()
    }

    private companion object {
        const val NANOS = 1_000_000_000f
        const val MAX_STEP_SECONDS = 0.1f
    }
}
