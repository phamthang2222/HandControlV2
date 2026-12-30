package com.phamthang.base.engine.render.character

import com.phamthang.base.engine.render.character.CharacterPicture.Kind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/** One of them is drawn by lot each time a hand closes. */
internal val HAND_EFFECTS: List<HandEffect> =
    listOf(EnergyBall, GiftBox, Carousel, Bubbles, Portals, Fireworks)

/** The characters whirl into a ball of light. It grows while the hand is closed, and then bursts. */
internal object EnergyBall : HandEffect {
    override val openSeconds = 1.1f
    private const val SPARKS = 22
    private const val BURST = 36

    override fun closedPose(scene: HandScene, performer: Performer, index: Int): Pose {
        val part = scene.progress(index * 0.05f, 0.65f + index * 0.05f)
        val away = 1 - easeIn(part)
        val turn = part * 1.1f
        val x = performer.start.x * away
        val y = performer.start.y * away
        return Pose(
            scene.x + x * cosTurn(turn) - y * sinTurn(turn),
            scene.y + x * sinTurn(turn) + y * cosTurn(turn),
            performer.start.scale * mix(1f, 0.15f, part),
            performer.start.opacity * (1 - scene.progress(0.5f + index * 0.05f, 0.65f + index * 0.05f)),
            part * 1.5f
        )
    }

    override fun openPose(scene: HandScene, performer: Performer, index: Int): Pose {
        val part = scene.progress(0.05f + index * 0.03f, 0.6f + index * 0.03f)
        return Pose(
            mix(scene.x, performer.tipX, easeOut(part)),
            mix(scene.y, performer.tipY, easeOut(part)) + arc(part) * scene.size * 0.45f,
            jump(part).coerceAtLeast(0f),
            scene.progress(0.05f, 0.15f)
        )
    }

    override fun drawBehind(scene: HandScene, isClosed: Boolean, out: PictureBuilder) = with(scene) {
        if (!isClosed) {
            for (ring in 0..1) {
                val part = progress(ring * 0.12f, 0.75f + ring * 0.12f)
                val radius = size * mix(0.4f, 2.6f, easeOut(part))
                out.ring(x, y, radius, color(ring), 1 - part)
            }
        }
    }

    override fun drawInFront(scene: HandScene, isClosed: Boolean, out: PictureBuilder) = with(scene) {
        val grown = size * mix(0.5f, 1.05f, easeOut((heldSeconds / 2.5f).coerceAtMost(1f)))
        if (isClosed) {
            for (spark in 0 until SPARKS) {
                val part = fraction(seconds * 0.9f + scatter(spark))
                val away = size * (0.3f + 1.5f * (1 - part) * (1 - part))
                val turns = scatter(spark, 1) + part * 0.45f
                val side = size * 0.13f * (0.5f + scatter(spark, 2))
                out.shape(
                    Kind.SPARK, x + cosTurn(turns) * away, y + sinTurn(turns) * away, side, side,
                    color(spark), arc(part) * progress(0f, 0.3f)
                )
            }
            val beat = 1 + 0.05f * sinTurn(seconds * 2)
            ball(grown * jump(progress(0.15f, 0.7f)).coerceAtLeast(0f) * beat, 1f, seconds, out)
        } else {
            for (spark in 0 until BURST) {
                val part = progress(0f, 0.6f + 0.45f * scatter(spark, 3))
                val away = size * (0.3f + 2.2f * scatter(spark, 4)) * easeOut(part)
                val side = size * 0.17f * (1 - part) * (0.6f + scatter(spark, 5))
                val turns = spark / BURST.toFloat()
                out.shape(
                    Kind.SPARK, x + cosTurn(turns) * away, y + sinTurn(turns) * away, side, side, color(spark), 1 - part
                )
            }
            val part = progress(0f, 0.3f)
            ball(grown * mix(1f, 1.5f, easeOut(part)), (1 - part) * (1 - part), heldSeconds, out)
        }
    }

    /** Lights of all colors go around in it. */
    private fun HandScene.ball(radius: Float, opacity: Float, time: Float, out: PictureBuilder) {
        performers.forEachIndexed { index, performer ->
            val turns = index / performers.size.toFloat() + time * 0.7f
            val away = radius * 0.5f
            val side = radius * 0.8f
            out.shape(
                Kind.CLOUD, x + cosTurn(turns) * away, y + sinTurn(turns) * away, side, side, performer.color, opacity
            )
        }
        out.shape(Kind.BALL, x, y, radius, radius, color(0), opacity)
    }
}

/** The characters hop into a gift box, which opens with confetti. */
internal object GiftBox : HandEffect {
    override val openSeconds = 1.5f
    private const val CONFETTI = 44
    private const val HALF_WIDTH = 0.5f
    private const val HALF_HEIGHT = 0.4f

    private fun HandScene.boxY() = y + size * 0.45f

    override fun closedPose(scene: HandScene, performer: Performer, index: Int): Pose = with(scene) {
        val part = progress(0.2f + index * 0.07f, 0.65f + index * 0.07f)
        val pose = fromStart(performer, x, boxY() - size * 0.2f, part)
        Pose(
            pose.x, pose.y + arc(part) * size * 0.8f, pose.scale * mix(1f, 0.35f, part),
            pose.opacity * (1 - progress(0.6f + index * 0.07f, 0.65f + index * 0.07f)), pose.turn
        )
    }

    override fun openPose(scene: HandScene, performer: Performer, index: Int): Pose = with(scene) {
        val part = progress(0.12f + index * 0.07f, 0.72f + index * 0.07f)
        Pose(
            mix(x, performer.tipX, part),
            mix(boxY() - size * 0.2f, performer.tipY, part) + arc(part) * size * 0.9f,
            mix(0.35f, 1f, easeOut(part)),
            if (part > 0f) 1f else 0f,
            // Rolls over once in the air.
            0.5f * sinTurn(part) * if (index % 2 == 0) 1 else -1
        )
    }

    override fun drawInFront(scene: HandScene, isClosed: Boolean, out: PictureBuilder) = with(scene) {
        val color = color(0)
        val y = boxY()
        if (isClosed) {
            val grown = size * jump(progress(0f, 0.3f)).coerceAtLeast(0f)
            // It shakes, rests, and shakes again.
            val excited = (sinTurn(seconds * 0.8f) * 0.7f + 0.5f).coerceIn(0f, 1f) * progress(0.8f, 1.1f)
            val turn = sinTurn(seconds * 5) * 0.09f * excited
            val squash = 1 + 0.05f * sinTurn(seconds * 5 + 0.25f) * excited
            // Open until everyone is in.
            val lid = 1 - progress(0.85f, 1.05f)
            box(y, grown, squash, turn, 1f, color, out)
            lid(x - lid * size * 0.45f, y + lid * size * 0.35f, y, grown, squash, turn + lid * 0.7f, 1f, color, out)
        } else {
            val gone = 1 - progress(0.8f, 1.15f)
            for (piece in 0 until CONFETTI) {
                val time = (seconds - 0.05f).coerceAtLeast(0f)
                val right = (scatter(piece) - 0.5f) * 3.6f * (1 - exp(-1.8f * time)) / 1.2f
                val up = (2.2f + 2.6f * scatter(piece, 1)) * time - 2.6f * time * time
                val spin = seconds * (1.5f + 2 * scatter(piece, 2)) + scatter(piece, 3)
                val side = size * 0.055f
                out.shape(
                    Kind.PAPER, x + right * size, y + (HALF_HEIGHT + up) * size,
                    side, side * 1.6f * (0.15f + abs(cosTurn(spin))),
                    if (piece % 6 == 5) GOLD else color(piece), 1 - progress(1f, 1.45f), spin
                )
            }
            val push = 1 + 0.18f * arc(progress(0f, 0.25f))
            box(y, size * mix(0.7f, 1f, gone), push, 0f, gone, color, out)
            val part = progress(0f, 0.8f)
            lid(
                x + size * 0.9f * part, y + size * (1.9f * easeOut(part) - 0.7f * part * part), y,
                size, 1f, -2.4f * part, 1 - progress(0.5f, 0.8f), color, out
            )
        }
    }

    private fun HandScene.box(
        y: Float, scale: Float, squash: Float, turn: Float, opacity: Float, color: FloatArray, out: PictureBuilder
    ) = out.shape(Kind.BOX, x, y, HALF_WIDTH * scale / squash, HALF_HEIGHT * scale * squash, color, opacity, turn)

    /** @param boxY around which it turns together with the box */
    private fun HandScene.lid(
        lidX: Float, lidY: Float, boxY: Float, scale: Float, squash: Float, turn: Float, opacity: Float,
        color: FloatArray, out: PictureBuilder
    ) {
        val above = (HALF_HEIGHT * squash + 0.2f) * scale
        val isOnBox = lidX == x && lidY == boxY
        out.shape(
            Kind.LID, lidX - if (isOnBox) sin(turn) * above else 0f, lidY + above,
            (HALF_WIDTH + 0.06f) * scale / squash, 0.28f * scale, color, opacity, turn
        )
    }
}

/** The characters ride around the fist, and get off one after the other. */
internal object Carousel : HandEffect {
    override val openSeconds = 1.5f
    private const val TAIL = 14

    private class Seat(val x: Float, val y: Float, val scale: Float)

    /** @param wide 1 while the hand is closed */
    private fun HandScene.seat(turns: Float, wide: Float): Seat {
        val back = sinTurn(turns)
        return Seat(
            x + cosTurn(turns) * size * 1.15f * wide, y + back * size * 0.42f * wide, 0.62f - 0.14f * back
        )
    }

    /** Speeds up while the hand is closed. */
    private fun turnsAt(seconds: Float) = 0.35f * seconds + 0.45f * (seconds - 1 + exp(-seconds))

    private fun HandScene.turns(index: Int) = index / performers.size.toFloat() + turnsAt(heldSeconds)

    override fun closedPose(scene: HandScene, performer: Performer, index: Int): Pose = with(scene) {
        val part = easeOut(progress(0f, 0.6f))
        val seat = seat(turns(index), 1f)
        val pose = fromStart(performer, seat.x, seat.y - size * 0.25f, part)
        Pose(pose.x, pose.y, mix(pose.scale, seat.scale, part), mix(pose.opacity, 1f, part), pose.turn)
    }

    override fun openPose(scene: HandScene, performer: Performer, index: Int): Pose = with(scene) {
        val seat = seat(turns(index) + 0.9f * easeOut(progress(0f, 1.2f)), 1 + 0.35f * easeOut(progress(0f, 0.3f)))
        val part = progress(landsAt(index) - 0.4f, landsAt(index))
        Pose(
            mix(seat.x, performer.tipX, part),
            mix(seat.y - size * 0.25f, performer.tipY, part) + arc(part) * size * 0.35f,
            mix(seat.scale, 1f, part)
        )
    }

    private fun landsAt(index: Int) = 0.65f + index * 0.11f

    override fun drawBehind(scene: HandScene, isClosed: Boolean, out: PictureBuilder) = with(scene) {
        val opacity = if (isClosed) progress(0.2f, 0.7f) else 1 - progress(0.3f, 0.9f)
        val wide = if (isClosed) 1f else 1 + 0.6f * easeOut(progress(0f, 0.6f))
        val ahead = if (isClosed) 0f else 0.9f * easeOut(progress(0f, 1.2f))
        performers.forEachIndexed { index, performer ->
            out.beginStrip(Kind.TRAIL, texture = 0)
            for (step in 0..TAIL) {
                val part = step / TAIL.toFloat()
                val turns = turns(index) + ahead - part * 0.3f
                val half = size * 0.1f * (1 - part)
                val seat = seat(turns, wide)
                // Across the ring, which looks flat from the side.
                val acrossX = cosTurn(turns) * half
                val acrossY = half * 0.55f + abs(sinTurn(turns)) * half * 0.45f
                val side = if (sinTurn(turns) < 0) -1 else 1
                out.stripPoint(seat.x + acrossX, seat.y + acrossY * side, 0f, 1f, performer.color, opacity * (1 - part))
                out.stripPoint(seat.x - acrossX, seat.y - acrossY * side, 0f, -1f, performer.color, opacity * (1 - part))
            }
            out.endStrip()
        }
    }

    override fun drawInFront(scene: HandScene, isClosed: Boolean, out: PictureBuilder) = with(scene) {
        if (isClosed) return@with
        performers.forEachIndexed { index, performer ->
            val part = progress(landsAt(index), landsAt(index) + 0.4f)
            if (part > 0f) stars(performer.tipX, performer.tipY + size * 0.2f, index, performer.color, part, out)
        }
    }

    private fun HandScene.stars(x: Float, y: Float, index: Int, color: FloatArray, part: Float, out: PictureBuilder) {
        for (star in 0 until 7) {
            val turns = star / 7f + scatter(index)
            val away = size * 0.75f * easeOut(part)
            val side = size * 0.15f * (1 - part)
            out.shape(Kind.SPARK, x + cosTurn(turns) * away, y + sinTurn(turns) * away, side, side, color, 1 - part)
        }
    }
}

/** Every character floats in a bubble around the fist until it pops. */
internal object Bubbles : HandEffect {
    override val openSeconds = 1.2f
    private const val RADIUS = 0.46f
    private const val SCALE = 0.72f
    private const val DROPS = 9

    /** The middle of a bubble, seen from the palm. */
    private fun HandScene.place(performer: Performer, index: Int, time: Float): Pair<Float, Float> {
        // In an arch over the fist, in the same order as the fingers, so that nobody has to cross over.
        val order = performers.count { it.start.x < performer.start.x }
        val turns = 0.25f + (if (performers.size > 1) 0.5f - order / (performers.size - 1f) else 0f) * 0.62f
        val x = cosTurn(turns) * 1.35f + 0.07f * sinTurn(time * 0.31f + scatter(index))
        val y = sinTurn(turns) * 1.15f + 0.1f * sinTurn(time * 0.43f + scatter(index, 1))
        return x * size to y * size
    }

    private fun popsAt(index: Int) = index * 0.06f

    override fun closedPose(scene: HandScene, performer: Performer, index: Int): Pose = with(scene) {
        val part = easeOut(progress(0f, 0.7f))
        val (right, up) = place(performer, index, seconds)
        val pose = fromStart(performer, x + right, y + up - size * CHARACTER_SIZE * SCALE * 0.45f, part)
        Pose(
            pose.x, pose.y, mix(pose.scale, SCALE, part), mix(pose.opacity, 1f, part),
            0.12f * sinTurn(seconds * 0.37f + scatter(index)) * part
        )
    }

    override fun openPose(scene: HandScene, performer: Performer, index: Int): Pose = with(scene) {
        val part = progress(popsAt(index), popsAt(index) + 0.75f)
        val pose = fromStart(performer, performer.tipX, performer.tipY, easeOut(progress(popsAt(index), popsAt(index) + 0.45f)))
        // Falls down and bounces twice.
        val height = abs(cosTurn(part * 0.625f)) * (1 - part) * (1 - part)
        Pose(pose.x, pose.y + (height - (1 - part)).coerceAtLeast(0f) * size + arc(part) * size * 0.1f, mix(pose.scale, 1f, easeOut(part)))
    }

    override fun drawInFront(scene: HandScene, isClosed: Boolean, out: PictureBuilder) = with(scene) {
        performers.forEachIndexed { index, performer ->
            val pop = if (isClosed) 0f else progress(popsAt(index), popsAt(index) + 0.14f)
            // It stays where it was when it pops.
            val middleX: Float
            val middleY: Float
            if (isClosed) {
                middleX = performer.pose.x
                middleY = performer.pose.y + size * CHARACTER_SIZE * performer.pose.scale * 0.45f
            } else {
                middleX = x + performer.start.x
                middleY = y + performer.start.y + size * CHARACTER_SIZE * performer.start.scale * 0.45f
            }
            val grown = if (isClosed) jump(progress(0.15f + index * 0.05f, 0.6f + index * 0.05f)).coerceAtLeast(0f) else 1f
            val wobble = 0.03f * sinTurn(heldSeconds * 0.9f + scatter(index))
            val radius = size * RADIUS * grown * (1 + 0.35f * pop)
            out.shape(
                Kind.BUBBLE, middleX, middleY, radius * (1 + wobble), radius * (1 - wobble), performer.color, 1 - pop
            )
        }
        if (isClosed) return@with
        performers.forEachIndexed { index, performer ->
            val part = progress(popsAt(index), popsAt(index) + 0.5f)
            if (part <= 0f) return@forEachIndexed
            val middleY = y + performer.start.y + size * CHARACTER_SIZE * performer.start.scale * 0.45f
            for (drop in 0 until DROPS) {
                val turns = (drop + scatter(index)) / DROPS
                val away = size * mix(RADIUS, 0.95f, easeOut(part))
                val side = size * 0.13f * (1 - part)
                out.shape(
                    Kind.SPARK, x + performer.start.x + cosTurn(turns) * away,
                    middleY + sinTurn(turns) * away - easeIn(part) * size * 0.35f, side, side, performer.color, 1 - part
                )
            }
        }
    }
}

/** A portal swallows the characters, and every finger opens a small one for them to come out. */
internal object Portals : HandEffect {
    override val openSeconds = 1.3f
    private const val SPARKS = 18

    override fun closedPose(scene: HandScene, performer: Performer, index: Int): Pose = with(scene) {
        val part = progress(0.2f + index * 0.09f, 0.8f + index * 0.09f)
        val away = 1 - easeIn(part)
        val turn = easeIn(part) * 0.8f
        val start = performer.start
        Pose(
            x + (start.x * cosTurn(turn) - start.y * sinTurn(turn)) * away,
            y + (start.x * sinTurn(turn) + start.y * cosTurn(turn)) * away,
            start.scale * (1 - easeIn(part)), start.opacity, easeIn(part) * 5
        )
    }

    private fun comesAt(index: Int) = 0.2f + index * 0.07f

    override fun openPose(scene: HandScene, performer: Performer, index: Int): Pose = with(scene) {
        val part = progress(comesAt(index), comesAt(index) + 0.45f)
        Pose(
            performer.tipX, performer.tipY + arc(part) * size * 0.3f, jump(part).coerceAtLeast(0f),
            if (part > 0f) 1f else 0f
        )
    }

    override fun drawBehind(scene: HandScene, isClosed: Boolean, out: PictureBuilder) = with(scene) {
        val opened = if (isClosed) jump(progress(0f, 0.4f)) else 1 - easeIn(progress(0f, 0.25f))
        val radius = size * 0.95f * opened.coerceAtLeast(0f)
        out.shape(Kind.PORTAL, x, y, radius, radius, color(0), 1f)
        if (isClosed) return@with
        performers.forEachIndexed { index, performer ->
            val out1 = progress(comesAt(index) - 0.15f, comesAt(index) + 0.1f)
            val wide = size * 0.42f * (jump(out1).coerceAtLeast(0f)) * (1 - easeIn(progress(0.95f, 1.25f)))
            out.shape(Kind.PORTAL, performer.tipX, performer.tipY, wide, wide * 0.42f, performer.color, 1f)
        }
    }

    override fun drawInFront(scene: HandScene, isClosed: Boolean, out: PictureBuilder) = with(scene) {
        if (isClosed) {
            for (spark in 0 until SPARKS) {
                val part = fraction(seconds * 0.7f + scatter(spark))
                val away = size * mix(1.7f, 0.1f, easeIn(part))
                val turns = scatter(spark, 1) + easeIn(part) * 0.9f
                val side = size * 0.12f * (1 - 0.6f * part)
                out.shape(
                    Kind.SPARK, x + cosTurn(turns) * away, y + sinTurn(turns) * away, side, side,
                    color(spark), arc(part) * progress(0.1f, 0.5f)
                )
            }
        } else {
            performers.forEachIndexed { index, performer ->
                for (spark in 0 until 5) {
                    val part = progress(comesAt(index), comesAt(index) + 0.35f + 0.3f * scatter(spark, index))
                    val side = size * 0.11f * (1 - part)
                    if (part > 0f) out.shape(
                        Kind.SPARK, performer.tipX + size * 0.7f * (scatter(spark, index + 5) - 0.5f),
                        performer.tipY + size * 1.1f * easeOut(part) * (0.5f + 0.5f * scatter(spark, index + 9)),
                        side, side, performer.color, 1 - part
                    )
                }
            }
        }
    }
}

/** Sparks gather in the fist, and every finger shoots its own firework with the character in it. */
internal object Fireworks : HandEffect {
    override val openSeconds = 1.5f
    private const val SPARKS = 26
    private const val RAYS = 14
    private const val RAY_STEPS = 4

    override fun closedPose(scene: HandScene, performer: Performer, index: Int): Pose = with(scene) {
        val part = easeIn(progress(0.35f, 0.75f))
        val pose = fromStart(performer, x, y, part)
        val shake = size * 0.035f * progress(0f, 0.2f) * (1 - part)
        Pose(
            pose.x + sinTurn(seconds * 11 + scatter(index)) * shake, pose.y + sinTurn(seconds * 13) * shake,
            pose.scale * (1 - part), pose.opacity, pose.turn
        )
    }

    private fun burstsAt(index: Int) = 0.28f + 0.09f * ((index * 2) % 5)

    /** Where the firework of a finger goes off. */
    private fun HandScene.burstX(performer: Performer) = performer.tipX + (performer.tipX - x) * 0.3f

    private fun HandScene.burstY(performer: Performer, index: Int) =
        performer.tipY + size * (0.75f + 0.35f * scatter(index, 7))

    override fun openPose(scene: HandScene, performer: Performer, index: Int): Pose = with(scene) {
        val shown = progress(burstsAt(index), burstsAt(index) + 0.25f)
        val part = progress(burstsAt(index) + 0.2f, burstsAt(index) + 0.75f)
        Pose(
            mix(burstX(performer), performer.tipX, easeIn(part)),
            mix(burstY(performer, index) - size * 0.35f, performer.tipY, easeIn(part)),
            jump(shown).coerceAtLeast(0f), if (shown > 0f) 1f else 0f
        )
    }

    override fun drawBehind(scene: HandScene, isClosed: Boolean, out: PictureBuilder) = with(scene) {
        if (isClosed) return@with
        performers.forEachIndexed { index, performer ->
            val burst = burstsAt(index)
            val flash = progress(burst, burst + 0.3f)
            if (flash > 0f && flash < 1f) {
                val radius = size * mix(0.4f, 1f, flash)
                out.shape(Kind.GLOW, burstX(performer), burstY(performer, index), radius, radius, performer.color, 1 - flash)
            }
        }
        performers.forEachIndexed { index, performer ->
            val burst = burstsAt(index)
            if (seconds < burst) {
                val part = progress(burst - 0.28f, burst)
                // The rocket and what it leaves behind.
                for (step in 0 until 5) {
                    val at = easeOut((part - step * 0.07f).coerceAtLeast(0f))
                    val side = size * (0.3f - step * 0.045f)
                    out.shape(
                        Kind.SPARK, mix(performer.tipX, burstX(performer), at),
                        mix(performer.tipY, burstY(performer, index), at), side, side, performer.color,
                        if (part > 0f) 1 - step * 0.18f else 0f
                    )
                }
                return@forEachIndexed
            }
            val part = progress(burst, burst + 0.8f)
            if (part >= 1f) return@forEachIndexed
            // First all streaks and then all heads, so that they are only two parts of the picture.
            for (isHead in listOf(false, true)) {
                for (ray in 0 until RAYS) {
                    val turns = (ray + scatter(index)) / RAYS
                    val color = if (ray % 4 == 1) GOLD else performer.color
                    val far = size * if (ray % 2 == 0) 1.25f else 0.8f
                    ray(burstX(performer), burstY(performer, index), turns, far, part, color, isHead, out)
                }
            }
        }
    }

    /** A streak that flies [far] away from the middle of the firework and sinks, or the spark at its head. */
    private fun HandScene.ray(
        middleX: Float, middleY: Float, turns: Float, far: Float, part: Float, color: FloatArray, isHead: Boolean,
        out: PictureBuilder
    ) {
        val cos = cosTurn(turns)
        val sin = sinTurn(turns)
        val opacity = 1 - part * part
        fun x(at: Float) = middleX + cos * far * easeOut(at)
        fun y(at: Float) = middleY + sin * far * easeOut(at) - at * at * size * 0.5f
        if (isHead) {
            val side = size * 0.17f * (1 - part * 0.5f)
            out.shape(Kind.SPARK, x(part), y(part), side, side, color, opacity)
            return
        }
        out.beginStrip(Kind.TRAIL, texture = 0)
        for (step in 0..RAY_STEPS) {
            val behind = step / RAY_STEPS.toFloat()
            val at = (part - behind * 0.22f).coerceAtLeast(0f)
            val half = size * 0.05f * (1 - behind)
            out.stripPoint(x(at) - sin * half, y(at) + cos * half, 0f, 1f, color, opacity * (1 - behind))
            out.stripPoint(x(at) + sin * half, y(at) - cos * half, 0f, -1f, color, opacity * (1 - behind))
        }
        out.endStrip()
    }

    override fun drawInFront(scene: HandScene, isClosed: Boolean, out: PictureBuilder) = with(scene) {
        if (!isClosed) return@with
        val charge = progress(0.3f, 1.6f)
        val beat = 1 + 0.08f * sin(seconds * 6 * PI.toFloat())
        val radius = size * mix(0.3f, 0.95f, charge) * beat
        performers.forEachIndexed { index, performer ->
            val turns = index / performers.size.toFloat() - seconds * 0.4f
            out.shape(
                Kind.CLOUD, x + cosTurn(turns) * radius * 0.45f, y + sinTurn(turns) * radius * 0.45f, radius, radius,
                performer.color, 0.8f * progress(0.3f, 0.7f)
            )
        }
        for (spark in 0 until SPARKS) {
            val part = fraction(seconds * 1.3f + scatter(spark))
            val away = size * 1.6f * (1 - easeOut(part)) + size * 0.12f
            val turns = scatter(spark, 1)
            val side = size * 0.13f * (0.5f + scatter(spark, 2))
            out.shape(
                Kind.SPARK, x + cosTurn(turns) * away, y + sinTurn(turns) * away, side, side,
                if (spark % 5 == 4) GOLD else color(spark), arc(part) * progress(0.1f, 0.4f)
            )
        }
        // They crackle around the fist.
        for (star in 0 until 8) {
            val time = seconds * 2.2f + scatter(star, 3)
            val round = floor(time)
            val turns = scatter(star, round % 50)
            val away = size * (0.6f + 0.5f * scatter(star, 60 + round % 50))
            val side = size * 0.22f * arc(fraction(time)) * charge
            out.shape(Kind.SPARK, x + cosTurn(turns) * away, y + sinTurn(turns) * away, side, side, WHITE, charge)
        }
    }

    private fun floor(value: Float) = kotlin.math.floor(value).toInt()
}
