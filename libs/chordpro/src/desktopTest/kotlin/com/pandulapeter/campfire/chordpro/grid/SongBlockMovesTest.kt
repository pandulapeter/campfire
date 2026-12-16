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

/** Every block of every demo song moved by every offset that keeps it in the song leaves as many blocks as there were. */
class SongBlockMovesTest {

    @Test
    fun `moving any block of a demo song any number of places keeps every part a part of its own`() {
        val songs = File("../../presentation/resources/src/commonMain/composeResources/files/demo").listFiles { file -> file.extension == "cho" }.orEmpty()
        assertTrue(songs.isNotEmpty(), "The demo library was not found.")
        songs.forEach { file ->
            val text = file.readText()
            val count = ChordProSongBlocks.blocksOf(text).size
            (0 until count).forEach { block ->
                (-block until count - block).forEach { offset ->
                    val moved = ChordProSongBlocks.withBlockMoved(text, block, offset)
                    assertEquals(count, ChordProSongBlocks.blocksOf(moved).size, "${file.name}: block $block by $offset\n$moved")
                }
            }
        }
    }
}
