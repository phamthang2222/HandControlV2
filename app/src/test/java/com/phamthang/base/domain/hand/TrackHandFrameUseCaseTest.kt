package com.phamthang.base.domain.hand

import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackHandFrameUseCaseTest {

    private val detector = mockk<HandDetector> { every { load(any()) } returns Result.success(Unit) }
    private var nowMillis = 1_000L
    private val clock = MonotonicClock { nowMillis * 1_000_000 }
    private val logger = FakeLogger()
    private val report = TrackingReport(clock, logger, DeviceName("test"))
    private val thread = FakeThread(isManual = true)
    private val useCase = TrackHandFrameUseCase(
        BackgroundHandDetection(detector, thread, clock, report), HandFrameFollower(), clock
    )

    private fun onFrame(movedX: Float = 0f) {
        nowMillis += 33
        useCase.onFrame(pictureFrame(movedX), viewAspect = 16 / 9f)
    }

    @Test
    fun `moves with every camera frame while a detection is running`() {
        every { detector.detect(any(), any(), HandSearch.FINGERTIPS) } returns
            Result.success(listOf(handAt(0.2f), handAt(0.7f)))
        onFrame()
        thread.runNext()
        val places = (1..5).map { step ->
            onFrame(movedX = step * 8f)
            checkNotNull(useCase.handFrame.value).first.index.x
        }
        assertEquals(places.sorted(), places)
        assertEquals(0.25f + 6 * 8f / 640, places.last(), 0.006f)
    }

    @Test
    fun `drops the frame when the detection fails`() {
        every { detector.close() } just runs
        every { detector.detect(any(), any(), any()) } returns Result.success(listOf(handAt(0.2f), handAt(0.7f)))
        onFrame()
        thread.runNext()
        onFrame()
        assertNotNull(useCase.handFrame.value)
        every { detector.detect(any(), any(), any()) } returns Result.failure(IllegalStateException())
        thread.runNext()
        onFrame()
        assertNull(useCase.handFrame.value)
    }

    @Test
    fun `the log tells of the detections as well as of the camera`() {
        every { detector.detect(any(), any(), any()) } returns Result.success(listOf(handAt(0.2f), handAt(0.7f)))
        repeat(62) {
            onFrame()
            thread.runNext()
        }
        val summary = logger.infos.toString()
        assertTrue(summary, "1 camera: 30.3 fps" in summary)
        assertTrue(summary, "3 detect: 30.3 times/s" in summary)
        assertTrue(summary, "4 hands: both in 61, one in 0 of 61 detections, shown 98% of the time" in summary)
    }

    @Test
    fun `reports a frame that it cannot read`() {
        useCase.onFrame(CameraFrame(ByteArray(3), 4, 4, 0, false), viewAspect = 1f)
        assertEquals(1, logger.errors.size)
    }
}
