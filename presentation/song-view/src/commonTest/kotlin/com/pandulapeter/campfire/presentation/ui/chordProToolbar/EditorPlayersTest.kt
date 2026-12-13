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

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class EditorPlayersTest {

    private val staffFor = { instrument: UserPreferences.Instrument? -> listOf("${instrument?.id ?: "any"}|---|") }

    @Test
    fun `any instrument writes every insertion as it is`() {
        val verse = EditorInsertion.songSection("Verse", name = "verse")
        assertSame(verse, verse.writtenFor(null))
    }

    @Test
    fun `a section and a grid are written for the instrument on their start line`() {
        val verse = EditorInsertion.songSection("Verse", name = "verse").writtenFor("ukulele")
        assertEquals("{start_of_verse-ukulele}\n", verse.prefix)
        assertEquals("{start_of_verse-ukulele}\n", verse.emptyPrefix)
        assertEquals("\n{end_of_verse}", verse.suffix)
        assertEquals("{start_of_grid-guitar}\n", EditorInsertion.section("Grid", name = "grid").writtenFor("guitar").prefix)
        val named = EditorInsertion.songSection("Verse", name = "verse", sectionLabel = "Quiet").writtenFor("bass")
        assertEquals("{start_of_verse-bass: label=\"Quiet\"}\n", named.prefix)
    }

    @Test
    fun `a comment is written for the instrument and each of its lines too`() {
        val comment = EditorInsertion.comment("Comment", name = "comment").writtenFor("guitar")
        assertEquals("{comment-guitar: ", comment.prefix)
        assertEquals("}", comment.suffix)
    }

    @Test
    fun `a section that takes no selector stays as it is`() {
        val solo = EditorInsertion.songSection("Solo", name = "solo")
        assertEquals(solo, solo.writtenFor("guitar"))
    }

    @Test
    fun `the header and other directives are never written for some players`() {
        val title = EditorInsertion.metadata("Title", name = "title")
        val keyChange = EditorInsertion.directive("Key change", name = "transpose")
        assertSame(title, title.writtenFor("guitar"))
        assertSame(keyChange, keyChange.writtenFor("guitar"))
    }

    @Test
    fun `a tab is written for a fretted instrument with its staff and for any instrument otherwise`() {
        val tab = EditorInsertion.tab("Tab", staffFor = staffFor)
        assertEquals("{start_of_tab}\n", tab.prefix)
        assertEquals("{start_of_tab}\nany|", tab.emptyPrefix)
        val ukulele = tab.writtenFor("ukulele")
        assertEquals("{start_of_tab-ukulele}\n", ukulele.prefix)
        assertEquals("{start_of_tab-ukulele}\nukulele|", ukulele.emptyPrefix)
        assertEquals("---|\n{end_of_tab}", ukulele.emptySuffix)
        assertSame(tab, tab.writtenFor("keyboard"))
    }

    @Test
    fun `sheet music is written for the instrument above its header`() {
        val tune = EditorInsertion.sheetMusic("Sheet music", header = listOf("X:1", "K:G")).writtenFor("violin")
        assertEquals("{start_of_abc-violin}\n", tune.prefix)
        assertEquals("{start_of_abc-violin}\nX:1\nK:G\n", tune.emptyPrefix)
    }
}
