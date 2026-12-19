/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.platform

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SharedDirectoryTest {

    @Test
    fun `the first use in a process empties what earlier processes left`() {
        val cache = Files.createTempDirectory("shared-cache").toFile()
        val leftOver = File(cache, "shared").apply { mkdirs() }
        File(leftOver, "track.mp3").writeText("old")
        File(leftOver, "track_2.mp3").writeText("old")

        val directory = sharedDirectoryIn(cache)

        assertTrue(directory.isDirectory)
        assertEquals(emptyList(), directory.list().orEmpty().toList())
        cache.deleteRecursively()
    }

    @Test
    fun `a later use keeps every file written since the first`() {
        val cache = Files.createTempDirectory("shared-cache").toFile()
        File(sharedDirectoryIn(cache), "track.mp3").writeText("new")

        val directory = sharedDirectoryIn(cache)

        assertEquals(listOf("track.mp3"), directory.list().orEmpty().toList())
        cache.deleteRecursively()
    }
}
