package com.phamthang.base.core.extension

import android.os.Build
import android.view.Window
import android.view.WindowManager
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.phamthang.base.R

fun Window.hideNavigation() {
    if (setFullScreen()) return
    decorView.viewTreeObserver.addOnGlobalLayoutListener {
        // Setting flags or hiding what is hidden would ask for another layout, which leads here again:
        // the window would be laid out in every frame for as long as it is open.
        val insets = ViewCompat.getRootWindowInsets(decorView) ?: return@addOnGlobalLayoutListener
        if (insets.isVisible(WindowInsetsCompat.Type.navigationBars())) setFullScreen()
    }
}

private fun Window.setFullScreen(): Boolean {
    val windowInsetsController: WindowInsetsControllerCompat? =
        if (Build.VERSION.SDK_INT >= 30) {
            ViewCompat.getWindowInsetsController(decorView)
        } else {
            WindowInsetsControllerCompat(this, decorView)
        }

    if (windowInsetsController == null) {
        return true
    }
    setFlags(
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
    )
    windowInsetsController.systemBarsBehavior =
        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

    windowInsetsController.hide(WindowInsetsCompat.Type.navigationBars())
    windowInsetsController.hide(WindowInsetsCompat.Type.systemGestures())
    return false
}

fun Window.setStatusBarColorRes() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
        statusBarColor = ContextCompat.getColor(context, R.color.bg_activity)
    }
}
