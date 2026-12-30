package com.phamthang.base.presentation.character

import com.phamthang.base.domain.character.CharacterLibrary
import com.phamthang.base.domain.character.CharacterRepository
import com.phamthang.base.domain.character.FingerCharacter
import com.phamthang.base.domain.character.FingerSlot
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddCharacterVMTest {

    private val santa = FingerCharacter("santa", "Christmas", "santa.webp", "santa.gif", 0xFF0000)
    private val rabbit = FingerCharacter("rabbit", "Animals", "rabbit.webp", "rabbit.gif", 0x00FF00)
    private val fingers = FingerSlot.all
    private val repository = mockk<CharacterRepository> {
        every { library } returns MutableStateFlow(CharacterLibrary(listOf(santa, rabbit), emptyList()))
        coEvery { loadAnimation(any()) } returns Result.success(File("character.gif"))
    }

    private val state get() = viewModel.uiState.value
    private lateinit var viewModel: AddCharacterVM

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = AddCharacterVM(repository)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `shows the characters of the chosen category`() {
        assertEquals(listOf(santa, rabbit), state.shownCharacters)
        viewModel.onCategoryClick("Animals")
        assertEquals(listOf(rabbit), state.shownCharacters)
    }

    @Test
    fun `puts characters on one finger after the other`() {
        assertFalse(state.canContinue)
        viewModel.onCharacterClick(santa)
        viewModel.onCharacterClick(rabbit)
        assertEquals(mapOf(fingers[0] to santa, fingers[1] to rabbit), state.placed)
        assertTrue(state.canContinue)
    }

    @Test
    fun `goes on with the next empty finger`() {
        viewModel.onCharacterClick(santa)
        viewModel.onFingerClick(fingers.last())
        viewModel.onCharacterClick(rabbit)
        assertEquals(fingers[1], state.target)
    }

    @Test
    fun `takes a character off and puts another one there`() {
        repeat(fingers.size) { viewModel.onCharacterClick(santa) }
        assertNull(state.target)
        viewModel.onFingerClick(fingers[3])
        assertNull(state.placed[fingers[3]])
        viewModel.onCharacterClick(rabbit)
        assertEquals(rabbit, state.placed[fingers[3]])
        assertNull(state.target)
    }

    @Test
    fun `gets a character as soon as it is chosen`() {
        coVerify(exactly = 0) { repository.loadAnimation(any()) }
        viewModel.onCharacterClick(rabbit)
        coVerify(exactly = 1) { repository.loadAnimation(rabbit) }
    }
}
