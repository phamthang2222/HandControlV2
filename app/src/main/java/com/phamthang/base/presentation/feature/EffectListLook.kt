package com.phamthang.base.presentation.feature

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.view.View
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.google.android.material.snackbar.Snackbar
import com.phamthang.base.R
import com.phamthang.base.core.extension.tap
import com.phamthang.base.databinding.ActivityFeatureListBinding
import com.phamthang.base.domain.catalog.CatalogEffect

/** Shows whether the list is loading or could not be loaded. The list itself is up to the caller. */
fun ActivityFeatureListBinding.showProgress(state: ListUiState<*>, onRetry: () -> Unit) {
    progress.isVisible = state == ListUiState.Loading
    llFailed.isVisible = state == ListUiState.Failed
    btnRetry.tap { onRetry() }
}

/** Shows how much of an effect is downloaded, or nothing if [percent] is null. */
fun TextView.showPercent(percent: Int?) {
    isVisible = percent != null
    if (percent != null) text = context.getString(R.string.percent, percent)
}

/** Tells that an effect could not be downloaded, and offers to try again. */
fun Activity.showDownloadFailed(onRetry: () -> Unit) {
    Snackbar.make(findViewById<View>(android.R.id.content), R.string.download_failed, Snackbar.LENGTH_LONG)
        .setAction(R.string.try_again) { onRetry() }
        .setTextMaxLines(MAX_LINES)
        // The theme has no colors for it, and its own are too dark to read.
        .setTextColor(Color.WHITE)
        .setActionTextColor(ContextCompat.getColor(this, R.color.color_C7F0BF71))
        .show()
}

/** The name of the effect in the language of the app. */
fun CatalogEffect.nameIn(context: Context): String = name(context.resources.configuration.locales[0].language)

private const val MAX_LINES = 3
