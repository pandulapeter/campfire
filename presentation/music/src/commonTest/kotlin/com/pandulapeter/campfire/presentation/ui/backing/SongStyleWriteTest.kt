/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SongStyleWriteTest {

    private val builtIn = ChordProBacking.styleIn(
        listOf("{x_campfire_start_of_style: label=\"Folk\"}", "{x_campfire_track: kick: x . x .}").joinToString("\n"),
        "Folk",
    )!!
    private val builtIns: List<Pair<String, BackingStyle>> = listOf("folk" to builtIn)

    private val file = listOf(
        "{title: Song}",
        "{x_campfire_style: folk}",
        "{start_of_grid}",
        "| C . . . | G . . . |",
        "{end_of_grid}",
    ).joinToString("\n")

    private val opened = SongBackingText.openedTextOf(file, builtIns)
    private val copies = SongBackingText.builtInCopiesOf(file, builtIns)

    private fun edited() = BackingDraftText.withEditedStyle(opened, builtIn.copy(swing = 60))

    @Test
    fun `a draft left as it opened writes nothing`() {
        assertEquals(SongStyleWrite.Unchanged, songStyleWriteOf(file, opened, draft = opened, file = file, builtIns, copies))
    }

    @Test
    fun `a draft left as it opened writes nothing even where the file changed meanwhile`() {
        assertEquals(SongStyleWrite.Unchanged, songStyleWriteOf(file, opened, draft = opened, file = "$file\nchanged", builtIns, copies))
    }

    @Test
    fun `an edited style is written as the editor saves it`() {
        val write = assertIs<SongStyleWrite.Write>(songStyleWriteOf(file, opened, draft = edited(), file = file, builtIns, copies))
        assertEquals(SongBackingText.savedTextOf(edited(), builtIns, copies), write.text)
        assertEquals(60, BackingDraftReading(write.text).style?.swing)
    }

    @Test
    fun `an edit taken back to the built-in names it by its id again and writes nothing`() {
        val back = BackingDraftText.withEditedStyle(edited(), builtIn)
        assertEquals(SongStyleWrite.Unchanged, songStyleWriteOf(file, opened, draft = back, file = file, builtIns, copies))
    }

    @Test
    fun `an edited style over a file changed elsewhere is written with that change`() {
        val write = assertIs<SongStyleWrite.Write>(songStyleWriteOf(file, opened, draft = edited(), file = "$file\n{comment: synced}", builtIns, copies))
        assertTrue(write.isMerged)
        assertTrue(write.text.endsWith("\n{comment: synced}"))
        assertEquals(60, BackingDraftReading(write.text).style?.swing)
    }

    @Test
    fun `an edited style over a file that changed the same style writes nothing`() {
        val changed = file.replace("{x_campfire_style: folk}", "{x_campfire_style: rock}")
        assertEquals(SongStyleWrite.FileChanged, songStyleWriteOf(file, opened, draft = edited(), file = changed, builtIns, copies))
    }

    @Test
    fun `a file already holding what the sheet would write is a write of that text`() {
        val saved = SongBackingText.savedTextOf(edited(), builtIns, copies)
        assertEquals(SongStyleWrite.Write(saved, isMerged = false), songStyleWriteOf(file, opened, draft = edited(), file = saved, builtIns, copies))
    }

    @Test
    fun `a write whose edit never ran because the file is gone is told as not written`() {
        assertIs<SongStyleOutcome.NotWritten>(songStyleOutcomeOf(null))
        assertIs<SongStyleOutcome.NotWritten>(songStyleOutcomeOf(SongStyleWrite.FileChanged))
        assertEquals(SongStyleOutcome.Written("text", isMerged = false), songStyleOutcomeOf(SongStyleWrite.Write("text", isMerged = false)))
    }
}
