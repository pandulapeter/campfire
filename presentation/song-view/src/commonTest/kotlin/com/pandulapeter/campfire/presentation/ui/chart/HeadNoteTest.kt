/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import kotlin.test.Test
import kotlin.test.assertEquals

internal class HeadNoteTest {

    @Test
    fun `each part’s name is linked where it stands in the note`() {
        val note = headNoteOf("Played under Verse 1, Verse 2", listOf("Verse 1" to PartJump.Lyrics(3), "Verse 2" to PartJump.Lyrics(5)))
        assertEquals(
            listOf(HeadNoteLink(13, 20, "Verse 1", PartJump.Lyrics(3)), HeadNoteLink(22, 29, "Verse 2", PartJump.Lyrics(5))),
            note.links,
        )
    }

    @Test
    fun `two parts of one name link the name in turn`() {
        val note = headNoteOf("Played under Verse, Verse", listOf("Verse" to PartJump.Lyrics(1), "Verse" to PartJump.Lyrics(2)))
        assertEquals(listOf(13 to PartJump.Lyrics(1), 20 to PartJump.Lyrics(2)), note.links.map { it.start to it.target })
    }

    @Test
    fun `a name the note does not hold is left unlinked`() {
        val note = headNoteOf("Played over the bars of Intro", listOf("Outro" to PartJump.Grid(0), "Intro" to PartJump.Grid(1)))
        assertEquals(listOf(HeadNoteLink(24, 29, "Intro", PartJump.Grid(1))), note.links)
    }
}
