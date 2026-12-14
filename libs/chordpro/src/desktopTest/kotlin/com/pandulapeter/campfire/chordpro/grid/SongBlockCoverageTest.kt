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

import com.pandulapeter.campfire.chordpro.syntax.ChordProHeaderLayout
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Every line of a song's body a player wrote belongs to exactly one block, from its lead to its last line, or to the last
 * block's tail, so that the editor's Visual pane hides none of it: over the demo library, the store screenshots' library,
 * and the UI tests' songs.
 */
class SongBlockCoverageTest {

    @Test
    fun `every written line of the body of every library song belongs to exactly one block`() {
        val songs = FOLDERS.flatMap { folder -> File(folder).listFiles { file -> file.extension == "cho" }.orEmpty().toList() }
        assertTrue(songs.size > 300, "The libraries were not found: ${songs.size} songs.")
        songs.forEach { file ->
            val text = file.readText()
            val blocks = ChordProSongBlocks.blocksOf(text)
            val lines = ChordProLines.splitLines(text)
            if (blocks.isEmpty()) return@forEach
            (ChordProHeaderLayout.bodyStartIndex(lines) until lines.size).filter { lines[it].isNotBlank() && !lines[it].trim().startsWith("{x_campfire_") }.forEach { line ->
                val owners = blocks.count { line in it.leadLine..it.lastLine } + if (line > blocks.last().lastLine) 1 else 0
                assertEquals(1, owners, "${file.name}, line ${line + 1}: ${lines[line]}")
            }
        }
    }

    private companion object {
        val FOLDERS = listOf(
            "../../presentation/resources/src/commonMain/composeResources/files/demo",
            "../../tools/screenshots/library/library/songs",
            "../../tools/screenshots/src/test/resources/songs",
        )
    }
}
