package com.phamthang.base.domain.hand

import kotlin.math.cos
import kotlin.math.sin

/** Runs tasks at once, or when asked to if [isManual]. */
class FakeThread(private val isManual: Boolean = false) : BackgroundThread {
    private val tasks = ArrayDeque<() -> Unit>()
    var isClosed = false
        private set

    override fun run(task: () -> Unit) {
        if (isManual) tasks.addLast(task) else task()
    }

    fun runNext() = tasks.removeFirst()()

    override fun close() {
        isClosed = true
    }
}

class FakeLogger : DiagnosticLogger {
    val infos = mutableListOf<String>()
    val errors = mutableListOf<Throwable>()

    override fun info(tag: String, message: String) {
        infos += message
    }

    override fun error(tag: String, message: String, cause: Throwable) {
        errors += cause
    }
}

/** A camera picture without repetition, moved by some pixels of the sensor. */
fun pictureFrame(
    movedX: Float = 0f,
    movedY: Float = 0f,
    rotation: Int = 0,
    isMirrored: Boolean = false,
    brighter: Int = 0
): CameraFrame {
    val width = 640
    val height = 360
    val data = ByteArray(width * height * 3 / 2) { 128.toByte() }
    for (y in 0 until height) {
        for (x in 0 until width) {
            val u = x - movedX
            val v = y - movedY
            val value = 120 + 35 * sin(u * 0.11f + 2 * sin(v * 0.043f)) + 35 * cos(v * 0.13f + 2 * cos(u * 0.031f)) +
                20 * sin((u + v) * 0.021f)
            data[y * width + x] = (value.toInt() + brighter).toByte()
        }
    }
    return CameraFrame(data, width, height, rotation, isMirrored)
}

/** A hand whose wrist is at [x], with the thumb and index finger spread to the right. */
fun handAt(x: Float, y: Float = 0.6f, moved: ViewPoint = ViewPoint(0f, 0f)) = HandObservation(
    List(HandPoint.COUNT) { index ->
        val point = when (index) {
            HandPoint.INDEX_TIP -> Vec3(x + 0.05f, y - 0.3f, 0f)
            HandPoint.THUMB_TIP -> Vec3(x + 0.1f, y - 0.1f, 0f)
            HandPoint.MIDDLE_BASE -> Vec3(x, y - 0.15f, 0f)
            else -> Vec3(x, y, 0f)
        }
        point + Vec3(moved.x, moved.y, 0f)
    }
)
