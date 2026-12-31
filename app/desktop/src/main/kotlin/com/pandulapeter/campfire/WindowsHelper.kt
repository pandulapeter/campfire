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

import java.io.File

/**
 * What the app's own window and entry point ask of Windows, in the web view helper, the one native library of the app's own
 * that every Windows build has (`CampfireWebView.cpp`): loaded by the first who asks, and never where there is no use for it.
 */
internal object WindowsHelper {

    /** Whether the functions can be called: not on another system, nor in a build made without the helper. */
    val isLoaded: Boolean by lazy {
        val library = System.getProperty("compose.application.resources.dir")
            ?.let { File(it, System.mapLibraryName(LIBRARY_NAME)) }
            ?.takeIf { isWindows && it.isFile }
        try {
            library?.let { System.load(it.absolutePath) }
            library != null
        } catch (error: LinkageError) {
            println("The Windows helper could not be loaded: $error")
            false
        }
    }

    /** The whole command line split as Windows splits one, the program and the runtime's own options first; null where it cannot be read. */
    @JvmStatic
    external fun commandLine(): Array<String>?

    /**
     * Takes the frame off [window] (its handle) and lays it over all of its screen, which is what puts the taskbar behind it,
     * or gives back both the frame and the place it had, maximized or minimized too. Nothing where it is so already.
     */
    @JvmStatic
    external fun fillScreen(window: Long, isFilled: Boolean)

    @JvmStatic
    external fun isScreenFilled(window: Long): Boolean

    /** Lays a filled [window] over its screen again where it no longer covers exactly that, unless it is minimized. */
    @JvmStatic
    external fun coverScreen(window: Long)

    /** The name `NativeWebView` loads the helper by, from the same folder. */
    private const val LIBRARY_NAME = "campfirewebview"
}
