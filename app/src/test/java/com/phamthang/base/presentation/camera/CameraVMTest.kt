package com.phamthang.base.presentation.camera

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.effect.EffectRepository
import com.phamthang.base.domain.hand.TrackHandsUseCase
import com.phamthang.base.domain.video.VideoStore
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class CameraVMTest {

    private val videoStore = mockk<VideoStore>()
    private val repository = mockk<EffectRepository>()
    private val handTracking = mockk<TrackHandsUseCase>(relaxed = true)

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
        coEvery { repository.loadChosen() } returns Result.success(null)
        coEvery { repository.saveChosen(any()) } returns Result.success(Unit)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(asked: Effect? = null) = CameraVM(
        SavedStateHandle(asked?.let { mapOf(CameraVM.KEY_EFFECT to it.name) }.orEmpty()),
        videoStore,
        repository,
        handTracking
    )

    @Test
    fun `starts with the effect that was asked for`() = runTest {
        coEvery { repository.loadChosen() } returns Result.success(Effect.STARS)
        val viewModel = viewModel(asked = Effect.WATER)
        testScheduler.advanceUntilIdle()
        assertEquals(Effect.WATER, viewModel.uiState.value.chosenEffect)
        coVerify { repository.saveChosen(Effect.WATER) }
    }

    @Test
    fun `keeps the mode while recording`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitItem()
            viewModel.onRecordingStarted()
            awaitItem()
            viewModel.onModeClick(CaptureMode.PHOTO)
            viewModel.onRecordingFinished()
            assertEquals(CaptureMode.VIDEO, awaitItem().capture.mode)
            viewModel.onModeClick(CaptureMode.PHOTO)
            assertEquals(CaptureMode.PHOTO, awaitItem().capture.mode)
        }
    }

    @Test
    fun `hands out a new capture once`() {
        val viewModel = viewModel()
        viewModel.onCaptured(File("effect.mp4"))
        assertEquals(File("effect.mp4"), viewModel.takeNewCapture())
        assertNull(viewModel.takeNewCapture())
    }

    @Test
    fun `restores the effect that was chosen last`() = runTest {
        coEvery { repository.loadChosen() } returns Result.success(Effect.STARS)
        viewModel().uiState.test {
            assertEquals(Effect.entries.first(), awaitItem().chosenEffect)
            assertEquals(Effect.STARS, awaitItem().chosenEffect)
        }
    }

    @Test
    fun `chooses and saves an effect`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            awaitItem()
            viewModel.onEffectClick(Effect.ENERGY)
            assertEquals(Effect.ENERGY, awaitItem().chosenEffect)
            testScheduler.advanceUntilIdle()
            coVerify { repository.saveChosen(Effect.ENERGY) }
        }
    }

    @Test
    fun `counts the seconds of a recording`() = runTest {
        val viewModel = viewModel()
        viewModel.uiState.test {
            assertEquals(RecordingState.Idle, awaitItem().capture.recording)
            viewModel.onRecordingStarted()
            assertEquals(RecordingState.Recording(0), awaitItem().capture.recording)
            assertEquals(RecordingState.Recording(1), awaitItem().capture.recording)
            viewModel.onRecordingStopping()
            assertEquals(RecordingState.Saving, awaitItem().capture.recording)
            viewModel.onRecordingFinished()
            assertEquals(RecordingState.Idle, awaitItem().capture.recording)
        }
    }
}
