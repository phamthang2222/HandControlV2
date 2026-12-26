package com.phamthang.base.data.hand

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Test

/** Checks how the models are packed. A mistake there only shows on phones with 32 bits. */
class HandModelsTest {

    private class Entry(val name: String, val isCompressed: Boolean, val dataStart: Int)

    /** Reads the directory at the end of the file, as the zip classes of Java do not tell where the data is. */
    private fun entries(bundle: File): List<Entry> {
        val bytes = ByteBuffer.wrap(bundle.readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        val end = bytes.limit() - END_SIZE
        assertEquals("${bundle.name} has a comment", END_SIGNATURE, bytes.getInt(end))
        var position = bytes.getInt(end + 16)
        return List(bytes.getShort(end + 10).toInt()) {
            val nameLength = bytes.getShort(position + 28).toInt()
            val header = bytes.getInt(position + 42)
            val entry = Entry(
                name = String(bytes.array(), position + 46, nameLength),
                isCompressed = bytes.getShort(position + 10).toInt() != 0,
                dataStart = header + 30 + bytes.getShort(header + 26) + bytes.getShort(header + 28)
            )
            position += 46 + nameLength + bytes.getShort(position + 30) + bytes.getShort(position + 32)
            entry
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
        const val END_SIGNATURE = 0x06054b50
        const val END_SIZE = 22
    }
}
