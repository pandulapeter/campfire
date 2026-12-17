/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProToolbar

import com.pandulapeter.campfire.presentation.ui.sections.SectionKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class EditorBackingWritesTest {

    private val names = SectionKind.entries.associateWith { it.environment.replaceFirstChar(Char::uppercaseChar) }

    private fun text(vararg lines: String) = lines.joinToString("\n", postfix = "\n")

    @Test
    fun `chart from chords writes a grid of the section at the caret after it named by its kind`() {
        val song = text("{title: Song}", "", "{start_of_chorus}", "[G]Sing it [C]loud", "[C]Sing it [D]again", "{end_of_chorus}", "", "[Em]Words")
        assertEquals(
            text(
                "{title: Song}", "", "{start_of_chorus}", "[G]Sing it [C]loud", "[C]Sing it [D]again", "{end_of_chorus}", "",
                "{start_of_grid: Chorus}", "| G | C | C | D |", "{end_of_grid}", "",
                "[Em]Words",
            ),
            chartFromChordsOf(song, song.indexOf("again"), names),
        )
    }

    @Test
    fun `chart from chords is named as the field names its chords`() {
        val song = text("{start_of_verse: Verse}", "[C]Eins [H]zwei", "[Em]drei", "{end_of_verse}")
        assertEquals(song + "\n{start_of_grid: Verse}\n| C | H | Em | Em |\n{end_of_grid}\n", chartFromChordsOf(song, song.indexOf("zwei"), names))
    }

    @Test
    fun `chart from chords writes nothing where the caret stands in no section with a chord`() {
        val song = text("{title: Song}", "", "Only words", "", "[G]Chords")
        assertNull(chartFromChordsOf(song, song.indexOf("Only"), names))
        assertNull(chartFromChordsOf(song, song.indexOf("\n\n") + 1, names))
    }
}
