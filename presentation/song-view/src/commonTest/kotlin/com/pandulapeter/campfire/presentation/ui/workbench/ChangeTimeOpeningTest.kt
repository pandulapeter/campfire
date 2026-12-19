/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import com.pandulapeter.campfire.chordpro.grid.ChordProBlockChanges
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ChangeTimeOpeningTest {

    private val style = "{x_campfire_start_of_style: label=\"Waltz\" time=\"3/4\"}\n{x_campfire_track: kick: x . .}\n{x_campfire_end_of_style}\n"
    private val verse = "{start_of_grid: Verse}\n| C . . |\n{end_of_grid}\n"
    private val waltz = "{start_of_grid: Waltz}\n{x_campfire_style: Waltz}\n| G . . | C . . |\n{end_of_grid}\n"

    private fun song(time: String, lead: String, waltz: String = this.waltz) = "{title: Lantern Road}\n{tempo: 100}\n{time: $time}\n$style\n$verse\n$lead\n$waltz"

    private var draft = ""
    private val edits = LaneEdits(readingOf = ::BackingDraftReading, onDraftChanged = { _, change -> draft = change(draft) }, isInert = { false }, keepsStyles = false)

    private fun change(line: String): SongBlockContent.Change = assertNotNull(ChordProBlockChanges.changeAt(draft, draft.lines().lastIndexOf(line)))

    private fun pick(opening: ChangeTimeOpening, change: SongBlockContent.Change, value: String) = edits.changeTextMerged(opening) { opening.written(change, value) { null } }

    private fun remove(change: SongBlockContent.Change) = edits.changeText { ChangeTimeOpening(it).written(change, null) { null } }

    @Test
    fun `a meter the bars part’s style is not of takes the style away`() {
        draft = song(time = "4/4", lead = "{time: 3/4}")
        pick(ChangeTimeOpening(draft), change("{time: 3/4}"), "4/4")
        assertFalse("{x_campfire_style" in draft, draft)
        assertTrue("{time: 4/4}\n{start_of_grid: Waltz}\n| G" in draft, draft)
    }

    @Test
    fun `a meter picked and picked back in one opening keeps the style and its definition`() {
        val text = song(time = "4/4", lead = "{time: 3/4}")
        draft = text
        val opening = ChangeTimeOpening(draft)
        val change = change("{time: 3/4}")
        pick(opening, change, "4/4")
        assertEquals(emptySet(), BackingDraftReading(draft).playedSectionStyles)
        pick(opening, change, "3/4")
        assertEquals(text, draft)
    }

    @Test
    fun `the change removed takes the style away where the song is in another meter`() {
        draft = song(time = "4/4", lead = "{time: 3/4}")
        remove(change("{time: 3/4}"))
        assertFalse("{x_campfire_style" in draft, draft)
        assertFalse("{time: 3/4}" in draft, draft)
    }

    @Test
    fun `the change removed keeps the style where the song is in its meter`() {
        draft = song(time = "3/4", lead = "{time: 3/4}")
        remove(change("{time: 3/4}"))
        assertEquals(setOf("Waltz"), BackingDraftReading(draft).playedSectionStyles)
        assertEquals(1, draft.lines().count { it == "{time: 3/4}" })
    }

    @Test
    fun `a tempo change never touches the style`() {
        val text = song(time = "4/4", lead = "{tempo: 90}\n{time: 4/4}")
        draft = text
        pick(ChangeTimeOpening(draft), change("{tempo: 90}"), "140")
        assertEquals(text.replace("{tempo: 90}", "{tempo: 140}"), draft)
    }

    @Test
    fun `a style that resolves to nothing keeps its name`() {
        val text = song(time = "4/4", lead = "{time: 3/4}", waltz = waltz.replace("{x_campfire_style: Waltz}", "{x_campfire_style: gone}"))
        draft = text
        pick(ChangeTimeOpening(draft), change("{time: 3/4}"), "4/4")
        assertTrue("{time: 4/4}\n{start_of_grid: Waltz}\n{x_campfire_style: gone}" in draft, draft)
    }

    @Test
    fun `a meter leading a part sung over a hidden grid takes away the grid’s style it does not fit`() {
        val hidden = "{start_of_grid: Chorus}\n{x_campfire_style: Waltz}\n{x_campfire_hidden}\n| G . . | C . . |\n{end_of_grid}\n"
        draft = "{title: Lantern Road}\n{time: 3/4}\n$style\n$hidden\n{time: 3/4}\n{start_of_chorus}\n{x_campfire_over: Chorus}\n[G]Round [C]again\n{end_of_chorus}\n"
        pick(ChangeTimeOpening(draft), change("{time: 3/4}"), "4/4")
        assertFalse("{x_campfire_style" in draft, draft)
    }
}
