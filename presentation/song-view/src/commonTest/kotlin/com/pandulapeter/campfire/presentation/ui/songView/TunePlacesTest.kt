/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem
import com.pandulapeter.campfire.presentation.ui.songView.model.prepareSongLyrics
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

internal class TunePlacesTest {

    private val labels = DefaultSectionLabels(
        verse = "Verse",
        chorus = "Chorus",
        bridge = "Bridge",
        tab = "Tab",
        grid = "Grid",
        intro = "Intro",
        preChorus = "Pre-chorus",
        solo = "Solo",
        outro = "Outro",
        abc = "ABC",
        lilyPond = "LilyPond",
        svg = "SVG",
    )

    private val sections = prepareSongLyrics(song = ChordProParser.parse(SONG), shouldShowChords = true, labels = labels).sections
    private val tuneSection = sections.indexOfFirst { section -> section is RenderSection.Lines && section.sectionItems.any { (it as? SectionItem.RunSlot)?.tune != null } }
    private val tuneSlots = (sections[tuneSection] as RenderSection.Lines).sectionItems.withIndex().filter { (it.value as? SectionItem.RunSlot)?.tune != null }
    private val tune = (tuneSlots.first().value as SectionItem.RunSlot).tune!!

    /** One piece per item of each section, 100 pixels a piece, as a song cut into its lines is laid out. */
    private fun rows(tunes: Map<String, TunePlaces>) = SongRows(
        pieces = sections.flatMapIndexed { section, rendered ->
            val count = (rendered as? RenderSection.Lines)?.sectionItems?.size ?: 1
            List(count) { item -> section to item }
        }.mapIndexed { index, (section, item) -> SongPiece(start = index * 100, end = index * 100 + 100, section = section, items = item..item) },
        tunes = tunes,
    )

    @Test
    fun `each note is placed at the slot drawing its system and a system past the slots at the last`() {
        val systems = listOf(emptySet(), setOf(10, 11), setOf(20)) + List(tuneSlots.size) { setOf(100 + it) }
        val places = tunePlacesOf(sections, mapOf(tune to systems)).getValue(tune.text.trim())
        assertEquals(GridLinePlace(tuneSection, tuneSlots[0].index), places.first)
        assertEquals(GridLinePlace(tuneSection, tuneSlots[1].index), places.notes[11])
        assertEquals(GridLinePlace(tuneSection, tuneSlots[2].index), places.notes[20])
        assertEquals(GridLinePlace(tuneSection, tuneSlots.last().index), places.notes[100 + tuneSlots.size - 1])
    }

    @Test
    fun `the system heard is followed to its own piece`() {
        val rows = rows(tunePlacesOf(sections, mapOf(tune to listOf(emptySet(), setOf(10), setOf(20, 21)))))
        val heard = rows.pieceOf(BackingHeardLine.Tune(tune.text.trim(), setOf(21, 20)))
        assertEquals(tuneSlots[2].index..tuneSlots[2].index, heard?.items)
        assertEquals(tuneSection, heard?.section)
    }

    @Test
    fun `a tune drawn as its text is followed to its first piece and notes its staff does not draw to none`() {
        val asText = rows(tunePlacesOf(sections, emptyMap()))
        assertEquals(tuneSlots[0].index..tuneSlots[0].index, asText.pieceOf(BackingHeardLine.Tune(tune.text.trim(), setOf(20)))?.items)
        val engraved = rows(tunePlacesOf(sections, mapOf(tune to listOf(setOf(10)))))
        assertNull(engraved.pieceOf(BackingHeardLine.Tune(tune.text.trim(), setOf(99))))
        assertNull(engraved.pieceOf(BackingHeardLine.Tune("X:9", setOf(10))))
    }

    private companion object {
        val SONG = """
            {title: Tune}

            {start_of_verse}
            [G]Words
            {end_of_verse}

            {start_of_abc}
            X:1
            T:Long
            M:4/4
            L:1/4
            K:G
            GABc|dcBA|
            GABc|dcBA|
            {end_of_abc}
        """.trimIndent()
    }
}
