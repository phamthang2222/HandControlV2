package com.phamthang.base.presentation.effect

import com.phamthang.base.domain.catalog.Download
import com.phamthang.base.domain.catalog.Feature
import com.phamthang.base.domain.catalog.FakeEffectCatalog
import com.phamthang.base.domain.catalog.catalogEffect
import com.phamthang.base.domain.catalog.controlEffects
import com.phamthang.base.presentation.feature.DownloadState
import com.phamthang.base.presentation.feature.ListUiState
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class EffectListVMTest {

    private val effects = listOf(catalogEffect("fire"), catalogEffect("ice"))
    private val fire = effects.controlEffects().first()
    private val ice = effects.controlEffects().last()

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `lists what this app can move`() {
        val others = listOf(catalogEffect("not_in_this_app"), catalogEffect("fire", Feature.HAND_TRACKING))
        val viewModel = EffectListVM(FakeEffectCatalog(others + effects))
        assertEquals(ListUiState.Ready(listOf(fire, ice)), viewModel.uiState.value.list)
    }

    @Test
    fun `offline, shows the last list or offers to try again`() {
        val saved = FakeEffectCatalog(effects, saved = effects).apply { isOnline = false }
        assertEquals(ListUiState.Ready(listOf(fire, ice)), EffectListVM(saved).uiState.value.list)

        val nothing = FakeEffectCatalog(effects).apply { isOnline = false }
        val viewModel = EffectListVM(nothing)
        assertEquals(ListUiState.Failed, viewModel.uiState.value.list)
        nothing.isOnline = true
        viewModel.load()
        assertEquals(ListUiState.Ready(listOf(fire, ice)), viewModel.uiState.value.list)
    }

    @Test
    fun `follows the effect that was clicked last`() {
        val catalog = FakeEffectCatalog(effects)
        val viewModel = EffectListVM(catalog)
        viewModel.onEffectClick(fire)
        catalog.send(fire.details, Download.Running(40))
        assertEquals(DownloadState.Running(fire.details, 40), viewModel.uiState.value.download)
        viewModel.onEffectClick(ice)
        catalog.finish(fire.details)
        assertEquals(DownloadState.Idle, viewModel.uiState.value.download)
        catalog.send(ice.details, Download.Failed(IOException()))
        assertEquals(DownloadState.Failed(ice.details), viewModel.uiState.value.download)
        viewModel.onDownloadShown()
        assertEquals(DownloadState.Idle, viewModel.uiState.value.download)
    }
}
