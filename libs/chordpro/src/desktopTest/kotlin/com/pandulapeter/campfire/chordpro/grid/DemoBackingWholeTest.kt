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
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Every demo song ships with a whole backing: none has a section waiting for one, which song details would open it with
 * a card for.
 */
class DemoBackingWholeTest {

    private val songs = File(DEMO).listFiles { file -> file.extension == "cho" }.orEmpty().sortedBy { it.name }

    @Test
    fun `no demo song has a section waiting for a backing`() {
        assertTrue(songs.isNotEmpty(), "No demo song found in $DEMO")
        songs.forEach { song -> assertFalse(ChordProAddedBacking.isAnySectionWaiting(song.readText()), "${song.name} has a section with chords that plays nothing") }
    }

    private companion object {
        const val DEMO = "../../presentation/resources/src/commonMain/composeResources/files/demo"
    }
}
