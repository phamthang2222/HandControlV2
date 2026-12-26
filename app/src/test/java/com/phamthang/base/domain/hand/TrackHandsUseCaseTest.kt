package com.phamthang.base.domain.hand

import app.cash.turbine.test
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.runs
import io.mockk.verify
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class TrackHandsUseCaseTest {

    private val detector = mockk<HandDetector>()
    private val tracker = mockk<HandsTracker>()
    private var nowMillis = 1_234L
    private val clock = MonotonicClock { nowMillis }
    private val loggedInfos = mutableListOf<String>()
    private val loggedErrors = mutableListOf<Triple<String, String, Throwable>>()
    private val logger = object : DiagnosticLogger {
        override fun info(tag: String, message: String) {
            loggedInfos += message
        }

        override fun error(tag: String, message: String, cause: Throwable) {
            loggedErrors += Triple(tag, message, cause)
        }
    }

    private fun frame() = CameraFrame(
        data = ByteArray(4 * 4 * 3 / 2),
        width = 4,
        height = 4,
        rotation = 0,
        isMirrored = false
    )

    private fun useCase() = TrackHandsUseCase(detector, tracker, HandFrameTracker(), clock, logger)

    @Test
    fun `onFrame detects with clock time, tracks poses, and emits updated hands`() = runTest {
        val observations = listOf(HandObservation(List(HandPoint.COUNT) { Vec3(0.5f, 0.5f, 0f) }))
        val expectedPoses: List<HandPose?> = listOf(mockk<HandPose>(), null)
        val viewAspect = 0.75f
        every { detector.detect(any(), nowMillis) } returns Result.success(observations)
        every { tracker.update(observations, 1f, viewAspect, nowMillis) } returns expectedPoses

        val useCase = useCase()
        useCase.hands.test {
            assertEquals(emptyList<HandPose?>(), awaitItem())

            useCase.onFrame(frame(), viewAspect)
            assertEquals(expectedPoses, awaitItem())
        }

        verify(exactly = 1) {
            detector.detect(match { it.width == 4 && it.height == 4 }, nowMillis)
        }
        verify(exactly = 1) {
            tracker.update(observations, 1f, viewAspect, nowMillis)
        }
        assertEquals(0, loggedErrors.size)
    }

    @Test
    fun `starts the detector afresh some time after it failed`() {
        val cause = IllegalStateException("model error")
        val poses: List<HandPose?> = listOf(mockk<HandPose>(), null)
        every { detector.detect(any(), any()) } returns Result.failure(cause)
        every { detector.close() } just runs
        every { tracker.update(any(), any(), any(), any()) } returns poses

        val useCase = useCase()
        useCase.onFrame(frame(), viewAspect = 0.5f)
        assertSame(cause, loggedErrors.single().third)
        verify(exactly = 1) { detector.close() }

        every { detector.detect(any(), any()) } returns Result.success(emptyList())
        nowMillis += 1_000L
        useCase.onFrame(frame(), viewAspect = 0.5f)
        assertEquals(emptyList<HandPose?>(), useCase.hands.value)

        nowMillis += 1_000L
        useCase.onFrame(frame(), viewAspect = 0.5f)
        assertEquals(poses, useCase.hands.value)
        verify(exactly = 2) { detector.detect(any(), any()) }
    }

    @Test
    fun `finds the frame between two hands and drops it when detection fails`() {
        fun hand(x: Float) = HandObservation(List(HandPoint.COUNT) { Vec3(x, it * 0.02f, 0f) })
        every { detector.detect(any(), any()) } returns Result.success(listOf(hand(0.2f), hand(0.8f)))
        every { detector.close() } just runs
        every { tracker.update(any(), any(), any(), any()) } returns emptyList()

        val useCase = useCase()
        useCase.onFrame(frame(), viewAspect = 1f)
        assertEquals(0.8f, checkNotNull(useCase.handFrame.value).second.index.x, 1e-4f)

        every { detector.detect(any(), any()) } returns Result.failure(IllegalStateException())
        useCase.onFrame(frame(), viewAspect = 1f)
        assertEquals(null, useCase.handFrame.value)
    }

    @Test
    fun `reports a frame that it cannot read`() {
        every { detector.close() } just runs
        useCase().onFrame(CameraFrame(ByteArray(3), 4, 4, 0, false), viewAspect = 1f)
        assertEquals(1, loggedErrors.size)
    }

    @Test
    fun `sums up now and then how fast it is`() {
        every { detector.detect(any(), any()) } answers {
            nowMillis += 250
            Result.success(emptyList())
        }
        every { tracker.update(any(), any(), any(), any()) } returns emptyList()
        val useCase = useCase()
        repeat(20) { useCase.onFrame(frame(), viewAspect = 1f) }
        assertEquals(
            listOf("4x4 turned 0, 4 frames/s, convert 0 ms, detect 250 ms, hand in 0 of 20 frames"),
            loggedInfos
        )
    }

    @Test
    fun `close closes detector and prevents subsequent onFrame calls`() = runTest {
        every { detector.close() } just runs

        val useCase = useCase()
        useCase.hands.test {
            assertEquals(emptyList<HandPose?>(), awaitItem())

            useCase.close()
            useCase.onFrame(frame(), viewAspect = 1f)
            expectNoEvents()
        }

        verify(exactly = 1) { detector.close() }
        verify(exactly = 0) { detector.detect(any(), any()) }
        verify(exactly = 0) { tracker.update(any(), any(), any(), any()) }
    }
}
