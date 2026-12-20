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
import java.io.IOException
import java.util.Properties

/**
 * The [WindowPlace] kept between launches, in a file of this device's own beside the instance lock: it says something
 * only of these screens, so it is no preference, and is neither synced nor exported.
 */
internal class WindowPlaceStore(dataDirectory: File) {

    private val file = File(dataDirectory, "window.properties")

    /** The place last written, or null where there is none or it cannot be read, which opens the window as a first launch does. */
    fun read(): WindowPlace? {
        val stored = Properties()
        try {
            if (!file.isFile) return null
            file.inputStream().use(stored::load)
        } catch (exception: IOException) {
            println("The window's place could not be read: ${exception::class.simpleName}")
            return null
        } catch (_: IllegalArgumentException) {
            println("The window's place is not readable")
            return null
        }
        fun int(key: String) = stored.getProperty(key)?.trim()?.toIntOrNull()
        return WindowPlace(
            bounds = WindowBounds(
                x = int(X) ?: return null,
                y = int(Y) ?: return null,
                width = int(WIDTH)?.takeIf { it > 0 } ?: return null,
                height = int(HEIGHT)?.takeIf { it > 0 } ?: return null,
            ),
            isMaximized = stored.getProperty(IS_MAXIMIZED)?.trim().toBoolean(),
        )
    }

    /** Failing costs the next launch its place and nothing else, so it is only logged. */
    fun write(place: WindowPlace) {
        val stored = Properties()
        stored.setProperty(X, place.bounds.x.toString())
        stored.setProperty(Y, place.bounds.y.toString())
        stored.setProperty(WIDTH, place.bounds.width.toString())
        stored.setProperty(HEIGHT, place.bounds.height.toString())
        stored.setProperty(IS_MAXIMIZED, place.isMaximized.toString())
        try {
            file.outputStream().use { stored.store(it, null) }
        } catch (exception: IOException) {
            println("The window's place could not be saved: ${exception::class.simpleName}")
        }
    }

    private companion object {
        const val X = "x"
        const val Y = "y"
        const val WIDTH = "width"
        const val HEIGHT = "height"
        const val IS_MAXIMIZED = "isMaximized"
    }
}
