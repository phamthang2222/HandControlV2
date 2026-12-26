package com.phamthang.base.domain.hand

import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Test

class TrackHandsUseCaseTest {

    private val detector = mockk<HandDetector> { every { load(any()) } returns Result.success(Unit) }
    private val tracker = mockk<HandsTracker>()
    private val clock = MonotonicClock { 1_234_000_000 }
    private val logger = FakeLogger()
    private val report = TrackingReport(clock, logger, DeviceName("test"))
    private val useCase = TrackHandsUseCase(
        BackgroundHandDetection(detector, FakeThread(), clock, report), tracker, clock
    )

    private val frame = CameraFrame(ByteArray(4 * 4 * 3 / 2), width = 4, height = 4, rotation = 0, isMirrored = false)

    @Test
    fun `emits the poses of the detected hands`() {
        val observations = listOf(handAt(0.5f))
        val poses: List<HandPose?> = listOf(mockk<HandPose>(), null)
        every { detector.detect(any(), 1_234, HandSearch.GESTURES) } returns Result.success(observations)
        every { tracker.update(observations, 1f, 0.75f, 1_234) } returns poses
        assertEquals(emptyList<HandPose?>(), useCase.hands.value)
        useCase.onFrame(frame, viewAspect = 0.75f)
        assertEquals(poses, useCase.hands.value)
    }

    @Test
    fun `drops the hands when the detection fails`() {
        every { detector.close() } just runs
        every { detector.detect(any(), any(), any()) } returns Result.success(emptyList())
        every { tracker.update(any(), any(), any(), any()) } returns listOf(mockk<HandPose>(), null)
        useCase.onFrame(frame, viewAspect = 1f)
        every { detector.detect(any(), any(), any()) } returns Result.failure(IllegalStateException())
        useCase.onFrame(frame, viewAspect = 1f)
        assertEquals(emptyList<HandPose?>(), useCase.hands.value)
    }

    @Test
    fun `close closes the detector and ignores later frames`() {
        every { detector.close() } just runs
        useCase.close()
        useCase.onFrame(frame, viewAspect = 1f)
        verify(exactly = 1) { detector.close() }
        verify(exactly = 0) { detector.detect(any(), any(), any()) }
    }
}
