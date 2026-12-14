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
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordProTuneStylesTest {

    private val text = """
        {title: Tunes}
        {x_campfire_style: Folk}
        {start_of_abc: Jig}
        X:1
        K:G
        G4|
        {end_of_abc}

        {start_of_abc}
        X:1
        K:D
        D4|
        {end_of_abc}
    """.trimIndent()

    @Test
    fun `a tune naming no style plays the song’s`() {
        assertEquals(listOf(null, null), ChordProTunes.stylesOf(text))
    }

    @Test
    fun `a tune’s style is written as the first line after its start line`() {
        val styled = ChordProTunes.withTuneStyle(text, environment = 1, styleName = "Waltz")
        assertEquals(text.replace("{start_of_abc}\n", "{start_of_abc}\n{x_campfire_style: Waltz}\n"), styled)
        assertEquals(listOf(null, "Waltz"), ChordProTunes.stylesOf(styled))
    }

    @Test
    fun `a tune’s style line is rewritten where it stands and taken out for none`() {
        val styled = ChordProTunes.withTuneStyle(text, environment = 0, styleName = "Waltz")
        val restyled = ChordProTunes.withTuneStyle(styled, environment = 0, styleName = "Reel")
        assertEquals(text.replace("{start_of_abc: Jig}\n", "{start_of_abc: Jig}\n{x_campfire_style: Reel}\n"), restyled)
        assertEquals(text, ChordProTunes.withTuneStyle(restyled, environment = 0, styleName = null))
    }

    @Test
    fun `a tune’s style line is no line of the tune and not the song’s style`() {
        val song = ChordProParser.parse(ChordProTunes.withTuneStyle(text, environment = 0, styleName = "Waltz"))
        assertEquals(listOf("X:1\nK:G\nG4|", "X:1\nK:D\nD4|"), ChordProTunes.tunesOf(song).map { it.text })
        assertEquals("Folk", ChordProBacking.styleNameOf(song))
    }

    @Test
    fun `a style renamed or removed reaches a tune’s style line`() {
        val styled = "{x_campfire_start_of_style: label=\"Waltz\"}\n{x_campfire_track: kick: x . x .}\n{x_campfire_end_of_style}\n" + ChordProTunes.withTuneStyle(text, environment = 1, styleName = "Waltz")
        assertEquals(listOf(null, "Three"), ChordProTunes.stylesOf(ChordProBacking.withStyleRenamed(styled, "Waltz", "Three")))
        assertEquals(listOf(null, null), ChordProTunes.stylesOf(ChordProBacking.withoutStyle(styled, "Waltz")))
    }

    @Test
    fun `the tune holding a written line is found by it`() {
        assertEquals(0, ChordProTunes.environmentAt(text, 2))
        assertEquals(1, ChordProTunes.environmentAt(text, 11))
        assertNull(ChordProTunes.environmentAt(text, 1))
    }

    @Test
    fun `an empty abc block is no tune`() {
        val withEmpty = "{start_of_abc}\n{end_of_abc}\n$text"
        assertEquals(1, ChordProTunes.environmentAt(ChordProTunes.withTuneStyle(withEmpty, 1, "Waltz"), 12))
        assertEquals(listOf(null, "Waltz"), ChordProTunes.stylesOf(ChordProTunes.withTuneStyle(withEmpty, 1, "Waltz")))
    }
}
