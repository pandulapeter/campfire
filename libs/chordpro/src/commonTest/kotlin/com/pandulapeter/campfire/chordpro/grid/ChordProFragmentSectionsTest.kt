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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordProFragmentSectionsTest {

    private fun text(vararg lines: String) = lines.joinToString("\n", postfix = "\n")

    private val song = text("{title: Song}", "{tempo: 90}", "", "{start_of_verse}", "[G]One", "{end_of_verse}", "", "{tempo: 120}", "{start_of_chorus}", "[C]Two", "{end_of_chorus}")

    @Test
    fun `pasted stanzas are added as verses after a block before the next one’s tempo`() {
        val edit = ChordProBlockSections.withFragmentAdded(song, after = 0, fragment = "[D]Three\r\nFour\r\n\r\n\r\nFive\r\n")!!
        assertEquals(
            text("{title: Song}", "{tempo: 90}", "", "{start_of_verse}", "[G]One", "{end_of_verse}", "", "{start_of_verse}", "[D]Three", "Four", "{end_of_verse}", "", "", "{start_of_verse}", "Five", "{end_of_verse}", "", "{tempo: 120}", "{start_of_chorus}", "[C]Two", "{end_of_chorus}"),
            edit.text,
        )
        assertEquals(listOf(1, 2), edit.blocks)
    }

    @Test
    fun `a fragment’s header is left out and its sections are kept as written`() {
        val fragment = text("{title: Other}", "{key: G}", "{tempo: 70}", "", "{comment: Intro}", "[G]Hum", "", "{start_of_chorus: Hook}", "[C]Hi", "{end_of_chorus}", "{chorus}", "{start_of_bridge}", "La")
        val edit = ChordProBlockSections.withFragmentAdded(song, after = null, fragment = fragment)!!
        assertEquals(
            text("{title: Song}", "{tempo: 90}", "", "{comment: Intro}", "[G]Hum", "", "{start_of_chorus: Hook}", "[C]Hi", "{end_of_chorus}", "{chorus}", "{start_of_bridge}", "La", "{end_of_bridge}", "", "{start_of_verse}", "[G]One", "{end_of_verse}", "", "{tempo: 120}", "{start_of_chorus}", "[C]Two", "{end_of_chorus}"),
            edit.text,
        )
        assertEquals(listOf(0, 1, 2, 3), edit.blocks)
        assertEquals(listOf("Intro", "Hook", null, null, null, null), ChordProSongBlocks.blocksOf(edit.text).map { it.label })
    }

    @Test
    fun `a fragment added to a song with no section follows its header`() {
        assertEquals(text("{title: Song}", "", "{start_of_verse}", "One", "{end_of_verse}"), ChordProBlockSections.withFragmentAdded(text("{title: Song}"), after = null, fragment = "One")?.text)
    }

    @Test
    fun `a fragment holding no section adds nothing`() {
        assertNull(ChordProBlockSections.withFragmentAdded(song, after = 0, fragment = text("{title: Other}", "{key: G}", "")))
        assertNull(ChordProBlockSections.withFragmentAdded(song, after = 0, fragment = "\n\n"))
        assertNull(ChordProBlockSections.withFragmentAdded(song, after = 5, fragment = "One"))
    }

    @Test
    fun `pasted text is cut into stanzas of clean lines`() {
        assertEquals(
            listOf(listOf("One two", "Three"), listOf("Four‍five")),
            PastedStanzas.stanzasOf("\r\n  \r\nOne two  \rThr​ee﻿\n\n \n\nFour‍five\n\n"),
        )
        assertEquals(emptyList(), PastedStanzas.stanzasOf(" \n\t\n"))
    }
}
