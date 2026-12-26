package com.phamthang.base.domain.hand

import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class BackgroundHandDetectionTest {

    private val detector = mockk<HandDetector> { every { load(any()) } returns Result.success(Unit) }
    private var nowMillis = 1_234L
    private val clock = MonotonicClock { nowMillis * 1_000_000 }
    private val logger = FakeLogger()
    private val results = mutableListOf<Result<DetectedHands>>()

    private fun detection(thread: BackgroundThread) =
        BackgroundHandDetection(detector, thread, clock, TrackingReport(clock, logger, DeviceName("test")))

    private fun BackgroundHandDetection.offer(brightness: Int = 0) {
        val data = ByteArray(4 * 2 * 3 / 2) { 128.toByte() }
        data.fill(brightness.toByte(), 0, 8)
        offer(CameraFrame(data, 4, 2, 0, false), nowMillis, HandSearch.FINGERTIPS) { results += it }
        // The camera writes the next frame into the same buffer.
        data.fill(0)
    }

    @Test
    fun `skips the frames that come in while it is busy`() {
        val seen = mutableListOf<Int>()
        every { detector.detect(any(), any(), any()) } answers {
            seen += firstArg<UprightImage>().pixels[0] and 0xFF
            Result.success(emptyList())
        }
        val thread = FakeThread(isManual = true)
        val detection = detection(thread)
        for (brightness in listOf(10, 20, 30)) detection.offer(brightness)
        thread.runNext()
        detection.offer(40)
        thread.runNext()
        assertEquals(listOf(10, 40), seen)
        assertEquals(2, results.size)
    }

    @Test
    fun `starts the detector afresh some time after it failed`() {
        val cause = IllegalStateException("model error")
        every { detector.detect(any(), any(), any()) } returns Result.failure(cause)
        every { detector.close() } just runs
        val detection = detection(FakeThread())
        detection.offer()
        assertSame(cause, logger.errors.single())
        assertTrue(results.single().isFailure)
        verify(exactly = 1) { detector.close() }

        every { detector.detect(any(), any(), any()) } returns Result.success(emptyList())
        nowMillis += 1_000
        detection.offer()
        assertEquals(1, results.size)
        nowMillis += 1_000
        detection.offer()
        assertTrue(results.last().isSuccess)
    }

    @Test
    fun `loads the model before the first frame, and only once`() {
        every { detector.detect(any(), any(), any()) } returns Result.success(emptyList())
        val thread = FakeThread(isManual = true)
        val detection = detection(thread)
        detection.prepare(HandSearch.FINGERTIPS)
        // This frame comes too early and is skipped.
        detection.offer()
        thread.runNext()
        detection.offer()
        thread.runNext()
        assertEquals(1, results.size)
        verify(exactly = 1) { detector.load(HandSearch.FINGERTIPS) }
    }

    @Test
    fun `says so when the model cannot be loaded`() {
        val cause = UnsatisfiedLinkError("no library for this phone")
        every { detector.load(any()) } returns Result.failure(cause)
        every { detector.close() } just runs
        detection(FakeThread()).prepare(HandSearch.FINGERTIPS)
        assertSame(cause, logger.errors.single())
    }

    @Test
    fun `goes on when the result cannot be used`() {
        every { detector.detect(any(), any(), any()) } returns Result.success(emptyList())
        val detection = detection(FakeThread())
        val frame = CameraFrame(ByteArray(12), 4, 2, 0, false)
        detection.offer(frame, nowMillis, HandSearch.GESTURES) { error("broken") }
        assertEquals(1, logger.errors.size)
        detection.offer()
        assertEquals(1, results.size)
    }

    @Test
    fun `closes the detector after a detection that is still running`() {
        every { detector.detect(any(), any(), any()) } returns Result.success(emptyList())
        every { detector.close() } just runs
        val thread = FakeThread(isManual = true)
        val detection = detection(thread)
        detection.offer()
        detection.close()
        detection.close()
        detection.offer()
        verify(exactly = 0) { detector.close() }
        assertTrue(thread.isClosed)
        thread.runNext()
        thread.runNext()
        verify(exactly = 1) { detector.close() }
        verify(exactly = 1) { detector.detect(any(), any(), any()) }
    }
}
