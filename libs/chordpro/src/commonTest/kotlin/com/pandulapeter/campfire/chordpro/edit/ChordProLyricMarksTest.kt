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
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.LyricMark
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Strokes drawn on a song's lines: read from its text, written into it, and kept on their lines by other edits. */
class ChordProLyricMarksTest {

    private val circle = LyricMark(LyricMark.Tool.PEN, LyricMark.Color.RED, position = 3, path = listOf(0, -40, 12, -37, 10, 5))
    private val highlight = LyricMark(LyricMark.Tool.HIGHLIGHTER, LyricMark.Color.YELLOW, position = 0, path = listOf(0, -20, 300, -20))

    private fun marksOf(text: String) = ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Section>()
        .flatMap { it.lines }.filterIsInstance<ChordProLine.Lyrics>().associate { it.text to it.marks }

    @Test
    fun `strokes written on a line are read back from it alone`() {
        val text = "{title: Song}\n\n{sov}\n[G]One two\nThree four\n{eov}\n"
        val drawn = ChordProLyricMarks.withMarks(text, mapOf(4 to listOf(circle, highlight)))
        assertEquals(mapOf("One two" to emptyList(), "Three four" to listOf(circle, highlight)), marksOf(drawn))
        assertTrue("{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"3\" path=\"0 -40 12 3 -2 42\"}" in drawn)
    }

    @Test
    fun `taking every stroke off gives the text back as it was - whatever its line breaks`() {
        listOf("\n", "\r\n", "\r").forEach { lineBreak ->
            val text = listOf("{title: Song}", "", "One", "Two", "", "Three").joinToString(lineBreak)
            val drawn = ChordProLyricMarks.withMarks(text, mapOf(2 to listOf(circle), 5 to listOf(highlight)))
            assertEquals(listOf(circle), marksOf(drawn)["One"])
            assertEquals(listOf(highlight), marksOf(drawn)["Three"])
            assertEquals(text, ChordProLyricMarks.withMarks(drawn, mapOf(3 to emptyList(), 7 to emptyList())))
        }
    }

    @Test
    fun `a text without its strokes is the one nothing was drawn on - whatever its line breaks`() {
        listOf("\n", "\r\n", "\r").forEach { lineBreak ->
            val text = listOf("{title: Song}", "", "One", "Two", "", "Three", "").joinToString(lineBreak)
            val drawn = ChordProLyricMarks.withMarks(text, mapOf(2 to listOf(circle, highlight), 5 to listOf(highlight)))
            assertTrue(ChordProLyricMarks.hasMarks(drawn))
            assertEquals(text, ChordProLyricMarks.withoutMarks(drawn))
            assertFalse(ChordProLyricMarks.hasMarks(text))
            assertEquals(text, ChordProLyricMarks.withoutMarks(text))
        }
    }

    @Test
    fun `strokes on no line and of a later version and over several lines are taken out too`() {
        val text = "One\n{x_campfire_mark: tool=\"brush\" at=\"0\"}\n{ X_Campfire_Mark: tool=\"pen\" \\\n at=\"3\" path=\"0 0\"}\n\n{comment: x_campfire_mark}\n${lineOf(circle)}"
        assertTrue(ChordProLyricMarks.hasMarks(text))
        assertEquals("One\n\n{comment: x_campfire_mark}", ChordProLyricMarks.withoutMarks(text))
    }

    @Test
    fun `strokes given as they stand change no byte`() {
        val text = "{x_campfire_mark:  path='0 -40 12 3 -2 42' at=3 color=RED tool=pen}\nOne"
        assertEquals(text, ChordProLyricMarks.withMarks(text, mapOf(1 to listOf(circle))))
    }

    @Test
    fun `a line that says no stroke draws nothing and is marked in the editor`() {
        listOf("tool=\"pen\" at=\"0\" path=\"1\"", "tool=\"pen\" at=\"0\" path=\"a b\"", "tool=\"brush\" at=\"0\" path=\"0 0\"", "tool=\"pen\" at=\"-1\" path=\"0 0\"").forEach { value ->
            val line = "{x_campfire_mark: $value}"
            assertEquals(emptyList(), marksOf("$line\nOne")["One"])
            assertTrue(ChordProHighlighter.tokenize("$line\nOne").any { it.type == ChordProHighlighter.TokenType.INVALID }, value)
        }
    }

    @Test
    fun `decimal numbers are read rounded - each point where the steps to it add up to`() {
        val expected = listOf(circle.copy(position = 3, path = listOf(0, -40, 1, -39, 1, -39)))
        listOf("at=\"2.6\" path=\"0.2 -40.4 .4 1.0 0.4 +0.1\"", "at=3.0 path='0.2 -40.4 .4 1. 0.4 0.1'").forEach { value ->
            assertEquals(expected, marksOf("{x_campfire_mark: tool=\"pen\" color=\"red\" $value}\nOne two")["One two"], value)
        }
        val along = "{x_campfire_mark: tool=\"pen\" at=\"0.0\" to=\"5.4\" span=\"-99.6\" path=\"0 0\"}"
        assertEquals(LyricMark.Reach(5, -100), marksOf("$along\nOne two").getValue("One two").single().reach)
        listOf("at=\"1e1\" path=\"0 0\"", "at=\"0\" path=\"0 NaN\"", "at=\"0\" path=\"0 1.2.3\"", "at=\"-0.6\" path=\"0 0\"", "at=\"0\" path=\". 0\"", "at=\"0\" path=\"1f 0\"").forEach { value ->
            assertEquals(emptyList(), marksOf("{x_campfire_mark: tool=\"pen\" $value}\nOne")["One"], value)
        }
    }

    @Test
    fun `strokes whose line is gone are not drawn on the next section`() {
        assertEquals(emptyList(), marksOf("{sov}\n${lineOf(circle)}\n{eov}\n{sov}\nOne\n{eov}")["One"])
        assertEquals(emptyList(), marksOf("One\n${lineOf(circle)}\n\nTwo")["Two"])
    }

    @Test
    fun `strokes parted from their line by a directive are still on it - unless their section ends there`() {
        val stroke = lineOf(circle)
        val cuts = listOf("{tempo: 90}", "{time: 3/4}", "{key: A}", "{c: Softly}", "{ci: Softly}", "{highlight: Softly}", "{image: a.png}", "{transpose: 2}", "{new_page}", "{colb}", "{chord: Am}")
        (cuts + (cuts.joinToString("\n")) + "{tempo: 90}\n{tempo: 120}").forEach { cut ->
            listOf("{key: G}\n{tempo: 120}\n{time: 4/4}\n{sov}\nOne\n$stroke\n$cut\n\nTwo\n{eov}", "One\n$stroke\n$cut\nTwo").forEach { text ->
                val line = text.lines().indexOf("Two")
                assertEquals(listOf(circle), marksOf(text)["Two"], text)
                assertEquals(mapOf(line to listOf(circle)), ChordProLyricMarks.marksIn(text), text)
                assertEquals(listOf(circle), ChordProSongBlocks.blocksOf(text).flatMap { it.lines }.single { it.line == line }.lyrics?.marks, text)
            }
            val ended = "{sov}\nOne\n$stroke\n$cut\n{eov}\n{sov}\nTwo\n{eov}"
            assertEquals(emptyList(), marksOf(ended)["Two"], ended)
            assertEquals(emptyMap(), ChordProLyricMarks.marksIn(ended), ended)
        }
    }

    @Test
    fun `strokes keep to their line when the song is transposed - prettified - or given a tag`() {
        val text = ChordProLyricMarks.withMarks("{title: Song}\n{key: G}\n[G]One\n[C]Two", mapOf(2 to listOf(circle), 3 to listOf(highlight)))
        val expected = mapOf("One" to listOf(circle), "Two" to listOf(highlight))
        listOf(
            ChordProTransposer.transposeText(text, 2),
            ChordProPrettifier.prettify(text),
            ChordProTags.addTag(text, "Folk"),
        ).forEach { assertEquals(expected, marksOf(it), it) }
        assertEquals(ChordProPrettifier.prettify(text), ChordProPrettifier.prettify(ChordProPrettifier.prettify(text)))
    }

    @Test
    fun `a part moved takes the strokes on its first line with it`() {
        val text = ChordProLyricMarks.withMarks("One\n\nTwo\n\nThree", mapOf(0 to listOf(circle), 2 to listOf(highlight)))
        val moved = ChordProSongBlocks.withBlockMoved(text, block = 0, offset = 1)
        assertEquals(mapOf("Two" to listOf(highlight), "One" to listOf(circle), "Three" to emptyList()), marksOf(moved))
    }

    @Test
    fun `every piece of a section names the lines of lyrics from it on - a recall those of the chorus it repeats`() {
        val text = "{soc}\n[G]One\n{c: Softly}\n${lineOf(circle)}\nTwo\n{eoc}\n\n{sot}\ne|-0-|\n{eot}\nThree\n\n{chorus}"
        val lines = ChordProLyricMarks.lyricLinesOf(text).mapValues { (_, lines) -> lines.map { it.line } }
        val song = ChordProParser.parse(text)
        val recall = song.blocks.indexOfFirst { it is ChordProBlock.ChorusRecall }
        assertEquals(listOf(1, 4), lines[0])
        assertEquals(listOf(1, 4), lines[recall])
        assertEquals(listOf(4), lines[song.blocks.indexOfLast { it is ChordProBlock.Section && it.isContinuation }])
        assertEquals(setOf(listOf(1, 4), listOf(4), listOf(10)), lines.values.toSet())
    }

    @Test
    fun `strokes drawn on a text changed meanwhile land on their lines where those are now`() {
        val drawn = mapOf(1 to listOf(circle), 2 to listOf(highlight))
        val moved = ChordProLyricMarks.withMarksMoved("One\nTwo\nThree", "{title: Song}\n\nOne\nTwo\nFour", drawn.keys) { line, _, _ -> drawn.getValue(line) }
        assertEquals(mapOf("One" to emptyList(), "Two" to listOf(circle), "Four" to emptyList()), marksOf(moved))
    }

    @Test
    fun `strokes on one of several equal lines stay on it however many strokes stand above the others`() {
        val text = "La\nLa\nLa\nLa"
        val drawn = ChordProLyricMarks.withMarks(text, mapOf(0 to List(5) { circle }))
        val moved = ChordProLyricMarks.withMarksMoved(text, drawn, setOf(1)) { _, there, _ -> there + highlight }
        val strokes = ChordProParser.parse(moved).blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }.filterIsInstance<ChordProLine.Lyrics>().map { it.marks.size }
        assertEquals(listOf(5, 1, 0, 0), strokes)
    }

    @Test
    fun `a stroke along the words is read back with the words it goes from and to`() {
        val along = highlight.copy(position = 4, reach = LyricMark.Reach(position = 7, distance = 163))
        val drawn = ChordProLyricMarks.withMarks("One two", mapOf(0 to listOf(along)))
        assertTrue("at=\"4\" to=\"7\" span=\"163\"" in drawn, drawn)
        assertEquals(listOf(along), marksOf(drawn)["One two"])
        listOf(" span=\"163\"", " to=\"7\"").forEach { part -> assertEquals(listOf(along.copy(reach = null)), marksOf(drawn.replace(part, ""))["One two"]) }
    }

    @Test
    fun `strokes a later version drew are kept as written while others on their line come and go`() {
        val later = listOf(
            "{x_campfire_mark: tool=\"stamp\" at=\"2\" shape=\"star\"}",
            "{x_campfire_mark: tool=\"pen\" color=\"violet\" width=\"3\" at=\"3\" path=\"0 -40 12 3 -2 42\"}",
        )
        val text = (later + "One").joinToString("\n")
        val drawn = ChordProLyricMarks.withMarks(text, mapOf(2 to listOf(circle, highlight)))
        assertEquals((later + lineOf(highlight) + "One").joinToString("\n"), drawn)
        assertEquals("${later.first()}\nOne", ChordProLyricMarks.withMarks(drawn, mapOf(3 to emptyList())))
    }

    @Test
    fun `strokes on equal lines all stay on their own as lines come before them`() {
        val text = "One\nLa\nTwo\nLa\nThree"
        val drawn = mapOf(1 to listOf(circle), 3 to listOf(highlight))
        val current = "{artist: Somebody}\n{album: Something}\n\n$text\nLa"
        val moved = ChordProLyricMarks.withMarksMoved(text, current, drawn.keys) { line, _, _ -> drawn.getValue(line) }
        assertEquals(ChordProLyricMarks.withMarks(current, mapOf(4 to listOf(circle), 6 to listOf(highlight))), moved)
    }

    @Test
    fun `strokes stay on a line whose chords changed meanwhile`() {
        val text = "{key: G}\n[G]One [C]two\nThree"
        val moved = ChordProLyricMarks.withMarksMoved(text, ChordProTransposer.transposeText(text, 2), setOf(1)) { _, _, _ -> listOf(circle) }
        assertEquals(mapOf("One two" to listOf(circle), "Three" to emptyList()), marksOf(moved))
    }

    @Test
    fun `strokes go with their part as it changes places - and with a line taken out rather than onto an equal one drawn on too`() {
        val text = "{sov}\nOne\nTwo\n{eov}\n\n{soc}\nLa\n{eoc}\n\n{sob}\nLa\n{eob}"
        val drawn = mapOf(1 to listOf(circle), 6 to listOf(circle), 10 to listOf(highlight))
        val swapped = "{soc}\nLa\n{eoc}\n\n{sov}\nOne\nTwo\n{eov}\n\n{sob}\nLa\n{eob}"
        assertEquals(
            ChordProLyricMarks.withMarks(swapped, mapOf(1 to listOf(circle), 5 to listOf(circle), 10 to listOf(highlight))),
            ChordProLyricMarks.withMarksMoved(text, swapped, drawn.keys) { line, _, _ -> drawn.getValue(line) },
        )
        val without = "{sov}\nOne\nTwo\n{eov}\n\n{sob}\nLa\n{eob}"
        assertEquals(
            ChordProLyricMarks.withMarks(without, mapOf(1 to listOf(circle), 6 to listOf(highlight))),
            ChordProLyricMarks.withMarksMoved(text, without, drawn.keys) { line, _, _ -> drawn.getValue(line) },
        )
    }

    @Test
    fun `strokes the page draws on no line are on none while it is drawn on either`() {
        listOf(
            "One\n${lineOf(circle)}\n\nTwo",
            "{sov}\nOne\n${lineOf(circle)}\n{c: Softly}\nTwo\n{eov}",
            "{sov}\nOne\n${lineOf(circle)}\n\nTwo\n{eov}",
            "One\n${lineOf(circle)}\n{sov}\nTwo\n{eov}",
            "${lineOf(circle)}\n{sov}\nTwo\n{eov}",
            "${lineOf(circle)}\n\nTwo",
            "One\n${lineOf(circle)}\n{chorus}\nTwo",
            "One\n${lineOf(circle)}\n{new_page}\nTwo",
            "One\n${lineOf(circle)}\n# a note\nTwo",
            "One\n${lineOf(circle)}\n{image: a.png}\nTwo",
        ).forEach { text -> assertEquals(marksOf(text).getValue("Two"), ChordProLyricMarks.marksIn(text)[text.lines().indexOf("Two")].orEmpty(), text) }
    }

    @Test
    fun `the strokes the page draws on a line are the ones written off it - and those it draws on none stay as they are`() {
        val other = lineOf(highlight)
        listOf(
            "${lineOf(circle)}\n{eov}\nTwo" to "{eov}\nTwo",
            "One\n$other\n\n{c: Softly}\n${lineOf(circle)}\nTwo" to "One\n$other\n\n{c: Softly}\nTwo",
            "{sov}\n${lineOf(circle)}\n{sot}\n$other\n{eot}\nTwo" to "{sov}\n{sot}\n$other\n{eot}\nTwo",
        ).forEach { (text, without) ->
            val line = text.lines().indexOf("Two")
            assertEquals(listOf(circle), ChordProLyricMarks.marksIn(text)[line], text)
            assertEquals(text, ChordProLyricMarks.withMarks(text, mapOf(line to listOf(circle))))
            assertEquals(without, ChordProLyricMarks.withMarks(text, mapOf(line to emptyList())))
        }
    }

    @Test
    fun `lines after prose in a text block are still named by their own place`() {
        val text = "{sov}\nOne\n{start_of_textblock}\nSome prose\nand more\n{end_of_textblock}\nTwo\n{c: Softly}\nThree\n{eov}"
        val song = ChordProParser.parse(text)
        val lines = ChordProLyricMarks.lyricLinesOf(text)
        song.blocks.forEachIndexed { index, block ->
            val shown = (block as? ChordProBlock.Section)?.lines.orEmpty().filterIsInstance<ChordProLine.Lyrics>().map { it.text }.filter { it in listOf("One", "Two", "Three") }
            assertEquals(shown, lines[index].orEmpty().map { text.lines()[it.line] }.take(shown.size))
        }
    }

    private fun lineOf(mark: LyricMark) = ChordProLyricMarks.withMarks("x", mapOf(0 to listOf(mark))).lines().first()

    @Test
    fun `a line of its own never goes between the halves of a line going on in the next`() {
        val text = "One\ngoing \\\non now\nTwo"
        val first = text.indexOf("going")
        val end = text.indexOf("\nTwo")
        assertEquals(first, ChordProLyricMarks.ownLineOffset(text, text.indexOf("on now")))
        assertEquals(end, ChordProLyricMarks.ownLineOffset(text, text.indexOf("\non now")))
        assertEquals(end, ChordProLyricMarks.ownLineOffset(text, end))
    }
}
