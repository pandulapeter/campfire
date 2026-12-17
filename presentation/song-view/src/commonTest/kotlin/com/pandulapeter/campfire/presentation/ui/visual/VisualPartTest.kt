/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import com.pandulapeter.campfire.chordpro.grid.ChordProBlockTimings
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.chart.SongChartParts
import com.pandulapeter.campfire.presentation.ui.chart.chordLaneOf
import com.pandulapeter.campfire.presentation.ui.chart.songChartPartsOf
import com.pandulapeter.campfire.presentation.ui.songLayout.DefaultSectionLabels
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class VisualPartTest {

    private val song = """
        {title: Song}

        {comment: Softly}
        {start_of_verse}
        [G]One [C]two
        {end_of_verse}

        {start_of_chorus}
        {x_campfire_over: Solo}
        [D]Five [E]six
        seven
        {end_of_chorus}

        {start_of_grid: Solo}
        | D | E |
        {end_of_grid}

        {start_of_tab}
        e|--0--|
        {end_of_tab}

        {chorus}

        {image: src="cover.png"}
        [Am]Eight
    """.trimIndent()

    @Test
    fun `a letter typed into a part leaves every other equal`() {
        val edited = song.replace("[G]One", "[G]Once")
        assertEquals(listOf(0), changedParts(song, edited))
    }

    @Test
    fun `a line added to a part leaves every other equal though it moves their lines`() {
        val edited = song.replace("[G]One [C]two\n", "[G]One [C]two\nthree\nfour\n")
        assertEquals(listOf(0), changedParts(song, edited))
    }

    @Test
    fun `a line taken out of a part leaves every other equal`() {
        assertEquals(listOf(1), changedParts(song, song.replace("\nseven\n", "\n")))
    }

    @Test
    fun `renaming a grid changes the part played over it which names it`() {
        val edited = song.replace("{start_of_grid: Solo}", "{start_of_grid: Bridge}")
        assertTrue(changedParts(song, edited).containsAll(listOf(1, 2)))
    }

    @Test
    fun `a part names its lines from its own first and its place turns them into the text’s`() {
        val read = read(song)
        val part = visualPartsOf(song).last()
        val place = PartPlace(part.block) { read.parts }
        val written = read.parts.last().songBlock
        assertEquals(0, part.songBlock.leadLine)
        assertEquals(written.lines.map { it.line }, part.songBlock.lines.map { place.textLineOf(it.line) })
        assertEquals(written.contents, part.songBlock.contents.map(place::textOf))
        assertTrue(place.holds(written.leadLine) && place.holds(written.lastLine))
        assertTrue(!place.holds(written.leadLine - 1) && !place.holds(written.lastLine + 1))
        val picture = part.songBlock.contents.filterIsInstance<SongBlockContent.Other>().single()
        assertEquals("{title: Song}\n{image: src=\"cover.png\"}", part.drawnContents?.textOf(picture))
        assertEquals("{image: src=\"cover.png\"}", part.drawnContents?.sourceOf(sourceLinesOf(part.songBlock, picture)))
    }

    @Test
    fun `only the part typed into is told what is typed in its own lines`() {
        val parts = read(song).parts
        val chorus = parts[1].songBlock
        val typing = VisualLineEditing()
        fun typed() = visualPartsOf(song).typedInto(parts, typing).map { it.typed }
        assertTrue(typed().all { it == null })
        typing.start(chorus.lines.first().line, caret = 2)
        assertEquals(chorus.lines.first().line - chorus.leadLine, typed()[1]?.line)
        assertEquals(1, typed().count { it != null })
        typing.startPending(PendingLine(block = 2, before = null))
        assertEquals(TypedInPart(line = null, pending = PendingLine(block = 2, before = null), source = null), typed()[2])
        assertEquals(1, typed().count { it != null })
        typing.startSource(parts[3].songBlock.firstLine, lineCount = 3)
        assertEquals(parts[3].songBlock.firstLine - parts[3].songBlock.leadLine, typed()[3]?.source)
    }

    @Test
    fun `typing started in a part’s own line is the song’s where the part stands now`() {
        val typing = VisualLineEditing()
        var parts = read(song).parts
        val editing = PartLineEditing(typing, PartPlace(block = 1) { parts }, readTyped = { null })
        editing.start(2, caret = 0)
        assertEquals(parts[1].songBlock.leadLine + 2, typing.line)
        parts = read(song.replace("{title: Song}", "{title: Song}\n{artist: Band}")).parts
        editing.startPending(PendingLine(block = 1, before = 2))
        assertEquals(parts[1].songBlock.leadLine + 2, typing.pending?.before)
    }

    @Test
    fun `a part between a chorus and the song’s end offers its repeat`() {
        assertEquals(listOf(false, false, true, true, true, true), visualPartsOf(song).map { it.isChorusOffered })
        assertNotEquals(true, visualPartsOf(song).first().isChangeOffered)
    }

    /** The parts of [before] that are not the same in [after], by their places. */
    private fun changedParts(before: String, after: String): List<Int> {
        val old = visualPartsOf(before)
        val new = visualPartsOf(after)
        assertEquals(old.size, new.size)
        return old.indices.filter { old[it] != new[it] }
    }

    private fun read(text: String): SongChartParts {
        val reading = BackingDraftReading(text)
        return songChartPartsOf(reading.blocks, chordLaneOf(text), reading.lyricSections, reading.song, LABELS, emptyList(), reading.gridNames, reading.tuneNames)
            .copy(blockTimings = ChordProBlockTimings.timingsOf(text))
    }

    private fun visualPartsOf(text: String): List<VisualPart> {
        val parts = read(text)
        return visualPartsOf(
            parts = parts,
            shownBlocks = parts.parts.map { it.block },
            song = BackingDraftReading(text).song,
            lane = chordLaneOf(text),
            isBackingShown = true,
            drawnContents = visualDrawnContentsOf(text, parts.parts.map { it.songBlock }, title = "Song", selectors = null),
        )
    }

    private companion object {
        val LABELS = DefaultSectionLabels(
            verse = "Verse", chorus = "Chorus", bridge = "Bridge", tab = "Tab", grid = "Grid", abc = "ABC", lilyPond = "LilyPond", svg = "SVG",
            intro = "Intro", preChorus = "Pre-chorus", solo = "Solo", outro = "Outro",
        )
    }
}
