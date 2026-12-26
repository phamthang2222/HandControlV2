package com.phamthang.base.presentation.home.collection

import com.phamthang.base.domain.collection.CollectionRepository
import com.phamthang.base.domain.collection.MediaKind
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class CollectionVMTest {

    private val first = File("first.jpg")
    private val second = File("second.jpg")
    private val video = File("video.mp4")
    private val repository = mockk<CollectionRepository> {
        coEvery { loadFiles(MediaKind.PHOTO) } returns Result.success(listOf(first, second))
        coEvery { loadFiles(MediaKind.VIDEO) } returns Result.success(listOf(video))
    }

    private val state get() = viewModel.uiState.value
    private lateinit var viewModel: CollectionVM

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = CollectionVM(repository).apply { refresh() }
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `shows photos first and videos on their tab`() {
        assertEquals(listOf(first, second), state.files)
        viewModel.onKindClick(MediaKind.VIDEO)
        assertEquals(listOf(video), state.files)
    }

    @Test
    fun `selects all files and unselects them again`() {
        viewModel.onSelectClick()
        assertTrue(state.isSelecting)
        viewModel.onSelectClick()
        assertTrue(state.isAllSelected)
        viewModel.onSelectClick()
        assertEquals(emptySet<File>(), state.selected)
        assertTrue(state.isSelecting)
    }

    @Test
    fun `deletes the selected files`() {
        coEvery { repository.delete(any()) } returns Result.success(Unit)
        viewModel.onSelectClick()
        viewModel.onFileToggled(second)
        coEvery { repository.loadFiles(MediaKind.PHOTO) } returns Result.success(listOf(first))
        viewModel.onDeleteConfirmed()
        coVerify { repository.delete(setOf(second)) }
        assertEquals(listOf(first), state.files)
        assertFalse(state.isSelecting)
    }

    @Test
    fun `tells when files could not be deleted`() {
        coEvery { repository.delete(any()) } returns Result.failure(IOException())
        viewModel.onSelectClick()
        viewModel.onFileToggled(first)
        viewModel.onDeleteConfirmed()
        assertTrue(state.hasDeleteFailed)
        viewModel.onDeleteFailureShown()
        assertFalse(state.hasDeleteFailed)
    }
}
