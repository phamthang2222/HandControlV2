package com.phamthang.base.presentation.camera

import androidx.lifecycle.SavedStateHandle
import com.phamthang.base.domain.character.CharacterLibrary
import com.phamthang.base.domain.character.CharacterRepository
import com.phamthang.base.domain.character.Finger
import com.phamthang.base.domain.character.FingerCharacter
import com.phamthang.base.domain.character.FingerSlot
import com.phamthang.base.domain.character.Hand
import com.phamthang.base.domain.hand.TrackFingersUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CharacterCameraVMTest {

    private val whale = FingerCharacter("whale", "Cartoon", "whale.webp", "whale.gif", 0x5190FF)
    private val tiger = FingerCharacter("tiger", "Cartoon", "tiger.webp", "tiger.gif", 0xFF802D)
    private val lion = FingerCharacter("lion", "Cartoon", "lion.webp", "lion.gif", 0xFF692E)
    private val leftThumb = FingerSlot(Hand.LEFT, Finger.THUMB)
    private val rightThumb = FingerSlot(Hand.RIGHT, Finger.THUMB)
    private val rightIndex = FingerSlot(Hand.RIGHT, Finger.INDEX)
    private val repository = mockk<CharacterRepository> {
        every { library } returns MutableStateFlow(CharacterLibrary(listOf(whale, tiger, lion), emptyList()))
        coEvery { loadAnimation(any()) } answers { Result.success(File(firstArg<FingerCharacter>().animation)) }
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = CharacterCameraVM(
        SavedStateHandle(
            mapOf(
                CharacterCameraVM.KEY_CAST to
                    CharacterCameraVM.idsOf(mapOf(leftThumb to whale, rightThumb to whale, rightIndex to tiger))
            )
        ),
        mockk(),
        mockk(),
        repository,
        mockk<TrackFingersUseCase>(relaxed = true)
    )

    private fun CharacterCameraVM.cast() = uiState.value.cast.mapValues { it.value.character }

    @Test
    fun `puts the chosen characters on their fingers`() {
        val viewModel = viewModel()
        assertEquals(mapOf(leftThumb to whale, rightThumb to whale, rightIndex to tiger), viewModel.cast())
        assertEquals(File("tiger.gif"), viewModel.uiState.value.cast[rightIndex]?.animation)
        coVerify(exactly = 1) { repository.loadAnimation(whale) }
        coVerify(exactly = 0) { repository.loadAnimation(lion) }
    }

    @Test
    fun `shows each character as soon as it is there`() {
        val slow = CompletableDeferred<Result<File>>()
        coEvery { repository.loadAnimation(whale) } coAnswers { slow.await() }
        val viewModel = viewModel()
        assertEquals(mapOf(rightIndex to tiger), viewModel.cast())
        slow.complete(Result.success(File("whale.gif")))
        assertEquals(3, viewModel.cast().size)
    }

    @Test
    fun `tells of a failure and can try again`() {
        coEvery { repository.loadAnimation(whale) } returns Result.failure(IOException())
        val viewModel = viewModel()
        assertTrue(viewModel.uiState.value.hasFailed)
        viewModel.onFailureShown()
        assertFalse(viewModel.uiState.value.hasFailed)
        coEvery { repository.loadAnimation(whale) } returns Result.success(File("whale.gif"))
        viewModel.loadCast()
        assertEquals(3, viewModel.cast().size)
        assertFalse(viewModel.uiState.value.hasFailed)
    }

    @Test
    fun `asks for the list when it is not there yet`() {
        val library = MutableStateFlow<CharacterLibrary?>(null)
        every { repository.library } returns library
        coEvery { repository.refresh() } returns Result.failure(IOException())
        val viewModel = viewModel()
        assertTrue(viewModel.uiState.value.hasFailed)
        coEvery { repository.refresh() } answers {
            library.value = CharacterLibrary(listOf(whale, tiger, lion), emptyList())
            Result.success(Unit)
        }
        viewModel.loadCast()
        assertEquals(3, viewModel.cast().size)
    }
}
