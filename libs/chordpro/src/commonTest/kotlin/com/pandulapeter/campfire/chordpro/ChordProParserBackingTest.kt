/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro

import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ChordProParserBackingTest {

    private val style = """
        {start_of_x_campfire_backing: name="Driving rock"}
        kick:   x . . . x . x .
        bass:   R . . R 5 . R .
        # [G] {title: Not a title}
        pad:    ~
        {end_of_x_campfire_backing}
    """.trimIndent()

    @Test
    fun `a backing style puts nothing into the song`() {
        val song = ChordProParser.parse("{title: Song}\n{x_campfire_backing: Driving rock}\n$style\n[G]Words")

        assertEquals(listOf(listOf(ChordProLine.Lyrics("Words", listOf(ChordProLine.Lyrics.Chord(0, "G", isAnnotation = false))))), song.blocks.map { (it as ChordProBlock.Section).lines })
        assertEquals("Song", song.metadata.title)
    }

    @Test
    fun `a backing style inside a section leaves the section whole`() {
        val song = ChordProParser.parse("{start_of_verse}\n[C]One\n$style\n[D]Two\n{end_of_verse}")

        assertEquals(listOf("One", "Two"), (song.blocks.single() as ChordProBlock.Section).lines.map { (it as ChordProLine.Lyrics).text })
    }

    @Test
    fun `a backing style has no chords to summarize or transpose`() {
        assertFalse(ChordProParser.summarize(style).hasChords)
    }

    @Test
    fun `the directive naming a backing style is custom metadata that nothing draws`() {
        assertEquals(mapOf("x_campfire_backing" to listOf("boom-chuck")), ChordProParser.parse("{x_campfire_backing: boom-chuck}").metadata.custom)
    }
}
