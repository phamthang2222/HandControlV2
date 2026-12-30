package com.phamthang.base.domain.hand

import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackFingersUseCaseTest {

    private val detector = mockk<HandDetector> {
        every { load(any()) } returns Result.success(Unit)
        every { close() } just runs
    }
    private var nowMillis = 1_000L
    private val clock = MonotonicClock { nowMillis * 1_000_000 }
    private val logger = FakeLogger()
    private val thread = FakeThread(isManual = true)
    private val useCase = TrackFingersUseCase(
        BackgroundHandDetection(detector, thread, clock, TrackingReport(clock, logger, DeviceName("test"))),
        FingersFollower(),
        clock
    )

    private fun onFrame(movedX: Float = 0f) {
        nowMillis += 33
        useCase.onFrame(pictureFrame(movedX), viewAspect = 16 / 9f)
    }

    private fun hands() = useCase.fingers.value.hands

    @Test
    fun `moves with every camera frame while a detection is running`() {
        every { detector.detect(any(), any(), HandSearch.FINGERTIPS) } returns Result.success(listOf(handAt(0.2f)))
        onFrame()
        thread.runNext()
        val places = (1..5).map { step ->
            onFrame(movedX = step * 8f)
            hands().single().tips[1].place.x
        }
        assertEquals(places.sorted(), places)
        assertEquals(0.25f + 6 * 8f / 640, places.last(), 0.01f)
    }

    @Test
    fun `lets go of the hands when the detection fails`() {
        every { detector.detect(any(), any(), any()) } returns Result.success(listOf(handAt(0.2f)))
        onFrame()
        thread.runNext()
        onFrame()
        assertEquals(1, hands().size)
        every { detector.detect(any(), any(), any()) } returns Result.failure(IllegalStateException())
        thread.runNext()
        onFrame()
        assertTrue(hands().isEmpty())
    }

    @Test
    fun `reports a frame that it cannot read`() {
        useCase.onFrame(CameraFrame(ByteArray(3), 4, 4, 0, false), viewAspect = 1f)
        assertEquals(1, logger.errors.size)
    }
}
