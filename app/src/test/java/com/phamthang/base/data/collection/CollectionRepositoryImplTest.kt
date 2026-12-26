package com.phamthang.base.data.collection

import android.content.Context
import com.phamthang.base.domain.collection.MediaKind
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CollectionRepositoryImplTest {

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var collection: File
    private lateinit var repository: CollectionRepositoryImpl

    @Before
    fun setUp() {
        collection = folder.newFolder("collection")
        val context = mockk<Context> { every { getExternalFilesDir(any()) } returns collection }
        repository = CollectionRepositoryImpl(context)
    }

    private fun file(name: String, modified: Long, text: String = name) =
        File(collection, name).apply {
            writeText(text)
            setLastModified(modified)
        }

    @Test
    fun `lists the files of one kind, newest first`() = runTest {
        val old = file("old.mp4", modified = 1_000)
        val new = file("new.mp4", modified = 2_000)
        file("photo.jpg", modified = 3_000)
        file("broken.mp4", modified = 4_000, text = "")
        assertEquals(listOf(new, old), repository.loadFiles(MediaKind.VIDEO).getOrThrow())
    }

    @Test
    fun `moves a capture into the collection`() = runTest {
        val capture = folder.newFile("effect_1.jpg").apply { writeText("photo") }
        val saved = repository.save(capture).getOrThrow()
        assertEquals("photo", saved.readText())
        assertFalse(capture.exists())
        assertEquals(listOf(saved), repository.loadFiles(MediaKind.PHOTO).getOrThrow())
    }

    @Test
    fun `deletes files, also when one is already gone`() = runTest {
        val photo = file("photo.jpg", modified = 1_000)
        val gone = File(collection, "gone.jpg")
        assertTrue(repository.delete(listOf(photo, gone)).isSuccess)
        assertFalse(photo.exists())
    }
}
