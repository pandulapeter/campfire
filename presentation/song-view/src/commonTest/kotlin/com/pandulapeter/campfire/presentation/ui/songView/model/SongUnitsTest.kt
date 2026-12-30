/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView.model

import com.pandulapeter.campfire.presentation.ui.songView.grid.unitSections
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.CommentStyle
import com.pandulapeter.campfire.chordpro.model.GridToken
import com.pandulapeter.campfire.presentation.ui.chords.ChordCell
import com.pandulapeter.campfire.presentation.ui.chords.SelectedShape
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SongUnitsTest {

    @Test
    fun `every line of lyrics is a line and an empty line or a comment is none`() {
        val units = SongUnits.of(listOf(verseWithStanzas())) { true }
        assertContentEquals(intArrayOf(1, 0, 1, 1, 0, 1, 1), units.lineCount)
    }

    @Test
    fun `a cut after an empty line or in front of a comment falls between stanzas`() {
        val units = SongUnits.of(listOf(verseWithStanzas())) { true }
        assertContentEquals(booleanArrayOf(false, false, true, false, true, false, false), units.isStanzaBreakBefore)
    }

    @Test
    fun `a section that is not cut is one chunk of all of its lines`() {
        val units = SongUnits.of(listOf(verseWithStanzas())) { false }
        assertContentEquals(intArrayOf(5), units.lineCount)
        assertContentEquals(booleanArrayOf(false), units.isStanzaBreakBefore)
    }

    @Test
    fun `the card offering a backing is kept with what follows it`() {
        val units = SongUnits.of(listOf(RenderSection.BackingOffer(isPartial = false), verseWithStanzas())) { true }
        assertEquals(listOf(true, false), listOf(0, 1).map(units::isKeptWithNext))
        assertFalse(SongUnits.of(listOf(verseWithStanzas())) { true }.isKeptWithNext(0))
    }

    @Test
    fun `a folded section plays none of its lines`() {
        assertContentEquals(intArrayOf(5), SongUnits.of(listOf(verseWithStanzas())) { false }.playedLineCount)
        assertContentEquals(intArrayOf(0), SongUnits.of(listOf(verseWithStanzas()), isFolded = { true }) { false }.playedLineCount)
    }

    @Test
    fun `a folded section hides its lines and a folded run its own`() {
        val chorded = ChordProLine.Lyrics(text = "Chorded", chords = listOf(ChordProLine.Lyrics.Chord(position = 0, name = "C", isAnnotation = false)))
        val section = lines(SectionPart.Lines(listOf(lyrics("Before"), chorded, grid(), grid())))
        val runFoldKey = section.sectionItems.filterIsInstance<SectionItem.RunSlot>().first().runFoldKey
        fun hiddenRows(vararg folded: String, areChordsInline: Boolean = false) = hiddenRowsOf(section, folded.toSet(), areChordsInline)
        assertEquals(0, hiddenRows())
        assertEquals(4, hiddenRows(runFoldKey))
        assertEquals(8, hiddenRows(section.foldKey))
        assertEquals(6, hiddenRows(section.foldKey, areChordsInline = true))
    }

    @Test
    fun `the rows of chord diagrams are no lines`() {
        val chords = RenderSection.Chords(cells = List(3) { cell })
        val units = SongUnits.of(listOf(chords)) { true }
        assertContentEquals(intArrayOf(0, 0, 0), units.unitSections)
        assertContentEquals(intArrayOf(0, 0, 0), units.lineCount)
        assertContentEquals(booleanArrayOf(false, false, false), units.isStanzaBreakBefore)
    }

    @Test
    fun `the lines of a grid are no lines of lyrics but may still be cut between`() {
        val section = lines(
            SectionPart.Lines(listOf(lyrics("Before"), grid(), grid(), lyrics("After"))),
        )
        val units = SongUnits.of(listOf(section)) { true }
        assertContentEquals(intArrayOf(1, 0, 0, 1), units.lineCount)
        assertContentEquals(booleanArrayOf(false, true, true, true), units.isCuttableBefore)
        assertContentEquals(booleanArrayOf(false, false, false, false), units.isStanzaBreakBefore)
    }

    @Test
    fun `a run’s slot plays the lines it is given`() {
        val section = lines(SectionPart.Lines(listOf(lyrics("Before"), grid(), grid())))
        assertContentEquals(intArrayOf(1, 3, 3), SongUnits.of(listOf(section), runSlotLines = { 3 }) { true }.playedLineCount)
        assertContentEquals(intArrayOf(7), SongUnits.of(listOf(section), runSlotLines = { 3 }) { false }.playedLineCount)
    }

    @Test
    fun `every unit keeps its lines and the stanza break in front of it`() {
        val units = SongUnits.of(listOf(lines(SectionPart.Lines(listOf(lyrics("Intro")))), verseWithStanzas())) { true }
        assertContentEquals(intArrayOf(1, 1, 0, 1, 1, 0, 1, 1), units.lineCount)
        assertContentEquals(booleanArrayOf(false, false, false, true, false, true, false, false), units.isStanzaBreakBefore)
    }

    @Test
    fun `equal sections are told apart by the order they come in`() {
        val keys = sectionKeysOf(listOf(verseWithStanzas(), verseWithStanzas()))
        assertEquals(keys[0].hash, keys[1].hash)
        assertEquals(listOf(1, 2), keys.map { it.occurrence })
    }

    @Test
    fun `a section keeps its key whatever its lines say`() {
        val before = sectionKeysOf(listOf(verseWithStanzas()))
        val after = sectionKeysOf(listOf(lines(SectionPart.Lines(listOf(lyrics("Other"))))))
        assertEquals(before, after)
    }

    @Test
    fun `key changes keep their keys through a transposition`() {
        val before = sectionKeysOf(listOf(RenderSection.KeyChange(key = "C"), RenderSection.KeyChange(key = "C#")))
        val after = sectionKeysOf(listOf(RenderSection.KeyChange(key = "C#"), RenderSection.KeyChange(key = "D")))
        assertEquals(before, after)
    }

    @Test
    fun `a chunk is keyed by its section and its first item`() {
        val sections = listOf(verseWithStanzas())
        val units = SongUnits.of(sections) { true }
        val sectionKeys = sectionKeysOf(sections)
        assertEquals(units.itemRanges.map { UnitKey(section = sectionKeys[0], firstItem = it.first) }, unitKeysOf(units, sectionKeys))
    }

    @Test
    fun `a section on a card has a card for every piece it could be cut into`() {
        val sections = listOf(verseWithStanzas().copy(isOnCard = true), verseWithStanzas())
        val units = SongUnits.of(sections) { true }
        val sectionKeys = sectionKeysOf(sections)
        val cards = cardKeysOf(units, sectionKeys)
        assertTrue(cards.isNotEmpty())
        assertTrue(cards.all { it.section == sectionKeys[0] })
        assertEquals(cards.indices.toList(), cards.map { it.piece })
    }

    @Test
    fun `a picture and a tune are drawn and lines are not`() {
        val song = ChordProParser.parse("{start_of_verse}\n[G]One\n{end_of_verse}\n\n{image: staff.png}\n\n{start_of_abc}\nX:1\nK:C\nCDEF|\n{end_of_abc}")
        val labels = DefaultSectionLabels(
            verse = "Verse", chorus = "Chorus", bridge = "Bridge", tab = "Tab", grid = "Grid", abc = "ABC notation", lilyPond = "LilyPond",
            svg = "SVG", intro = "Intro", preChorus = "Pre-chorus", solo = "Solo", outro = "Outro",
        )
        val sections = song.toRenderSections(shouldShowChords = true, defaultLabels = labels, showsTiming = false)
        val units = SongUnits.of(sections) { true }
        val drawn = sections.indices.filter(units::isDrawn)
        assertEquals(2, drawn.size)
        assertFalse(sections.indexOfFirst { it is RenderSection.Lines } in drawn)
        assertTrue(sections.indexOfFirst { it is RenderSection.Image } in drawn)
    }

    private val cell = ChordCell(
        name = "G",
        tuning = ChordTuning.GUITAR,
        root = 7,
        selection = SelectedShape(null, SelectedShape.Source.DEFAULT),
    )

    private fun verseWithStanzas() = lines(
        SectionPart.Lines(listOf(lyrics("One"), ChordProLine.Blank, lyrics("Two"), lyrics("Three"))),
        RenderSection.Comment(text = "Slower", style = CommentStyle.ITALIC),
        SectionPart.Lines(listOf(lyrics("Four"), lyrics("Five"))),
    )

    private fun lines(vararg parts: SectionPart) = RenderSection.Lines(
        header = "Verse",
        foldKey = "verse#1",
        parts = parts.toList(),
        isOnCard = false,
    )

    private fun lyrics(text: String) = ChordProLine.Lyrics(text = text, chords = listOf(ChordProLine.Lyrics.Chord(position = 0, name = "G", isAnnotation = false)))

    private fun grid() = ChordProLine.Grid(tokens = listOf(GridToken.Bar("|"), GridToken.Chord("G"), GridToken.Bar("|")))
}
