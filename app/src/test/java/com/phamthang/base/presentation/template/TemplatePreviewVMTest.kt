package com.phamthang.base.presentation.template

import androidx.lifecycle.SavedStateHandle
import com.phamthang.base.domain.catalog.Download
import com.phamthang.base.domain.catalog.FakeEffectCatalog
import com.phamthang.base.domain.catalog.Feature
import com.phamthang.base.domain.catalog.catalogEffect
import com.phamthang.base.domain.template.TemplateKind
import com.phamthang.base.presentation.feature.DownloadState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TemplatePreviewVMTest {

    private val galaxy = catalogEffect("galaxy", Feature.REVERSE_EFFECTS)
    private val meadow = catalogEffect("meadow", Feature.REVERSE_EFFECTS)
    private val catalog = FakeEffectCatalog(listOf(galaxy, meadow, catalogEffect("galaxy", Feature.HAND_TRACKING)))

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(code: String) = TemplatePreviewVM(
        SavedStateHandle(
            mapOf(
                TemplatePreviewVM.KEY_KIND to TemplateKind.REVERSE_EFFECTS.name,
                TemplatePreviewVM.KEY_TEMPLATE to code
            )
        ),
        catalog
    )

    @Test
    fun `starts with the template that was opened`() {
        val viewModel = viewModel(meadow.code)
        assertEquals(meadow, viewModel.uiState.value.chosen)
        viewModel.onTemplateClick(galaxy)
        assertEquals(galaxy, viewModel.uiState.value.chosen)
    }

    @Test
    fun `starts with the first template when the opened one is gone`() {
        assertEquals(galaxy, viewModel("gone").uiState.value.chosen)
    }

    @Test
    fun `tells when the templates could not be loaded`() {
        catalog.isOnline = false
        assertTrue(viewModel(galaxy.code).uiState.value.hasFailed)
    }

    @Test
    fun `gets the chosen template ready, unless another one is chosen meanwhile`() {
        val viewModel = viewModel(meadow.code)
        assertEquals(listOf(galaxy, meadow), viewModel.uiState.value.templates)
        viewModel.onTryClick()
        catalog.send(meadow, Download.Running(10))
        assertEquals(DownloadState.Running(meadow, 10), viewModel.uiState.value.download)
        viewModel.onTemplateClick(galaxy)
        assertEquals(DownloadState.Idle, viewModel.uiState.value.download)
        viewModel.onTryClick()
        catalog.finish(galaxy)
        assertEquals(galaxy, (viewModel.uiState.value.download as DownloadState.Ready).effect)
    }
}
