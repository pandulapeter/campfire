/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Breaking a grid's lines by the standard ([ChordProGridRowBreaks]) changes nothing heard, and a second pass changes
 * nothing written: over the demo library, the built-in charts, the store screenshots' library, and the UI tests' songs.
 */
class LibraryGridRowBreaksTest {

    @Test
    fun `every grid of every bundled song plays the same once its lines are broken by the standard`() {
        val songs = FOLDERS.flatMap { folder -> File(folder).listFiles { file -> file.extension == "cho" }.orEmpty().toList() }
        assertTrue(songs.size > 300, "The libraries were not found: ${songs.size} songs.")
        songs.forEach { file ->
            val text = file.readText()
            val broken = ChordProGridRowBreaks.withStandardRows(text)
            assertEquals(heardGridsOf(text), heardGridsOf(broken), file.name)
            assertEquals(broken, ChordProGridRowBreaks.withStandardRows(broken), file.name)
        }
    }

    private companion object {
        val FOLDERS = listOf(
            "../../presentation/resources/src/commonMain/composeResources/files/demo",
            "../../presentation/resources/src/commonMain/composeResources/files/charts",
            "../../tools/screenshots/library/library/songs",
            "../../tools/screenshots/src/test/resources/songs",
        )
    }
}
