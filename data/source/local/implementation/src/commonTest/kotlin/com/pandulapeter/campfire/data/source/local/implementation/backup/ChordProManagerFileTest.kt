/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.backup

import com.pandulapeter.campfire.chordpro.ChordProParser
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChordProManagerFileTest {

    private fun read(body: String, header: String = "{t:Riverlight}\r\n{st:The Invented Band}\r\n", fallbackTitle: String = "Riverlight") =
        ChordProManagerFile.read(LAYOUT + header + body.replace("\n", "\r\n"), fallbackTitle)

    @Test
    fun `the title and the subtitle come out as the title and the artist`() {
        val metadata = ChordProParser.parseMetadata(read("[G]Down by the [D]river"))

        assertEquals("Riverlight", metadata.title)
        assertEquals("The Invented Band", metadata.artist)
        assertNull(metadata.subtitle)
    }

    @Test
    fun `the layout directives of the program are dropped`() {
        val text = read("[G]Down by the [D]river")

        listOf("font", "margin", "print_", "chords_size", "chords_position").forEach { assertFalse(it in text, text) }
        assertFalse('\r' in text, text)
    }

    @Test
    fun `inline chords comments and tabs are kept as written`() {
        val tab = "    G         D\n-|--3---------2--\n-|--0---------3--"
        val text = read("{comment:Intro:}\n{start_of_tab}\n$tab\n{end_of_tab}\n\n{comment:Verse:}\nDo[G]wn by the [D]river\n")

        assertTrue("{comment:Intro:}\n{start_of_tab}\n$tab\n{end_of_tab}\n\n{comment:Verse:}\nDo[G]wn by the [D]river" in text, text)
    }

    @Test
    fun `chord rows over the lyrics are set into them by their columns`() {
        val text = read("C                Am\n   Down by the river light\n\nChorus\n\nG        D\nWe sang until morning")

        assertTrue("[C]Down by the ri[Am]ver light" in text, text)
        assertTrue("[G]We sang [D]until morning" in text, text)
        assertTrue("{start_of_chorus" in text, text)
    }

    @Test
    fun `the template of the program is titled by its file name`() {
        val metadata = ChordProParser.parseMetadata(read("[C]Write your [F]lyrics [G7]here", header = "{t:(title)}\n{st:(subtitle)}\n", fallbackTitle = "Default"))

        assertEquals("Default", metadata.title)
        assertNull(metadata.artist)
    }

    private companion object {
        /** The block of page layout directives the program writes at the top of every file. */
        val LAYOUT = listOf(
            "{chords_size: 1}", "{chords_position: 0}", "{print_chords:yes}", "{print_major:yes}", "{print_bemol:yes}",
            "{font:Title,Comic Sans MS, 20, 0,true,false}", "{font:Lyric,Arial, 12, 0,false,false}", "{left_margin: 800}",
            "{right_margin: 600}", "{top_margin: 1000}", "{botton_margin: 1000}", "{print_orientation: 1}",
        ).joinToString(separator = "\r\n", postfix = "\r\n")
    }
}
