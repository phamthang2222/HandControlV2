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
        BackgroundHandDetection(detector, FakeThread(), clock, report), tracker, HandsFollower(), clock
    )

    private val frame = CameraFrame(ByteArray(4 * 4 * 3 / 2), width = 4, height = 4, rotation = 0, isMirrored = false)

    private val pose = HandPose(
        HandGesture.OPEN_PALM, ViewPoint(0.5f, 0.5f), ViewPoint(0.45f, 0.3f), ViewPoint(0.5f, 0.3f),
        ViewPoint(0.45f, 0.45f), size = 0.2f, up = Vec3(0f, 1f, 0f), normal = Vec3(0f, 0f, 1f)
    )

    @Test
    fun `shows the detected hands with the next frame`() {
        val observations = listOf(handAt(0.5f))
        every { detector.detect(any(), any(), HandSearch.GESTURES) } returns Result.success(observations)
        every { tracker.update(observations, 1f, 0.75f, 1_234) } returns listOf(pose, null)
        useCase.onFrame(frame, viewAspect = 0.75f)
        useCase.onFrame(frame, viewAspect = 0.75f)
        assertEquals(listOf(HandGesture.OPEN_PALM, null), useCase.hands.value.map { it?.gesture })
    }

    @Test
    fun `drops the hands when the detection fails`() {
        every { detector.close() } just runs
        every { detector.detect(any(), any(), any()) } returns Result.success(emptyList())
        every { tracker.update(any(), any(), any(), any()) } returns listOf(pose, null)
        useCase.onFrame(frame, viewAspect = 1f)
        every { detector.detect(any(), any(), any()) } returns Result.failure(IllegalStateException())
        repeat(2) { useCase.onFrame(frame, viewAspect = 1f) }
        assertEquals(emptyList<HandPose>(), useCase.hands.value.filterNotNull())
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
