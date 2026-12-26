package com.phamthang.base.presentation.feature

/** A list that is loaded once, when its screen opens. */
sealed interface ListUiState<out T> {
    data object Loading : ListUiState<Nothing>
    data class Ready<T>(val items: List<T>) : ListUiState<T>
    data object Failed : ListUiState<Nothing>
}

fun <T> Result<List<T>>.toListUiState(): ListUiState<T> =
    fold(onSuccess = { ListUiState.Ready(it) }, onFailure = { ListUiState.Failed })
