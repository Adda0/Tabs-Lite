package com.gbros.tabslite.utilities

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Hide the system bars (or just the status bar) while [hidden] is true. A swipe from the edge
 * shows them for a moment.
 */
@Composable
fun HideSystemBars(hidden: Boolean, statusOnly: Boolean = false) {
    val view = LocalView.current
    DisposableEffect(view, hidden, statusOnly) {
        val window = view.context.findActivity()?.window
        if (!hidden || window == null) return@DisposableEffect onDispose { }

        val controller = WindowCompat.getInsetsController(window, view)
        val previousBehavior = controller.systemBarsBehavior
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        val bars = if (statusOnly) WindowInsetsCompat.Type.statusBars() else WindowInsetsCompat.Type.systemBars()
        controller.hide(bars)

        onDispose {
            controller.show(bars)
            controller.systemBarsBehavior = previousBehavior
        }
    }
}
