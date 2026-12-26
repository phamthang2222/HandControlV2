package com.phamthang.base.domain.hand

import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TrackHandFrameUseCaseTest {

    private val detector = mockk<HandDetector>()
    private var nowMillis = 1_000L
    private val clock = MonotonicClock { nowMillis * 1_000_000 }
    private val logger = FakeLogger()
    private val report = TrackingReport(clock, logger, DeviceName("test"))
    private val thread = FakeThread(isManual = true)
    private val useCase = TrackHandFrameUseCase(
        BackgroundHandDetection(detector, thread, clock, logger, report), HandFrameFollower(), clock, logger, report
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
    fun `reports a frame that it cannot read`() {
        useCase.onFrame(CameraFrame(ByteArray(3), 4, 4, 0, false), viewAspect = 1f)
        assertEquals(1, logger.errors.size)
    }
}
