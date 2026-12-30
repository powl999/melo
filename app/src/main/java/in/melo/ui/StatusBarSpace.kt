/*
 * Copyright (C) 2026 Melo Project
 *
 * Licensed under the GNU General Public License, version 3 or later.
 * You may obtain a copy of the License at
 *
 *      https://www.gnu.org/licenses/gpl-3.0.html
 */
package `in`.melo.ui

import android.view.View
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsAnimationCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Keeps the status bar's space in every layout under [this] while the bar is hidden (or sliding
 * away), so hiding it moves nothing: no header slides under the camera and no page behind the
 * player shifts. While the bar shows, the insets pass through as they are.
 */
internal fun View.keepStatusBarSpace() {
    ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets -> insets.withStatusBarSpace() }
    ViewCompat.setWindowInsetsAnimationCallback(
        this,
        object : WindowInsetsAnimationCompat.Callback(DISPATCH_MODE_CONTINUE_ON_SUBTREE) {
            override fun onProgress(insets: WindowInsetsCompat, running: MutableList<WindowInsetsAnimationCompat>) =
                insets.withStatusBarSpace()
        },
    )
}

private fun WindowInsetsCompat.withStatusBarSpace(): WindowInsetsCompat {
    val type = WindowInsetsCompat.Type.statusBars()
    val full = getInsetsIgnoringVisibility(type)
    if (getInsets(type) == full) return this
    return WindowInsetsCompat.Builder(this).setInsets(type, full).setVisible(type, true).build()
}

/** Hides the phone's status icons while [on]. A swipe down from the top shows them for a moment. */
@Composable
internal fun HideStatusBar(on: () -> Boolean) {
    val view = LocalView.current
    val window = LocalActivity.current?.window ?: return
    val hidden by remember { derivedStateOf(on) }
    if (hidden) DisposableEffect(window) {
        val bars = WindowCompat.getInsetsController(window, view)
        val before = bars.systemBarsBehavior
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.statusBars())
        onDispose {
            bars.show(WindowInsetsCompat.Type.statusBars())
            bars.systemBarsBehavior = before
        }
    }
}
