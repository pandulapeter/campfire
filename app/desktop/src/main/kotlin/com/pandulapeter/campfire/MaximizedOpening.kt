/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.awt.ComposeWindow
import java.awt.Frame

/**
 * [zoomBeforeShown] for the [window] of the `SwingWindow` called right before this: that one's own effects, which run first,
 * create the window and give it its bounds and placement, and only post the event that shows it.
 */
@Composable
internal fun ZoomBeforeShownEffect(window: () -> ComposeWindow?) {
    DisposableEffect(Unit) {
        window()?.zoomBeforeShown()
        onDispose { }
    }
}

/**
 * Gives a window about to open maximized its whole size before it is first shown, on macOS: the JDK shows such a window at
 * its own bounds and only then has the system zoom it, a third of a second's animation that falls into the app's first
 * composition, so that the launch screen's mark is stretched and left off the center until the next frame is drawn. A
 * window zoomed while it is hidden is not animated, and the JDK leaves one already zoomed alone.
 *
 * Called once the window has its own bounds, which are what the system takes it back to when it is no longer maximized.
 * There is no API for it; where it fails, the window opens with the animation.
 */
private fun ComposeWindow.zoomBeforeShown() {
    if (!isMacOs || isVisible || extendedState and Frame.MAXIMIZED_BOTH != Frame.MAXIMIZED_BOTH) return
    try {
        // There is no native window before this, which showing the window would only do itself.
        addNotify()
        val nativeWindow = Class.forName("sun.lwawt.macosx.CWrapper\$NSWindow")
        fun call(name: String) = nativeWindow.getDeclaredMethod(name, Long::class.javaPrimitiveType)
            .apply { isAccessible = true }
            .invoke(null, windowHandle)
        // Zooming is a toggle, and a window whose own bounds fill the screen counts as zoomed already: it would be made smaller.
        if (call("isZoomed") == false) call("zoom")
    } catch (exception: Exception) {
        println("The window could not be maximized before it was shown: $exception")
    }
}
