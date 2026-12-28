package com.phamthang.base.presentation.camera

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.phamthang.base.domain.catalog.Download
import com.phamthang.base.domain.catalog.FakeEffectCatalog
import com.phamthang.base.domain.catalog.catalogEffect
import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.effect.EffectRepository
import com.phamthang.base.domain.hand.TrackHandsUseCase
import com.phamthang.base.domain.video.VideoStore
import com.phamthang.base.presentation.feature.DownloadState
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
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class CameraVMTest {

    private val videoStore = mockk<VideoStore>()
    private val repository = mockk<EffectRepository>()
    private val effects = listOf("lightning", "energy", "stars", "water").map { catalogEffect(it) }
    private val catalog = FakeEffectCatalog(effects, saved = effects)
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
        catalog,
        handTracking
    )

    private fun details(effect: Effect) = effects.first { it.code == effect.name.lowercase() }

    private fun CameraVM.shown(): Effect? = uiState.value.shown?.effect?.motion

    private fun CameraVM.click(effect: Effect) = onEffectClick(uiState.value.effects.first { it.motion == effect })

    @Test
    fun `starts with the effect that was asked for`() = runTest {
        coEvery { repository.loadChosen() } returns Result.success(Effect.STARS)
        val viewModel = viewModel(asked = Effect.WATER)
        testScheduler.advanceUntilIdle()
        assertNull(viewModel.shown())
        catalog.finish(details(Effect.WATER))
        testScheduler.advanceUntilIdle()
        assertEquals(Effect.WATER, viewModel.shown())
        assertEquals(File("water"), viewModel.uiState.value.shown?.model)
        coVerify { repository.saveChosen(Effect.WATER) }
    }

    @Test
    fun `keeps the mode while recording`() = runTest {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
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
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        catalog.finish(details(Effect.STARS))
        testScheduler.advanceUntilIdle()
        assertEquals(Effect.STARS, viewModel.shown())
    }

    @Test
    fun `keeps the last effect until the next one is downloaded, and saves it then`() = runTest {
        val viewModel = viewModel(asked = Effect.WATER)
        testScheduler.advanceUntilIdle()
        catalog.finish(details(Effect.WATER))
        testScheduler.advanceUntilIdle()

        viewModel.click(Effect.ENERGY)
        testScheduler.advanceUntilIdle()
        catalog.send(details(Effect.ENERGY), Download.Running(30))
        testScheduler.advanceUntilIdle()
        assertEquals(Effect.WATER, viewModel.shown())
        assertEquals(DownloadState.Running(details(Effect.ENERGY), 30), viewModel.uiState.value.download)
        coVerify(exactly = 0) { repository.saveChosen(Effect.ENERGY) }

        catalog.finish(details(Effect.ENERGY))
        testScheduler.advanceUntilIdle()
        assertEquals(Effect.ENERGY, viewModel.shown())
        assertEquals(DownloadState.Idle, viewModel.uiState.value.download)
        coVerify { repository.saveChosen(Effect.ENERGY) }
    }

    @Test
    fun `keeps the last effect when the next one cannot be downloaded`() = runTest {
        val viewModel = viewModel(asked = Effect.WATER)
        testScheduler.advanceUntilIdle()
        catalog.finish(details(Effect.WATER))
        testScheduler.advanceUntilIdle()
        viewModel.click(Effect.STARS)
        testScheduler.advanceUntilIdle()
        catalog.send(details(Effect.STARS), Download.Failed(IOException()))
        testScheduler.advanceUntilIdle()
        assertEquals(Effect.WATER, viewModel.shown())
        assertEquals(DownloadState.Failed(details(Effect.STARS)), viewModel.uiState.value.download)
    }

    @Test
    fun `counts the seconds of a recording`() = runTest {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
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
