package com.phamthang.base.domain.hand

import com.phamthang.base.domain.character.Finger
import com.phamthang.base.domain.character.Hand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FingersFollowerTest {

    private val follower = FingersFollower()
    private var time = 0L

    private fun onFrame(frame: CameraFrame = pictureFrame(), millis: Long = 33): Long {
        time += millis
        return follower.onFrame(frame, time)
    }

    private fun detect(vararg hands: HandObservation) = follower.onDetected(hands.toList(), onFrame(), VIEW)

    private fun hands() = follower.fingers(VIEW).hands

    private fun raised(hand: HandFingers = hands().single()) = hand.tips.filter { it.isRaised }.map { it.finger }

    /** An upright hand whose wrist is at [x] and [y], with the thumb to the right. */
    private fun hand(x: Float = 0.5f, y: Float = 0.8f, open: Set<Finger> = Finger.entries.toSet(), side: Hand? = null) =
        HandObservation(
            List(HandPoint.COUNT) { index ->
                val (right, up) = place(index, open)
                Vec3(x + right / VIEW, y - up, 0f)
            },
            side
        )

    /** To the right and up from the wrist, in image heights. The palm is 0.2 long and 0.12 wide. */
    private fun place(index: Int, open: Set<Finger>): Pair<Float, Float> {
        if (index == HandPoint.WRIST) return 0f to 0f
        val joint = (index - 1) % 4
        if (index <= HandPoint.THUMB_TIP) {
            return if (Finger.THUMB in open) 0.05f + 0.035f * joint to 0.05f + 0.03f * joint else 0.05f - 0.015f * joint to 0.05f + 0.03f * joint
        }
        val finger = (index - 5) / 4
        val right = 0.06f - 0.04f * finger
        // Folded, the finger comes back down over the palm.
        val up = if (Finger.entries[finger + 1] in open) 0.2f + 0.05f * joint else 0.2f + listOf(0f, 0.03f, 0f, -0.05f)[joint]
        return right to up
    }

    @Test
    fun `shows all five fingertips of an open hand where they are`() {
        detect(hand())
        val hand = hands().single()
        assertEquals(Finger.entries, hand.tips.map { it.finger })
        assertEquals(Finger.entries, raised())
        assertEquals(0.202f, hand.size, 0.01f)
        assertEquals("between the wrist and the middle finger", 0.8f - 0.65f * 0.2f, hand.palm.y, 1e-3f)
        val index = hand.tips[Finger.INDEX.ordinal].place
        assertEquals(0.5f + 0.06f / VIEW, index.x, 1e-3f)
        assertEquals(0.45f, index.y, 1e-3f)
    }

    @Test
    fun `tells which fingers are folded in`() {
        detect(hand(open = setOf(Finger.INDEX, Finger.MIDDLE)))
        assertEquals(listOf(Finger.INDEX, Finger.MIDDLE), raised())
        detect(hand(open = emptySet()))
        assertEquals("it may be a blur", listOf(Finger.INDEX, Finger.MIDDLE), raised())
        onFrame(millis = 160)
        assertEquals(emptyList<Finger>(), raised())
        detect(hand(open = setOf(Finger.THUMB)))
        assertEquals(listOf(Finger.THUMB), raised())
    }

    @Test
    fun `moves the fingertips with every camera frame between detections`() {
        detect(hand(x = 0.4f))
        for (step in 1..8) onFrame(pictureFrame(movedX = step * 8f, movedY = step * -2f))
        val tips = hands().single().tips
        // It looks one step ahead, to where the hand is by the time it is drawn.
        assertEquals(0.4f + 0.06f / VIEW + 9 * 8f / 640, tips[Finger.INDEX.ordinal].place.x, 0.01f)
        assertEquals(0.45f - 9 * 2f / 360, tips[Finger.INDEX.ordinal].place.y, 0.01f)
    }

    @Test
    fun `makes up for the time that the detection took`() {
        val number = onFrame()
        for (step in 1..10) onFrame(pictureFrame(movedX = step * 8f))
        follower.onDetected(listOf(hand(x = 0.3f)), number, VIEW)
        val place = hands().single().tips[Finger.MIDDLE.ordinal].place
        assertEquals(0.3f + 0.02f / VIEW + 11 * 8f / 640, place.x, 0.01f)
    }

    @Test
    fun `each hand keeps its number, whatever the order of the detections`() {
        detect(hand(x = 0.25f), hand(x = 0.75f))
        val (left, right) = hands()
        detect(hand(x = 0.74f), hand(x = 0.26f))
        assertEquals(listOf(left.number, right.number), hands().map { it.number })
        assertTrue(hands()[0].tips[0].place.x < hands()[1].tips[0].place.x)
    }

    @Test
    fun `one hand that is found twice counts once`() {
        detect(hand(x = 0.5f), hand(x = 0.51f))
        assertEquals(1, hands().size)
    }

    @Test
    fun `a short dropout does not lose the hand, a long one does`() {
        detect(hand())
        val number = hands().single().number
        repeat(4) { detect() }
        assertEquals(number, hands().single().number)
        repeat(8) { detect() }
        assertEquals(0, hands().size)
        detect(hand())
        assertNotEquals(number, hands().single().number)
    }

    @Test
    fun `a single wrong detection does not swap the hands`() {
        repeat(3) { detect(hand(side = Hand.LEFT)) }
        assertEquals(Hand.LEFT, hands().single().hand)
        detect(hand(side = Hand.RIGHT))
        assertEquals(Hand.LEFT, hands().single().hand)
    }

    @Test
    fun `two hands are never the same one`() {
        repeat(3) { detect(hand(x = 0.25f, side = Hand.RIGHT)) }
        detect(hand(x = 0.25f, side = Hand.RIGHT), hand(x = 0.75f, side = Hand.RIGHT))
        assertEquals(listOf(Hand.RIGHT, Hand.LEFT), hands().map { it.hand })
    }

    @Test
    fun `a mirrored picture shows the other hand`() {
        val number = onFrame(pictureFrame(isMirrored = true))
        follower.onDetected(listOf(hand(side = Hand.RIGHT)), number, VIEW)
        assertEquals(Hand.LEFT, hands().single().hand)
    }

    private companion object {
        /** The same as that of the picture, so nothing is cropped. */
        const val VIEW = 640 / 360f
    }
}
