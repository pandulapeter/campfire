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
import com.pandulapeter.campfire.chordpro.ChordProSplitter
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockChanges
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockComments
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockItems
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockLines
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.chordpro.model.LyricMark
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The Visual pane's edits on lines that are drawn on: each stroke stays on the words it was drawn on, or goes with them. */
class DrawnLineEditsTest {

    private val song = """
        {title: Song}

        {start_of_verse}
        [C]One little line
        {comment: Softly}
        Two of [G]them

        Three after a gap
        {end_of_verse}

        {comment: Loud}
        Four alone
        Five beside it

        {start_of_chorus}
        Six in the chorus
        {start_of_tab}
        e|--0--|
        {end_of_tab}
        Seven after a tab
        {end_of_chorus}

        {start_of_bridge}

        {end_of_bridge}
    """.trimIndent()

    private val words = listOf("One", "Two", "Three", "Four", "Five", "Six", "Seven")

    /** Two strokes a line, their path naming it. */
    private fun strokesOf(word: String) = words.indexOf(word).let { index ->
        listOf(
            LyricMark(LyricMark.Tool.PEN, LyricMark.Color.RED, position = index, path = listOf(index, 0)),
            LyricMark(LyricMark.Tool.HIGHLIGHTER, LyricMark.Color.BLUE, position = 0, path = listOf(index, 1, 200, 1), reach = LyricMark.Reach(4, 200)),
        )
    }

    private fun drawn(text: String): String {
        val lines = text.lines()
        return ChordProLyricMarks.withMarks(text, words.associate { word -> lines.indexOfFirst { it.replace("[C]", "").startsWith(word) } to strokesOf(word) })
    }

    private val drawnSong = drawn(song)

    /** Every line's strokes, by the first of its words, and how many strokes the text holds. */
    private fun assertOnTheirLines(text: String, edit: String) {
        val lines = text.lines()
        val found = ChordProLyricMarks.marksIn(text).entries.associate { (line, marks) -> ChordProParser.parseLyrics(lines[line]).text.substringBefore(' ') to marks }
        val expected = words.filter { word -> lines.any { ChordProParser.parseLyrics(it).text.startsWith(word) && !it.startsWith("{") } }
        assertEquals(expected.associateWith(::strokesOf), found.filterKeys { it in words }, "$edit:\n$text")
        assertEquals(2 * expected.size, lines.count { "x_campfire_mark" in it }, "A stroke is left behind by $edit:\n$text")
    }

    private val places = ChordProSongBlocks.blocksOf(drawnSong).flatMapIndexed { block, written -> written.lines.indices.map { block to it } }

    @Test
    fun `a line removed or moved takes its strokes along`() {
        places.forEach { (block, line) ->
            ChordProBlockLines.withLineRemoved(drawnSong, block, line)?.let { assertOnTheirLines(it.text, "removing $line of $block") }
            listOf(true, false).forEach { isUp ->
                val moved = ChordProBlockLines.withLineMoved(drawnSong, block, line, isUp) ?: return@forEach
                assertOnTheirLines(moved.text, "moving $line of $block")
                val words = ChordProSongBlocks.blocksOf(drawnSong)[block].lines[line].lyrics?.text
                assertEquals(words, ChordProParser.parseLyrics(moved.text.lines()[moved.lines.single()]).text)
            }
        }
    }

    @Test
    fun `moving and removing lines drawn on writes what it writes with no strokes`() {
        fun withoutStrokes(text: String?) = text?.lines()?.filterNot { "x_campfire_mark" in it }?.joinToString("\n")
        places.forEach { (block, line) ->
            assertEquals(ChordProBlockLines.withLineRemoved(song, block, line)?.text, withoutStrokes(ChordProBlockLines.withLineRemoved(drawnSong, block, line)?.text))
            listOf(true, false).forEach { isUp ->
                assertEquals(ChordProBlockLines.withLineMoved(song, block, line, isUp)?.text, withoutStrokes(ChordProBlockLines.withLineMoved(drawnSong, block, line, isUp)?.text))
            }
        }
    }

    @Test
    fun `lines and notes added and notes and tabs moved never come between a line and its strokes`() {
        places.forEach { (block, line) ->
            val written = ChordProSongBlocks.blocksOf(drawnSong)[block].lines[line]
            listOf(null, written.line, written.lastLine + 1).forEach { before ->
                ChordProBlockLines.withLinesAdded(drawnSong, block, before, listOf("Zero", "Another"), isChordPro = false)?.let {
                    assertOnTheirLines(it.text, "adding before $before of $block")
                    assertEquals(listOf("Zero", "Another"), it.lines.map(it.text.lines()::get))
                }
            }
            ChordProBlockComments.withCommentAdded(drawnSong, block, line, "Note")?.let { assertOnTheirLines(it.text, "a note after $line of $block") }
        }
        ChordProSongBlocks.blocksOf(drawnSong).flatMap { it.contents }.filter { it !is SongBlockContent.Line }.forEach { item ->
            listOf(true, false).forEach { isUp ->
                var text = drawnSong
                var lines = item.line..item.lastLine
                repeat(30) {
                    val moved = ChordProBlockItems.withItemMoved(text, lines, isUp) ?: return@repeat
                    text = moved.text
                    lines = moved.lines.single().let { it..it + lines.last - lines.first }
                    assertOnTheirLines(text, "moving an item")
                }
            }
        }
    }

    @Test
    fun `a line coloured keeps its strokes right above it`() {
        places.map { (block, line) -> ChordProSongBlocks.blocksOf(drawnSong)[block].lines[line] }.filter { it.lyrics != null }.forEach { line ->
            val once = ChordProBlockChanges.withLinesColored(drawnSong, line.line..line.lastLine, SongBlockContent.Change.Setting.TEXT_COLOR, "red")!!
            val twice = ChordProBlockChanges.withLinesColored(once.text, once.lines.single().let { it..it }, SongBlockContent.Change.Setting.TEXT_COLOR, "blue")!!
            assertEquals(once.text.replace("red}", "blue}"), twice.text)
            ChordProSongBlocks.blocksOf(twice.text).forEachIndexed { block, written ->
                written.lines.indices.forEach { ChordProBlockLines.withLineRemoved(twice.text, block, it)?.let { edit -> assertOnTheirLines(edit.text, "removing a coloured line") } }
            }
        }
    }

    @Test
    fun `parts moved - removed - split - and merged keep the strokes on their lines`() {
        ChordProSongBlocks.blocksOf(drawnSong).forEachIndexed { block, written ->
            assertOnTheirLines(ChordProSongBlocks.withBlockRemoved(drawnSong, block), "removing part $block")
            listOf(-1, 1, 2).forEach { assertOnTheirLines(ChordProSongBlocks.withBlockMoved(drawnSong, block, it), "moving part $block") }
            assertOnTheirLines(ChordProSongBlocks.withBlockRenamed(drawnSong, block, "bridge", "Named"), "renaming part $block")
            ChordProBlockSections.withSectionInserted(drawnSong, block, "verse", null)?.let { assertOnTheirLines(it.text, "a part before $block") }
            ChordProBlockSections.withBlockMerged(drawnSong, block)?.let { assertOnTheirLines(it.text, "merging part $block") }
            written.lines.indices.forEach { line ->
                ChordProBlockSections.withBlockSplit(drawnSong, block, line, "verse", null)?.let { assertOnTheirLines(it.text, "splitting part $block at $line") }
            }
        }
    }

    @Test
    fun `edits of the whole song write what they write with no strokes and leave each right above its line`() {
        val headless = "Four alone\nFive beside it\n\nSix after a gap"
        val edits = mapOf<String, (String) -> String>(
            "prettify" to ChordProPrettifier::prettify,
            "transpose" to { ChordProTransposer.transposeText(it, 2) },
            "notation" to { ChordProNotation.convertText(it, ChordNotation.STANDARD, ChordNotation.GERMAN) },
            "tag" to { ChordProTags.addTag(it, "Added") },
            "details" to { ChordProMetadataFields.set(it, mapOf(ChordProMetadataFields.Field.TITLE to "New", ChordProMetadataFields.Field.TEMPO to "97")) },
            "styles" to ChordProBacking::withStylesAtTop,
            "split" to { ChordProSplitter.split(it).single() },
            "split of a songbook" to { ChordProSplitter.split("{title: First}\nWords\n{new_song}\n$it").last() },
        )
        listOf(song, headless, "{title: S}\n$headless", "$song\n{tempo: 90}\n").forEach { text ->
            edits.forEach { (name, edit) ->
                val edited = edit(drawn(text))
                assertOnTheirLines(edited, name)
                assertEquals(edit(text), edited.lines().filterNot { "x_campfire_mark" in it }.joinToString("\n"), name)
                val lines = edited.lines()
                lines.indices.drop(1).filter { "x_campfire_mark" in lines[it - 1] }.forEach { assertTrue(lines[it].isNotBlank() && ("x_campfire_mark" in lines[it] || lines[it][0] != '{'), "$name:\n$edited") }
            }
        }
    }

    private val word = LyricMark(LyricMark.Tool.PEN, LyricMark.Color.RED, position = 8, path = listOf(0, 0))
    private val along = LyricMark(LyricMark.Tool.HIGHLIGHTER, LyricMark.Color.GREEN, position = 4, path = listOf(0, 0, 300, 0), reach = LyricMark.Reach(12, 300))

    private fun marksOf(text: String) = ChordProLyricMarks.marksIn(text).entries.associate { (line, marks) -> text.lines()[line] to marks }

    @Test
    fun `words typed before a stroke push it along and those typed after it do not`() {
        val text = ChordProLyricMarks.withMarks("One two [C]three four", mapOf(0 to listOf(word, along)))
        val before = ChordProLyricWords.wordsEdited(text, line = 2, ChordProLyricEdit(start = 0, end = 3, words = "Eleven"))
        assertEquals(mapOf("Eleven two [C]three four" to listOf(word.copy(position = 11), along.copy(position = 7, reach = LyricMark.Reach(15, 300)))), marksOf(before.text))
        assertEquals(listOf(2), before.lines)
        val after = ChordProLyricWords.withWordsEdited(text, line = 2, ChordProLyricEdit(start = 18, end = 18, words = "!"))
        assertEquals(text.replace("four", "four!"), after)
    }

    @Test
    fun `a line split takes each stroke with its words and joined again has them all`() {
        val text = ChordProLyricMarks.withMarks("Zero\nOne two [C]three four", mapOf(1 to listOf(word, along)))
        val split = ChordProLyricWords.wordsEdited(text, line = 3, ChordProLyricEdit(start = 7, end = 8, words = "\n"))
        assertEquals(mapOf("One two" to listOf(along.copy(reach = LyricMark.Reach(7, 300))), "[C]three four" to listOf(word.copy(position = 0))), marksOf(split.text))
        assertEquals(listOf("One two", "[C]three four"), split.lines.map(split.text.lines()::get))
        val joined = ChordProLyricWords.lineJoined(split.text, split.lines.last())
        assertEquals("One two[C]three four", joined.text.lines()[joined.lines.single()])
        assertEquals(listOf(4, 7), marksOf(joined.text).values.single().map { it.position })
    }

    @Test
    fun `a line drawn on is joined over a stanza gap and never to what is no line`() {
        val text = ChordProLyricMarks.withMarks("{sov}\nOne\n\nTwo\n{eov}", mapOf(3 to listOf(along.copy(position = 0))))
        val joined = ChordProLyricWords.lineJoined(text, 4)
        assertEquals("Two", joined.text.lines()[joined.lines.single()])
        assertEquals(text.replace("\n\n", "\n"), joined.text)
        assertEquals(text, ChordProLyricWords.withLineJoined(text.replace("One\n\n", ""), 2).replace("{sov}\n", "{sov}\nOne\n\n"))
        assertNull(ChordProLyricWords.lineJoined(ChordProLyricMarks.withMarks("Two", mapOf(0 to listOf(word))), 1).lines.firstOrNull())
    }

    @Test
    fun `strokes a later version drew keep all they say as their line is typed into - split - and joined`() {
        val stamp = "{x_campfire_mark: tool=\"stamp\" at=\"4\" shape=\"star\"}"
        fun pen(places: String) = "{x_campfire_mark: tool=\"pen\" color=\"violet\" $places width=\"3\" path=\"0 0 9 9\"}"
        val text = listOf(pen("at=\"4\" to=\"8\" span=\"200\""), stamp, "One two three").joinToString("\n")
        val typed = ChordProLyricWords.withWordsEdited(text, line = 2, edit = ChordProLyricEdit(0, 0, "Oh "))
        assertEquals(listOf(pen("at=\"7\" to=\"11\" span=\"200\""), stamp, "Oh One two three").joinToString("\n"), typed)
        val split = ChordProLyricWords.withWordsEdited(text, line = 2, edit = ChordProLyricEdit(3, 4, "\n"))
        assertEquals(listOf(stamp, "One", pen("at=\"0\" to=\"4\" span=\"200\""), "two three").joinToString("\n"), split)
        assertEquals(
            listOf(stamp, pen("at=\"3\" to=\"7\" span=\"200\""), "Onetwo three").joinToString("\n"),
            ChordProLyricWords.withLineJoined(split, line = 3),
        )
        assertEquals(
            listOf(pen("at=\"0\""), stamp, "three").joinToString("\n"),
            ChordProLyricWords.withWordsEdited(text, line = 2, edit = ChordProLyricEdit(0, 8, "")),
        )
    }

    @Test
    fun `a chord row whose last chord is taken out takes its strokes with it`() {
        listOf("| [Am] | x2", "[Am]").forEach { row ->
            val text = "{sov}\nOne\n" + ChordProLyricMarks.withMarks("$row\nTwo", mapOf(0 to listOf(word, along), 1 to listOf(word))) + "\n{eov}"
            val without = ChordProLyricChords.withChordRemoved(text, line = 4, bracket = 0)
            assertEquals(mapOf("Two" to listOf(word)), marksOf(without), without)
            assertEquals(1, without.lines().count { "x_campfire_mark" in it })
        }
        val rest = ChordProLyricMarks.withMarks("| [Am] | [G] |", mapOf(0 to listOf(word)))
        assertEquals(mapOf("| | [G] |" to listOf(word)), marksOf(ChordProLyricChords.withChordRemoved(rest, line = 1, bracket = 0)))
    }

    @Test
    fun `an end a stroke says in a way not understood is kept as written as the stroke moves`() {
        listOf("to=\"end\" span=\"200\"", "to=\"8\" span=\"2em\"", "to=\"8\"", "span=\"200\"").forEach { end ->
            val text = "{x_campfire_mark: tool=\"pen\" at=\"4\" $end path=\"0.5 0\"}\nOne two"
            assertEquals(text.replace("at=\"4\"", "at=\"7\"").replace("One", "Oh One"), ChordProLyricWords.withWordsEdited(text, line = 1, edit = ChordProLyricEdit(0, 0, "Oh ")))
        }
    }

    @Test
    fun `a stroke said to stand past any line stays at the end of its own as words are typed before it`() {
        val text = "{x_campfire_mark: tool=\"pen\" at=\"2147483647\" to=\"2147483646\" span=\"-9\" path=\"0 0\"}\nOne two"
        val typed = ChordProLyricWords.withWordsEdited(text, line = 1, edit = ChordProLyricEdit(0, 0, "Oh "))
        val split = ChordProLyricWords.withWordsEdited(text, line = 1, edit = ChordProLyricEdit(3, 4, "\n"))
        assertEquals(listOf(1), ChordProLyricMarks.marksIn(typed).keys.toList())
        assertEquals(listOf(2), ChordProLyricMarks.marksIn(split).keys.toList())
    }
}
