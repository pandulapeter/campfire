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

import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import kotlin.test.Test
import kotlin.test.assertEquals

class SectionTimeSignatureOpeningTest {

    private val text = "{x_campfire_start_of_groove: label=\"Rock\" time=\"4/4\"}\n{x_campfire_track: kick: x . x .}\n" +
        "{start_of_grid: label=\"Verse\"}\n| C . |\n{end_of_grid}\n" +
        "{start_of_grid: label=\"Chorus\" x_campfire_backing=\"Rock\"}\n| F . |\n{end_of_grid}\n"

    @Test
    fun `a meter the section’s groove is not of picked and picked back keeps the groove and its style`() {
        var draft = text
        val merges = mutableListOf<Any?>()
        val edits = LaneEdits(readingOf = ::BackingDraftReading, onDraftChanged = { merge, change -> merges += merge; draft = change(draft) }, isInert = { false }, keepsGrooves = false)
        val opening = SectionTimeSignatureOpening(draft)
        edits.changeMerged(opening) { opening.picked(1, TimeSignature(3, 4)) { null } }
        assertEquals(emptySet(), BackingDraftReading(draft).playedSectionGrooves)
        edits.changeMerged(opening) { opening.picked(1, TimeSignature.COMMON_TIME) { null } }
        assertEquals(setOf("Rock"), BackingDraftReading(draft).playedSectionGrooves)
        assertEquals(listOf("Rock"), BackingDraftReading(draft).grooves.map { it.name })
        assertEquals(listOf<Any?>(opening, opening), merges)
    }

    @Test
    fun `the opening section’s meter is the song’s with its grooves refitted as the song’s meter pill refits them`() {
        val picked = SectionTimeSignatureOpening(text).picked(0, TimeSignature(3, 4)) { null }
        assertEquals(picked, BackingDraftText.withTimeSignature(text, TimeSignature(3, 4)))
        assertEquals(listOf(TimeSignature(3, 4)), BackingDraftReading(picked).grooves.map { TimeSignature(it.beats, it.unit) })
    }
}
