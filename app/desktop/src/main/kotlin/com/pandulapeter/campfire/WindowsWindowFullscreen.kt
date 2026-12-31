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
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import javax.swing.Timer

/**
 * A window without its frame over all of its screen, which is what Windows takes for a full screen one, as a browser's is.
 * With its frame it is none, however large: the taskbar stays in front. AWT's own full screen is exclusive, and throws as it
 * is left on a screen unplugged.
 *
 * Windows has no way of its own out of it: with no frame there is nothing to snap or drag the window by, and Win + Down
 * minimizes it, from which it comes back filled.
 */
internal class WindowsWindowFullscreen private constructor(private val window: ComposeWindow) : WindowFullscreen {

    private var onChanged: (Boolean) -> Unit = {}

    /** For a window that had the size of the screen already, which the change does not resize. */
    private val check = Timer(CHECK_MILLIS) { onChanged(isFilled) }.apply { isRepeats = false }

    /**
     * Windows leaves the window as it is when its screen changes its resolution or scaling, moves it to another when that one
     * is unplugged, and tells the window neither in a way AWT passes on.
     */
    private val cover = Timer(COVER_MILLIS) { WindowsHelper.coverScreen(window.windowHandle) }

    override val isFilled get() = WindowsHelper.isScreenFilled(window.windowHandle)

    override fun fill(isFilled: Boolean) {
        WindowsHelper.fillScreen(window.windowHandle, isFilled)
        if (isFilled) cover.start() else cover.stop()
        check.restart()
    }

    /** The window has its new frame or none by the time its resize is heard. */
    override fun listen(onChanged: (Boolean) -> Unit): () -> Unit {
        this.onChanged = onChanged
        val listener = object : ComponentAdapter() {
            override fun componentResized(event: ComponentEvent) = onChanged(isFilled)
        }
        window.addComponentListener(listener)
        return {
            check.stop()
            cover.stop()
            window.removeComponentListener(listener)
        }
    }

    companion object {

        /** Null in a build made without the helper. */
        fun of(window: ComposeWindow) = if (WindowsHelper.isLoaded) WindowsWindowFullscreen(window) else null

        /** Long after the resize is heard, so that a change is never told before the bounds it brings. */
        private const val CHECK_MILLIS = 1_000
        private const val COVER_MILLIS = 1_000
    }
}
