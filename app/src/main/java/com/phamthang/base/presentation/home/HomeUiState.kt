package com.phamthang.base.presentation.home

import androidx.annotation.IdRes
import com.phamthang.base.R

data class HomeUiState(
    @IdRes val selectedDestinationId: Int = R.id.homeFragment,
    /** False while a tab needs the place of the bottom bar. */
    val isNavigationVisible: Boolean = true
)
