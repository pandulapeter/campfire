/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import kotlin.test.Test
import kotlin.test.assertEquals

/** What a line of one mark alone is: drawn between two verses, or sung or played. */
class ChordSheetLoneMarksTest {

    private fun kinds(vararg texts: String): List<LineKind> {
        val lines = ChordSheet.ofPlainText(texts.joinToString("\n")).pages.single().lines.mapIndexed { index, line ->
            Rendered(texts[index], DoubleArray(texts[index].length) { it.toDouble() }, line)
        }
        return LineKinds.of(lines, LineFeatures.of(lines), lines.map(ChordSheetChordWords::chordTokens))
    }

    private val verse = arrayOf("Am       C", "The river runs along")

    @Test
    fun `a mark alone parts two verses`() {
        for (mark in listOf("*", "_", "~", "=", "#", "\u00b7", "-", "\u2013", "\u2014", "|")) {
            assertEquals(LineKind.RULE, kinds(*verse, mark, *verse)[2], mark)
        }
        assertEquals(LineKind.RULE, kinds(*verse, "-", "", *verse)[2])
        assertEquals(LineKind.RULE, kinds(*verse, "-")[2])
    }

    @Test
    fun `an arrow alone is no rule`() {
        assertEquals(LineKind.LYRIC, kinds(*verse, "\u2192", *verse)[2])
    }

    @Test
    fun `a dash alone is sung where a page sets a word a line`() {
        assertEquals(LineKind.LYRIC, kinds(*verse, "", "home", "-", "Dm", "not", "here")[4])
        assertEquals(LineKind.LYRIC, kinds(*verse, "", "home", "-", "or", "Dm", "here")[4])
    }

    @Test
    fun `a dash alone is a hyphen between the chords of a word`() {
        assertEquals(LineKind.LYRIC, kinds(*verse, "", "Ri", "C", "ver", "G", "-", "C", "side", "G")[7])
        val pushed = kinds(*verse, "", "Because m", "C", "aybe -", "Em7", " -", "G", " -", "D7")
        assertEquals(listOf(LineKind.LYRIC, LineKind.LYRIC), listOf(pushed[7], pushed[9]))
    }

    @Test
    fun `the bars of a grid printed one a line are no rules`() {
        val grid = kinds(*verse, "", "Intro", "|", "D", "|", "A", "|", "", *verse)
        assertEquals(listOf(LineKind.LYRIC, LineKind.LYRIC, LineKind.LYRIC), listOf(grid[4], grid[6], grid[8]))
    }

    @Test
    fun `a sharp alone in right-to-left text is no rule`() {
        assertEquals(LineKind.LYRIC, kinds(*verse, "", "F      C", "#", "\u05e9\u05dc\u05d5\u05dd \u05dc\u05da")[4])
    }

    @Test
    fun `a sharp alone beside a letter of a page of notes is no rule`() {
        assertEquals(LineKind.LYRIC, kinds(*verse, "", "a", "#", "3", "&")[4])
    }
}
