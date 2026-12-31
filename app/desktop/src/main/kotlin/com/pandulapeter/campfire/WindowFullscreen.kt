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

import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.window.WindowPlacement

/**
 * The system's full screen of the app's own window, which stays the same window throughout: it holds the view model, the
 * title bar's hooks, and the listeners of its input.
 */
internal interface WindowFullscreen {

    val isFilled: Boolean

    /** Asks the system to fill the screen with the window, or to put it back as it was; [listen] hears once it has. */
    fun fill(isFilled: Boolean)

    /**
     * Tells [onChanged] whether the window fills the screen each time a change is over, whoever asked for it.
     *
     * @return What stops it.
     */
    fun listen(onChanged: (Boolean) -> Unit): () -> Unit
}

/** The window's full screen here, or null where the system or the build has none to give. */
internal fun ComposeWindow.fullscreen(): WindowFullscreen? = when {
    isMacOs -> MacWindowFullscreen(this)
    isLinux -> X11WindowFullscreen.of(this)
    isWindows -> WindowsWindowFullscreen.of(this)
    else -> null
}

/**
 * macOS's own, asked for by the call its green button makes, which puts the window back where it was by itself, zoomed or
 * not. [ComposeWindow.placement] would take the window out of being zoomed along with the full screen, whose bounds it then
 * keeps.
 */
private class MacWindowFullscreen(private val window: ComposeWindow) : WindowFullscreen {

    override val isFilled get() = window.placement == WindowPlacement.Fullscreen

    override fun fill(isFilled: Boolean) {
        if (isFilled != this.isFilled) window.toggleMacFullScreen()
    }

    override fun listen(onChanged: (Boolean) -> Unit) = window.listenForMacFullScreen(onSettled = onChanged) ?: {}
}
