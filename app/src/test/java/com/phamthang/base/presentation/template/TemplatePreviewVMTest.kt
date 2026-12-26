package com.phamthang.base.presentation.template

import androidx.lifecycle.SavedStateHandle
import com.phamthang.base.domain.template.Template
import com.phamthang.base.domain.template.TemplateKind
import com.phamthang.base.domain.template.TemplateRepository
import io.mockk.coEvery
import io.mockk.mockk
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
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class TemplatePreviewVMTest {

    private val galaxy = Template("galaxy", "Galaxy", "galaxy.png", "galaxy_large.png")
    private val meadow = Template("meadow", "Meadow", "meadow.png", "meadow_large.png")
    private val repository = mockk<TemplateRepository>()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        coEvery { repository.loadTemplates(any()) } returns Result.success(listOf(galaxy, meadow))
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(templateId: String) = TemplatePreviewVM(
        SavedStateHandle(
            mapOf(
                TemplatePreviewVM.KEY_KIND to TemplateKind.REVERSE_EFFECTS.name,
                TemplatePreviewVM.KEY_TEMPLATE to templateId
            )
        ),
        repository
    )

    @Test
    fun `starts with the template that was opened`() {
        val viewModel = viewModel(meadow.id)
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
        coEvery { repository.loadTemplates(any()) } returns Result.failure(IOException())
        assertTrue(viewModel(galaxy.id).uiState.value.hasFailed)
    }
}
