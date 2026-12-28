package com.phamthang.base.domain.hand

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackingReportTest {

    private var nowMillis = 1_000L
    private val logger = FakeLogger()
    private val report = TrackingReport({ nowMillis * 1_000_000 }, logger, DeviceName("test phone"))
    private val frame = CameraFrame(ByteArray(0), 1280, 720, 270, true)

    private fun run(millisPerFrame: Long, modelMillis: Long, hands: Int = 2) {
        repeat((2_000 / millisPerFrame).toInt() + 1) { index ->
            report.onCameraFrame(frame)
            report.onFollowed(nanos = 2_000_000, isShown = true)
            if (index % 4 == 0) {
                report.onDetected(4_000_000, modelMillis * 1_000_000, ageMillis = modelMillis + 5, hands)
                report.onCorrected(0.01f)
            }
            val corner = ViewPoint(0f, 0f)
            val tips = Fingertips(corner, corner)
            report.onDrawn(HandFrame(tips, tips, nowMillis - 20))
            nowMillis += millisPerFrame
        }
    }

    @Test
    fun `sums up every step`() {
        report.onSceneMeasured(6.5f, scale = 0.8f)
        run(millisPerFrame = 40, modelMillis = 90)
        assertEquals(
            listOf(
                "phone: test phone",
                "1 camera: 25.0 fps, longest gap 40.0 ms, 1280x720",
                "2 follow: 2.0 ms, max 2.0 ms",
                "3 detect: 6.5 times/s, model 90.0 ms, max 90.0 ms, image 4.0 ms, result 95.0 ms old",
                "4 hands: both in 13, one in 0 of 13 detections, shown 100% of the time, strayed 1.0%",
                "5 draw: 25.0 fps, scene 6.5 ms at 80% size, corners 20.0 ms behind",
                "=> nothing is slow"
            ),
            logger.infos
        )
    }

    @Test
    fun `names everything that is slow`() {
        report.onSceneMeasured(30f, scale = 0.5f)
        run(millisPerFrame = 100, modelMillis = 250, hands = 1)
        assertEquals(
            "=> the camera is slow, maybe because it is dark, the hand model is slow, only one hand is found, drawing is slow",
            logger.infos.last()
        )
    }

    private fun runWithoutDetection(): List<String> {
        logger.infos.clear()
        repeat(51) {
            report.onCameraFrame(frame)
            nowMillis += 40
        }
        return logger.infos
    }

    @Test
    fun `tells what holds up the first detection`() {
        report.onDetectionStep(DetectionStep.LOADING)
        val loading = runWithoutDetection()
        assertTrue("$loading", "3 detect: none finished, loading the hand model for 2.0 s" in loading)
        assertEquals("=> the hand model is still loading", loading.last())

        report.onDetectionFailed(IllegalStateException("no memory"))
        val failed = runWithoutDetection()
        assertTrue("$failed", failed.any { it.endsWith("last error: java.lang.IllegalStateException: no memory") })
        assertEquals("=> the hand detection fails", failed.last())
    }

    @Test
    fun `leaves out the steps that a screen does not have`() {
        repeat(60) {
            report.onCameraFrame(frame)
            nowMillis += 40
        }
        assertTrue(logger.infos.none { it.startsWith("2") || it.startsWith("5") })
        assertEquals("=> no detection has finished", logger.infos.last())
    }

    @Test
    fun `tells how long an effect takes, and accepts a single hand there`() {
        for (index in 0..70) {
            report.onCameraFrame(frame)
            report.onFollowed(nanos = 2_000_000, isShown = true, needsPair = false)
            report.onDetected(4_000_000, 50_000_000, ageMillis = 60, hands = 1)
            report.onEffectDrawn("INK_BLOOM", nanos = 20_000_000, shapes = 900)
            nowMillis += 33
        }
        assertTrue(logger.infos.any { it.startsWith("6 effect: INK_BLOOM") && it.endsWith("up to 900 lights") })
        assertTrue(logger.infos.any { it == "=> working out the effect is slow" })
    }
}
