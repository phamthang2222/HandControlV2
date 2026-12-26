package com.phamthang.base.presentation.home

import app.cash.turbine.test
import com.phamthang.base.R
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class HomeVMTest {

    @Test
    fun `defaults to home destination`() = runTest {
        val viewModel = HomeVM()
        viewModel.uiState.test {
            assertEquals(HomeUiState(selectedDestinationId = R.id.homeFragment), awaitItem())
        }
    }

    @Test
    fun `updates selected destination and skips duplicate emissions`() = runTest {
        val viewModel = HomeVM()
        viewModel.uiState.test {
            assertEquals(R.id.homeFragment, awaitItem().selectedDestinationId)

            viewModel.setNavigation(R.id.settingsFragment)
            assertEquals(HomeUiState(selectedDestinationId = R.id.settingsFragment), awaitItem())

            viewModel.setNavigation(R.id.settingsFragment)
            expectNoEvents()
        }
    }
}
