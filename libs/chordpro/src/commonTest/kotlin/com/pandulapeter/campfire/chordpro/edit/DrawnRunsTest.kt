/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.ChordProSerializer
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockComments
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockItems
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockLines
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockTimings
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSectionTimings
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.DrawnRun
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.chordpro.model.drawnRun
import com.pandulapeter.campfire.chordpro.model.runMarks
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.chordpro.syntax.LyricMarkDirectives
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Strokes drawn on a tab, a grid, or notation, which stand right above its start line: read, written, merged, and carried by every edit. */
class DrawnRunsTest {

    private val circle = LyricMark(LyricMark.Tool.PEN, LyricMark.Color.RED, position = 0, path = listOf(0, 40, 12, 37), anchor = LyricMark.Anchor.LINE)
    private val cross = circle.copy(color = LyricMark.Color.BLUE)
    private val onWords = circle.copy(position = 2, anchor = LyricMark.Anchor.CHARACTER)

    private val song = """
        {title: Song}

        {start_of_verse}
        One little line
        {start_of_tab}
        e|--0--|
        B|--1--|
        {end_of_tab}
        Two of them
        {end_of_verse}

        {start_of_grid: Riff}
        | C . | G . |
        {end_of_grid}

        {start_of_abc}
        X:1
        K:C
        CDEF|
        {end_of_abc}

        {start_of_ly}
        c d e f
        {end_of_ly}
    """.trimIndent()

    private val tab = DrawnRun(DrawnRun.Kind.TAB, 0)
    private val grid = DrawnRun(DrawnRun.Kind.GRID, 0)
    private val tune = DrawnRun(DrawnRun.Kind.NOTATION, 0)
    private val score = DrawnRun(DrawnRun.Kind.NOTATION, 1)

    private val drawn = song.drawnOn(mapOf(tab to listOf(circle), grid to listOf(cross), tune to listOf(circle, cross), score to listOf(cross)))

    private fun String.drawnOn(marks: Map<DrawnRun, List<LyricMark>>): String {
        val starts = ChordProLyricMarks.drawnRunsOf(this)
        return ChordProLyricMarks.withMarks(this, marks.mapKeys { starts.getValue(it.key) })
    }

    private fun marksOf(song: ChordProSong) = song.blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }
        .filter { it.runMarks.isNotEmpty() }.associate { checkNotNull(it.drawnRun) to it.runMarks }

    private fun marksOf(text: String) = marksOf(ChordProParser.parse(text))

    /** The strokes of each run of [text], by the first line it holds, whatever number it has now. */
    private fun marksByFirstLine(text: String) = WrittenDrawnRun.allOf(text).associate { run ->
        text.lines()[run.lines.first()] to ChordProLyricMarks.marksIn(text)[run.start].orEmpty()
    }

    @Test
    fun `strokes on a run stand right above its start line and are read back from it alone`() {
        val expected = mapOf(tab to listOf(circle), grid to listOf(cross), tune to listOf(circle, cross), score to listOf(cross))
        assertEquals(expected, marksOf(drawn))
        assertTrue("{x_campfire_mark: tool=\"pen\" color=\"red\" line=\"0\" path=\"0 40 12 -3\"}\n{start_of_tab}" in drawn, drawn)
        assertEquals(song, drawn.lines().filterNot { "x_campfire_mark" in it }.joinToString("\n"))
        assertEquals(song, drawn.drawnOn(expected.mapValues { emptyList() }))
        assertEquals(marksOf(drawn), marksOf(ChordProSerializer.serialize(ChordProParser.parse(drawn))))
        assertEquals(marksOf(drawn).values.toList(), ChordProLyricMarks.marksIn(drawn).entries.sortedBy { it.key }.map { it.value })
    }

    @Test
    fun `strokes on a run are never those of a line of lyrics - nor the other way round`() {
        val both = "${lineOf(circle)}\n${lineOf(onWords)}\n"
        assertEquals(mapOf(tab to listOf(circle)), marksOf("$both{sot}\ne|-0-|\n{eot}\nOne"))
        assertEquals(mapOf(2 to listOf(onWords)), ChordProLyricMarks.marksIn("${both}One"))
        assertEquals("$both{sot}\ne|-0-|\n{eot}".replace(lineOf(circle) + "\n", ""), ChordProLyricMarks.withMarks("$both{sot}\ne|-0-|\n{eot}", mapOf(2 to emptyList())))
    }

    @Test
    fun `strokes parted from their run fall to no other`() {
        listOf("\n", "# a note\n", "{c: Softly}\n").forEach { between ->
            assertEquals(emptyMap(), marksOf("${lineOf(circle)}\n$between{sot}\ne|-0-|\n{eot}"), between)
        }
        val text = "${lineOf(circle)}\n{start_of_tab-ukulele}\nA|-0-|\n{end_of_tab}\n{start_of_tab-guitar}\ne|-0-|\n{end_of_tab}"
        assertEquals(emptyMap(), marksOf(ChordProConditionals.resolved(text, listOf("guitar"))))
        assertEquals(setOf(tab), marksOf(ChordProConditionals.resolved(text, listOf("ukulele"))).keys)
    }

    @Test
    fun `a hidden grid is not drawn on and keeps the strokes it has`() {
        val hidden = ChordProGridSections.withHidden(drawn, environment = 0, isHidden = true)
        assertTrue(grid !in ChordProLyricMarks.drawnRunsOf(hidden))
        assertTrue(ChordProLyricMarks.drawnRunsOf(hidden).getValue(tab) in ChordProLyricMarks.marksIn(hidden))
        assertEquals(3, ChordProLyricMarks.marksIn(hidden).size)
        assertEquals(drawn, ChordProGridSections.withHidden(hidden, environment = 0, isHidden = false))
    }

    @Test
    fun `strokes drawn on a run land on it where it is now`() {
        val starts = ChordProLyricMarks.drawnRunsOf(song)
        val marks = mapOf(starts.getValue(tab) to listOf(circle), starts.getValue(grid) to listOf(cross))
        fun movedTo(current: String) = marksByFirstLine(ChordProLyricMarks.withMarksMoved(song, current, marks.keys) { line, there, _ -> there + marks.getValue(line) })
        val before = "{start_of_tab}\ne|--7--|\nB|--8--|\n{end_of_tab}\n\n"
        val shifted = movedTo(song.replace("{start_of_verse}", before + "{start_of_verse}"))
        assertEquals(listOf(circle), shifted["e|--0--|"])
        assertEquals(emptyList(), shifted["e|--7--|"])
        assertEquals(listOf(cross), shifted["| C . | G . |"])
        // Moved to another key, no line of it is as it was.
        val transposed = movedTo(ChordProTransposer.transposeText(song, 2))
        assertEquals(listOf(circle), transposed["e|--2--|"])
        assertEquals(listOf(cross), transposed["| D . | A . |"])
        val without = movedTo(song.replace("{start_of_tab}\ne|--0--|\nB|--1--|\n{end_of_tab}\n", ""))
        assertEquals(listOf(listOf(cross), emptyList(), emptyList()), without.values.toList())
    }

    @Test
    fun `strokes stay on their tune as it changes places with one much like it`() {
        fun tune(notes: String) = "{start_of_abc}\nX:1\nK:C\nL:1/4\n$notes|\n{end_of_abc}"
        val text = "${tune("CDEF")}\n\n${tune("GABc")}"
        val moved = ChordProLyricMarks.withMarksMoved(text, "${tune("GABc")}\n\n${tune("CDEF")}", setOf(0)) { _, _, _ -> listOf(circle) }
        assertEquals("${tune("GABc")}\n\n${lineOf(circle)}\n${tune("CDEF")}", moved)
    }

    @Test
    fun `strokes above a run are its own though the tab before it is left open or hides itself`() {
        listOf("{sot}\ne|-0-|", "{sot}\n{x_campfire_hidden}\ne|-0-|", "{x_campfire_hidden}").forEach { before ->
            val text = "$before\n{start_of_abc}\nX:1\n{end_of_abc}"
            val start = text.lines().indexOf("{start_of_abc}")
            val drawn = ChordProLyricMarks.withMarks(text, mapOf(start to listOf(circle)))
            assertEquals(mapOf(tune to listOf(circle)), marksOf(drawn), drawn)
            assertEquals(mapOf(start + 1 to listOf(circle)), ChordProLyricMarks.marksIn(drawn), drawn)
        }
        assertEquals(setOf(tab), ChordProLyricMarks.drawnRunsOf("{sot}\n{x_campfire_hidden}\ne|-0-|\n{eot}").keys)
    }

    @Test
    fun `strokes keep to their run through every edit of the text around it`() {
        val expected = marksByFirstLine(drawn)
        val verse = ChordProSongBlocks.blocksOf(drawn).first()
        val notation = ChordProSongBlocks.blocksOf(drawn).indexOfFirst { it.environment == "abc" }
        val tabLine = ChordProLyricMarks.drawnRunsOf(drawn).getValue(tab)
        val tabItem = verse.contents.filterIsInstance<SongBlockContent.Other>().single()
        assertEquals(tabLine, tabItem.line)
        val edits = mapOf(
            "prettified" to ChordProPrettifier.prettify(drawn.replace("\n\n", "\n")),
            "a line added before the tab" to ChordProBlockLines.withLinesAdded(drawn, block = 0, before = tabLine, lines = listOf("New"), isChordPro = false)?.text,
            "a line removed" to ChordProBlockLines.withLineRemoved(drawn, block = 0, line = 0)?.text,
            "the tab moved up" to ChordProBlockItems.withItemMoved(drawn, tabItem.line..tabItem.lastLine, isUp = true)?.text,
            "the tab moved down" to ChordProBlockItems.withItemMoved(drawn, tabItem.line..tabItem.lastLine, isUp = false)?.text,
            "a line moved past the tab" to ChordProBlockItems.withItemMoved(drawn, verse.lines.last().line..verse.lines.last().lastLine, isUp = true)?.text,
            "the verse moved" to ChordProSongBlocks.withBlockMoved(drawn, block = 0, offset = 2),
            "the tune moved" to ChordProSongBlocks.withBlockMoved(drawn, block = notation, offset = -1),
            "the tune in a tempo of its own" to ChordProBlockTimings.withTempo(drawn, notation, "90", "120"),
            "the grid in a tempo of its own" to ChordProSectionTimings.withTempo(drawn, environment = 0, "90", "120"),
            "the grid renamed" to ChordProGridSections.withLabel(drawn, environment = 0, "Intro"),
            "a comment first in the verse" to ChordProBlockComments.withCommentAdded(drawn, block = 0, after = -1, words = "Softly")?.text,
        )
        edits.forEach { (name, text) -> assertEquals(expected, marksByFirstLine(assertNotNull(text, name)), "$name:\n$text") }
        assertTrue("{start_of_abc}" in ChordProSongBlocks.blocksOf(drawn)[notation].let { drawn.lines()[it.startLine] })
    }

    @Test
    fun `what is written at the end of the header goes above the strokes on the song’s first line`() {
        val style = "{start_of_x_campfire_style: Mine}\n{end_of_x_campfire_style}"
        listOf("{sot}\ne|-0-|\n{eot}" to circle, "One little line" to onWords).forEach { (first, mark) ->
            val strokes = "${lineOf(mark)}\n$first"
            val text = "{title: Song}\n\n$strokes"
            val definition = ChordProHeader.insertDefinition(text, "{define: X base-fret 1 frets 0 0 0 0 0 0}")
            mapOf(
                "a style for the song" to ChordProBacking.withStyleName(text, "rock"),
                "a chord definition" to text.replaceRange(definition.offset, definition.offset, definition.text),
                "a style of its own" to ChordProBacking.withStyle(text, BackingStyle(name = "Mine", tracks = emptyList())),
                "a style moved up" to ChordProPrettifier.prettify("$text\n\n$style"),
            ).forEach { (name, edited) ->
                assertTrue(strokes in edited, "$name:\n$edited")
                assertTrue(edited.length > text.length, name)
            }
        }
    }

    @Test
    fun `a run taken out or copied takes its strokes with it`() {
        val tabItem = ChordProSongBlocks.blocksOf(drawn).first().contents.filterIsInstance<SongBlockContent.Other>().single()
        val without = assertNotNull(ChordProBlockItems.withItemRemoved(drawn, tabItem.line..tabItem.lastLine))
        assertEquals(marksByFirstLine(drawn) - "e|--0--|", marksByFirstLine(without))
        assertEquals(4, without.lines().count { "x_campfire_mark" in it })
        val notation = ChordProSongBlocks.blocksOf(drawn).indexOfFirst { it.environment == "abc" }
        assertEquals(3, ChordProSongBlocks.withBlockRemoved(drawn, notation).lines().count { "x_campfire_mark" in it })
        assertEquals(7, ChordProSongBlocks.withBlockDuplicated(drawn, notation).lines().count { "x_campfire_mark" in it })
        assertEquals(6, ChordProGridSections.withSectionDuplicated(drawn, environment = 0).lines().count { "x_campfire_mark" in it })
        val twoGrids = ChordProGridSections.withSectionDuplicated(song, environment = 0).drawnOn(mapOf(grid to listOf(circle)))
        assertEquals(0, ChordProGridSections.withSectionRemoved(twoGrids, environment = 0).lines().count { "x_campfire_mark" in it })
        assertEquals(mapOf(grid.copy(index = 1) to listOf(circle)), marksOf(ChordProGridSections.withSectionMoved(twoGrids, environment = 0, offset = 1)))
    }

    @Test
    fun `notation right under a paragraph takes its strokes and not the paragraph`() {
        val text = "One\n${lineOf(circle)}\n{start_of_abc}\nX:1\nK:C\nCDEF|\n{end_of_abc}\n\nTwo"
        val moved = ChordProSongBlocks.withBlockMoved(text, block = 0, offset = 1)
        assertEquals(marksOf(text), marksOf(moved), moved)
        assertEquals(text.lines().size, ChordProSongBlocks.blocksOf(text).sumOf { it.lastLine - it.leadLine + 1 } + 1)
    }

    @Test
    fun `a private comment above notation drawn on stays with it as the part before it is removed`() {
        val text = "One\n# note\n${lineOf(circle)}\n{start_of_abc}\nX:1\n{end_of_abc}"
        assertEquals(text.removePrefix("One\n"), ChordProSongBlocks.withBlockRemoved(text, block = 0))
    }

    @Test
    fun `strokes stay on a run moved to another key`() {
        assertEquals(marksOf(drawn), marksOf(ChordProTransposer.transpose(ChordProParser.parse(drawn), 3)))
        assertEquals(marksOf(drawn), marksOf(ChordProTransposer.transposeText(drawn, 3)))
    }

    private fun onNote(position: Int, to: Int? = null) = circle.copy(position = position, anchor = LyricMark.Anchor.NOTE, reach = to?.let { LyricMark.Reach(it, 400) })

    private fun onBar(position: Int) = circle.copy(position = position, anchor = LyricMark.Anchor.BAR)

    @Test
    fun `a stroke says which note or bar or line it hangs from and one that says none is no stroke`() {
        listOf(onNote(12) to "note=\"12\" path", onNote(3, to = 9) to "note=\"3\" to=\"9\" span=\"400\" path", onBar(4) to "bar=\"4\" path", circle to "line=\"0\" path").forEach { (mark, written) ->
            assertTrue(written in lineOf(mark), lineOf(mark))
            assertEquals(mapOf(tab to listOf(mark)), marksOf("${lineOf(mark)}\n{sot}\ne|-0-|\n{eot}"))
        }
        val unknown = "{x_campfire_mark: tool=\"pen\" color=\"red\" page=\"2\" path=\"0 0\"}\n{sot}\ne|-0-|\n{eot}"
        assertEquals(emptyMap(), marksOf(unknown))
        assertEquals("${lineOf(circle)}\n$unknown", ChordProLyricMarks.withMarks(unknown, mapOf(1 to listOf(circle))).lines().let { listOf(it[1], it[0]) + it.drop(2) }.joinToString("\n"))
    }

    @Test
    fun `the notes of a tune are counted in every voice and rests and grace notes and words are none`() {
        val tune = "X:1\nT:A song\nK:C\n%%begintext\nABC\n%%endtext\nV:1\n\"Am\"C z ^D [CEG]2 | {a}!trill!e4 % cde\n[V:2] C, x B,"
        assertEquals("CD[eCB", DrawnRunPlaces.tuneNotesOf(tune).joinToString("") { tune[it].toString() })
    }

    @Test
    fun `strokes stay on their notes and bars and lines through an editing of the run`() {
        val text = listOf(
            lineOf(onNote(1)), lineOf(onNote(2, to = 3)), "{sot}", "e|-0-1-|-2-3-|", "B|-----|-----|", "{eot}", "",
            lineOf(onBar(1)), "{sog}", "| C . | G . |", "| Am . | F . |", "{eog}", "",
            lineOf(onNote(3)), "{start_of_abc}", "X:1", "K:C", "CDEF|", "{end_of_abc}", "",
            lineOf(circle.copy(position = 1)), "{start_of_ly}", "c d", "e f", "{end_of_ly}",
        ).joinToString("\n")
        val edits = listOf(
            "e|-0-1-|-2-3-|\nB|-----|-----|" to "e|-5-|-0-1-|-2-3-|\nB|---|-----|-----|",
            "| C . | G . |" to "| Dm . | C . | G . |",
            "CDEF|" to "GG|CDEF|",
            "c d\n" to "a b\nc d\n",
        )
        val edited = edits.fold("{artist: Someone}\n$text") { current, (from, to) -> current.replace(from, to) }
        val kept = kept(text, edited)
        val strokes = kept.lines().filter { "x_campfire_mark" in it }
        assertEquals(listOf(onNote(2), onNote(3, to = 4), onBar(2), onNote(5), circle.copy(position = 2)).map(::lineOf), strokes)
        assertEquals("{artist: Someone}\n$text", kept(kept, edits.fold(kept) { current, (from, to) -> current.replace(to, from) }))
    }

    @Test
    fun `strokes stay where they are as the notes around them are changed in place or their own line is edited`() {
        val text = "${lineOf(onNote(1))}\n{sot}\ne|-0-1-|-2-3-|\n{eot}"
        listOf(
            text.replace("-0-1-|-2-3-", "-2-3-|-4-5-"),
            text.replace("e|-0-1-|-2-3-|", "e|-0---1---|-2-3-|"),
            "{artist: Someone}\n\n$text",
            text.replace("note=\"1\"", "note=\"3\"").replace("e|-0-", "e|-7-0-"),
            "$text\n\n{sot}\ne|-9-|\n{eot}",
        ).forEach { assertEquals(it, kept(text, it)) }
        val without = text.replace("e|-0-1-|", "e|-0---|")
        assertEquals(without.replace("note=\"1\"", "note=\"0\""), kept(text, without))
    }

    @Test
    fun `a stroke keeps what a later version wrote of it as its note moves`() {
        val stroke = "{x_campfire_mark: tool=\"pen\" color=\"red\" width=\"3\" note=\"0\" path=\"0 0\"}"
        val text = "$stroke\n{sot}\ne|-0-1-|\n{eot}"
        val edited = text.replace("e|", "e|-9-")
        assertEquals(edited.replace("note=\"0\"", "note=\"1\""), kept(text, edited))
    }

    @Test
    fun `an editing that adds as many notes as it takes out moves the strokes with their notes`() {
        val text = "${lineOf(onNote(1))}\n{sot}\ne|-0-1-2-3-|\n{eot}"
        assertEquals("${lineOf(onNote(2))}\n{sot}\ne|-9-0-1-2-|\n{eot}", kept(text, text.replace("-0-1-2-3-", "-9-0-1-2-")))
        val long = (0..2000).joinToString("-") { "${it % 23}" }
        val whole = "${lineOf(onNote(1500))}\n{sot}\ne|$long|\n{eot}"
        val edited = whole.replace("e|", "e|-9-9-|-")
        assertEquals(edited.replace("note=\"1500\"", "note=\"1502\""), kept(whole, edited))
    }

    @Test
    fun `strokes brought back by an undo or never renumbered are moved from the text they were right in`() {
        val opened = "${lineOf(onNote(1))}\n{sot}\ne|-0-1-|\n{eot}"
        val typed = opened.replace("e|", "e|-7-8-|")
        val saved = kept(opened, typed)
        assertEquals("${lineOf(onNote(3))}\n{sot}\ne|-7-8-|-0-1-|\n{eot}", saved)
        assertEquals(saved, ChordProLyricMarks.withRunMarksKept(listOf(saved, opened), typed))
        assertEquals(opened, ChordProLyricMarks.withRunMarksKept(listOf(saved, opened), opened))
        assertEquals(saved.replace("e|", "e|-5-").replace("note=\"3\"", "note=\"4\""), ChordProLyricMarks.withRunMarksKept(listOf(saved, opened), typed.replace("e|", "e|-5-")))
    }

    @Test
    fun `a copy of a tab edited keeps its strokes on their notes and so does a hidden grid`() {
        val tab = "${lineOf(onNote(1))}\n{sot}\ne|-0-1-|\n{eot}"
        val moved = "${lineOf(onNote(2))}\n{sot}\ne|-7-0-1-|\n{eot}"
        val unmoved = moved.replace("note=\"2\"", "note=\"1\"")
        assertEquals("$tab\n\n$moved", kept(tab, "$tab\n\n$unmoved"))
        assertEquals("$moved\n\n$tab", kept(tab, "$unmoved\n\n$tab"))
        val hidden = "${lineOf(onBar(1))}\n{sog}\n{x_campfire_hidden}\n| C | G |\n{eog}"
        assertEquals("${lineOf(onBar(2))}\n{sog}\n| Am | C | G |\n{eog}", kept(hidden, hidden.replace("| C", "| Am | C").replace("{x_campfire_hidden}\n", "")))
    }

    @Test
    fun `a file’s line breaks and a tab for an instrument are kept as its strokes move`() {
        val text = "${lineOf(onNote(1))}\r\n{start_of_tab-guitar}\r\ne|-0-1-|\r\n{end_of_tab-guitar}\r\n"
        assertEquals(text.replace("e|", "e|-7-").replace("note=\"1\"", "note=\"2\""), kept(text, text.replace("e|", "e|-7-")))
    }

    @Test
    fun `the notes of a tab are the same ones with string names of any width and on another instrument`() {
        fun notes(vararg lines: String) = DrawnRunPlaces.tabNotesOf(lines.toList()).map { note -> note.frets.map { lines[it.line].substring(it.columns) } }
        assertEquals(listOf(listOf("0", "2"), listOf("11", "3")), notes("e|-0-11-|", "F#|-2-3--|"))
        assertEquals(notes("e |-0-11-|", "F#|-2-3--|"), notes("e|-0-11-|", "F#|-2-3--|"))
        val tab = "{sot}\ne|-0-3-|\nB|-1--1|\nG|-0-0-|\nD|-2-0-|\nA|-3---|\nE|-----|\n{eot}"
        fun count(song: ChordProSong) = DrawnRunPlaces.piecesIn(song.blocks).values.single().sumOf(DrawnRunPlaces::countIn)
        val song = ChordProParser.parse(tab)
        assertEquals(count(song), count(ChordProTransposer.transpose(song, 3)))
    }

    @Test
    fun `counting the notes of a long tab and of a tune of open brackets takes time in proportion to it`() {
        fun linesOf(text: String) = DrawnRunPlaces.piecesIn(ChordProParser.parse(text).blocks).values.single()
        assertTakesTimeInProportion(wholeSize = 6400, inputOf = { linesOf("{sot}\ne|${"-0-1-|".repeat(it)}\nB|${"-0-1-|".repeat(it)}\n{eot}") }) { DrawnRunPlaces.movedBetween(it, it.map { piece -> piece.dropLast(1) }) }
        assertTakesTimeInProportion(wholeSize = 6400, inputOf = { linesOf("{start_of_abc}\nX:1\nK:C\n${"[CEG\n".repeat(it)}{end_of_abc}") }) { DrawnRunPlaces.movedBetween(it, it) }
    }

    @Test
    fun `strokes drawn on a run edited meanwhile go on the notes they were drawn on`() {
        val text = "{sot}\ne|-0-1-|\nB|-----|\n{eot}"
        val current = "{sot}\ne|-7-0-1-|\nB|-------|\n{eot}"
        val merged = ChordProLyricMarks.withMarksMoved(text, current, setOf(0)) { _, there, moved -> there + moved(onNote(1)) }
        assertEquals("${lineOf(onNote(2))}\n$current", merged)
    }

    private fun lineOf(mark: LyricMark) = LyricMarkDirectives.lineOf(mark)

    private fun kept(before: String, text: String) = ChordProLyricMarks.withRunMarksKept(listOf(before), text)
}
