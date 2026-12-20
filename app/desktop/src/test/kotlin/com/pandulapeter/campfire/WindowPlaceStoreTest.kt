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
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WindowPlaceStoreTest {

    private val directory = Files.createTempDirectory("window-place").toFile()
    private val file = File(directory, "window.properties")
    private val store = WindowPlaceStore(directory)

    @AfterTest
    fun tearDown() {
        directory.deleteRecursively()
    }

    @Test
    fun `a place written is read by the next launch`() {
        val place = WindowPlace(WindowBounds(x = -1200, y = 33, width = 900, height = 700), isMaximized = true)
        assertNull(store.read())
        store.write(place)
        assertEquals(place, WindowPlaceStore(directory).read())
    }

    @Test
    fun `a file that says no place is none`() {
        for (text in listOf("", "x=1\ny=2\nwidth=800\n", "x=1\ny=2\nwidth=wide\nheight=600\n", "x=1\ny=2\nwidth=0\nheight=-5\n", "x=99999999999\ny=2\nwidth=1\nheight=1\n", "x=\\u12\n", "\u0000\u0001{")) {
            file.writeText(text)
            assertNull(store.read(), text)
        }
    }

    @Test
    fun `a place that cannot be written or read is left out`() {
        file.mkdirs()
        store.write(WindowPlace(WindowBounds(x = 1, y = 2, width = 800, height = 600), isMaximized = false))
        assertNull(store.read())
    }
}
