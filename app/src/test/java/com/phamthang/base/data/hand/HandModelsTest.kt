package com.phamthang.base.data.hand

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Test

/** Checks how the models are packed. A mistake there only shows on phones with 32 bits. */
class HandModelsTest {

    private class Entry(val name: String, val isCompressed: Boolean, val dataStart: Int)

    /** Reads the entries one after the other, as the zip classes of Java do not tell where the data is. */
    private fun entries(bundle: File): List<Entry> {
        val bytes = ByteBuffer.wrap(bundle.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        return buildList {
            var start = 0
            while (bytes.getInt(start) == LOCAL_HEADER) {
                val nameLength = bytes.getShort(start + 26).toInt()
                val dataStart = start + HEADER_SIZE + nameLength + bytes.getShort(start + 28)
                val name = String(bytes.array(), start + HEADER_SIZE, nameLength)
                add(Entry(name, isCompressed = bytes.getShort(start + 8).toInt() != 0, dataStart))
                start = dataStart + bytes.getInt(start + 18)
            }
        }
    }

    @Test
    fun `phones with 32 bits can load the models`() {
        val bundles = checkNotNull(File("src/main/assets/mediapipe").listFiles { file -> file.extension == "task" })
        assertEquals(2, bundles.size)
        for (bundle in bundles) {
            val entries = entries(bundle)
            assertEquals(
                bundle.name,
                setOf("hand_detector.tflite", "hand_landmarks_detector.tflite"),
                entries.map(Entry::name).toSet()
            )
            for (entry in entries) {
                val name = "${entry.name} in ${bundle.name}"
                assertEquals("$name is compressed", false, entry.isCompressed)
                assertEquals("$name starts at ${entry.dataStart}", 0, entry.dataStart % 4)
            }
        }
    }

    private companion object {
        const val LOCAL_HEADER = 0x04034b50
        const val HEADER_SIZE = 30
    }
}
