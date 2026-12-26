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
    private val loggedErrors = mutableListOf<Triple<String, String, Throwable>>()
    private val logger = DiagnosticLogger { tag, message, cause ->
        loggedErrors += Triple(tag, message, cause)
    }

    private fun frame() = CameraFrame(
        data = ByteArray(4 * 4 * 3 / 2),
        width = 4,
        height = 4,
        rotation = 0,
        isMirrored = false
    )

    private fun useCase() = TrackHandsUseCase(detector, tracker, clock, logger)

    @Test
    fun `onFrame detects with clock time, tracks poses, and emits updated hands`() = runTest {
        val observations = listOf(mockk<HandObservation>())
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
    fun `onFrame logs detector failure, tracks empty observations, and latches failure`() = runTest {
        val cause = IllegalStateException("model error")
        val fallbackPoses: List<HandPose?> = listOf(null, null)
        val viewAspect = 0.5f
        every { detector.detect(any(), nowMillis) } returns Result.failure(cause)
        every { tracker.update(emptyList(), 1f, viewAspect, nowMillis) } returns fallbackPoses

        val useCase = useCase()
        useCase.hands.test {
            assertEquals(emptyList<HandPose?>(), awaitItem())

            useCase.onFrame(frame(), viewAspect)
            assertEquals(fallbackPoses, awaitItem())

            nowMillis = 2_000L
            useCase.onFrame(frame(), viewAspect)
            expectNoEvents()
        }

        assertEquals(1, loggedErrors.size)
        assertSame(cause, loggedErrors.single().third)
        verify(exactly = 1) { detector.detect(any(), any()) }
        verify(exactly = 1) { tracker.update(emptyList(), 1f, viewAspect, 1_234L) }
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
