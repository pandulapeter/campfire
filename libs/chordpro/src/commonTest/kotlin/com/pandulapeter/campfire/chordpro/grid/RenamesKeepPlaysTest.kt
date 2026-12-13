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

import com.pandulapeter.campfire.chordpro.ChordProParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RenamesKeepPlaysTest {

    private val shook = ShookSong.text

    /** The grid every lyric section plays, in the order sung, and every grid the backing plays, in the order heard. */
    private fun playsOf(text: String) =
        ChordProSungSections.sectionsOf(text).map { it.grid } to ChordProPlays.playsOf(ChordProParser.parse(text), player = null).map { it.source.environment }

    private fun blockOf(text: String, environment: String) = ChordProSongBlocks.blocksOf(text).indexOfFirst { it.environment == environment }

    @Test
    fun `a hidden grid relabelled is still played under the sections its old label bound`() {
        val relabelled = ChordProGridSections.withLabel(shook, environment = 3, label = "Refrain")
        assertEquals(playsOf(shook), playsOf(relabelled))
        assertTrue("{start_of_chorus}\n{x_campfire_over: Refrain}\n" in relabelled)
        assertEquals(2, relabelled.split("x_campfire_over: Refrain").size)
        assertEquals(relabelled, ChordProGridSections.withLabel(relabelled, environment = 3, label = "Refrain"))
    }

    @Test
    fun `a hidden grid relabelled binds no section that played nothing before`() {
        val text = "{start_of_grid: Bridge}\n{x_campfire_hidden}\n| G | C |\n{end_of_grid}\n\n{start_of_chorus}\n[G]One [C]two\n{end_of_chorus}"
        assertEquals(listOf(null), playsOf(text).first)
        val relabelled = ChordProGridSections.withLabel(text, environment = 0, label = "Chorus")
        assertEquals(playsOf(text), playsOf(relabelled))
        assertTrue("{start_of_chorus}\n{x_campfire_over: none}\n" in relabelled)
    }

    @Test
    fun `a section bound by its kind and renamed still plays the grid it was bound to`() {
        val renamed = ChordProSongBlocks.withBlockRenamed(shook, blockOf(shook, "chorus"), environment = "chorus", label = "Refrain")
        assertEquals(playsOf(shook), playsOf(renamed))
        assertTrue("{start_of_chorus: Refrain}\n{x_campfire_over: Chorus}\n" in renamed)
    }

    @Test
    fun `a section renamed to the kind another hidden grid binds keeps playing its own`() {
        val renamed = ChordProSongBlocks.withBlockRenamed(shook, blockOf(shook, "prechorus"), environment = "chorus", label = null)
        assertEquals(playsOf(shook), playsOf(renamed))
        assertTrue("{start_of_chorus}\n{x_campfire_over: Pre-chorus}\n" in renamed)
    }

    @Test
    fun `a section renamed to a name binding a hidden grid still plays nothing`() {
        val text = "{start_of_grid: Bridge}\n{x_campfire_hidden}\n| G | C |\n{end_of_grid}\n\n{start_of_verse}\n[G]One [C]two\n{end_of_verse}"
        val renamed = ChordProSongBlocks.withBlockRenamed(text, block = 1, environment = "verse", label = "Bridge")
        assertEquals(playsOf(text), playsOf(renamed))
        assertTrue("{start_of_verse: Bridge}\n{x_campfire_over: none}\n" in renamed)
    }

    @Test
    fun `a section renamed renames the directives finding an unlabelled grid by its name`() {
        val text = "{start_of_verse: Riff}\n[C]Sung\n{start_of_grid}\n| C | G |\n{end_of_grid}\n{end_of_verse}\n\n" +
            "{start_of_verse}\n{x_campfire_over: Riff}\n[C]One [G]two\n{end_of_verse}"
        assertEquals(listOf(0), playsOf(text).first)
        val renamed = ChordProSongBlocks.withBlockRenamed(text, block = 0, environment = "verse", label = "Lick")
        assertEquals(playsOf(text), playsOf(renamed))
        assertTrue("{start_of_verse}\n{x_campfire_over: Lick}\n" in renamed)
    }

    @Test
    fun `a section played over a labelled grid by its directive is renamed and nothing more`() {
        val renamed = ChordProSongBlocks.withBlockRenamed(shook, blockOf(shook, "verse"), environment = "verse", label = "First")
        assertEquals(playsOf(shook), playsOf(renamed))
        assertEquals(shook.replaceFirst("{start_of_verse}", "{start_of_verse: First}"), renamed)
    }
}
