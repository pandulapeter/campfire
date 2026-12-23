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

import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals

/** The strokes on lines of lyrics typed into as text, found again on their words as the editing is saved. */
class KeptLyricMarksTest {

    private fun pen(at: Int, more: String = "") = "{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"$at\"$more path=\"0 0 9 9\"}"

    private fun along(at: Int, to: Int) = pen(at, " to=\"$to\" span=\"400\"")

    private fun text(vararg lines: String) = lines.joinToString("\n")

    private fun kept(before: String, text: String) = ChordProLyricMarks.withMarksKept(listOf(before), text)

    private val song = text("{sov}", "First of all", pen(4), along(4, 13), "[G]One two [C]three four", "Last of all", "{eov}")

    @Test
    fun `words typed before a stroke push it along and those typed after it do not`() {
        val before = song.replace("One two", "One and two")
        assertEquals(before.replace(pen(4), pen(8)).replace(along(4, 13), along(8, 17)), kept(song, before))
        val both = song.replace("[G]One two [C]three", "Oh [G]One [D]two and [C]three")
        assertEquals(both.replace(pen(4), pen(7)).replace(along(4, 13), along(7, 20)), kept(song, both))
        song.replace("four", "four five").let { assertEquals(it, kept(song, it)) }
        song.replace("two", "too").let { assertEquals(it, kept(song, it)) }
    }

    @Test
    fun `words taken out bring the strokes after them back and a letter corrected moves none`() {
        val without = song.replace("One ", "")
        assertEquals(without.replace(pen(4), pen(0)).replace(along(4, 13), along(0, 9)), kept(song, without))
        val corrected = song.replace("One", "Onee")
        assertEquals(corrected.replace(pen(4), pen(5)).replace(along(4, 13), along(5, 14)), kept(song, corrected))
    }

    @Test
    fun `a line split leaves each stroke on the half holding its words`() {
        val strokes = listOf(pen(0), along(4, 13), pen(8))
        val drawn = text("Before", *strokes.toTypedArray(), "One two three four", "After")
        val halves = arrayOf(pen(0), pen(4, " to=\"7\" span=\"400\""), "One two", pen(0))
        listOf("One two\nthree four", "One two\nthree four\nA new line").forEach { typed ->
            assertEquals(text("Before", *halves, *typed.lines().drop(1).toTypedArray(), "After"), kept(drawn, drawn.replace("One two three four", typed)), typed)
        }
        val note = drawn.replace("two three", "two\n{comment: Softly}\nthree")
        assertEquals(text("Before", *halves.dropLast(1).toTypedArray(), "{comment: Softly}", pen(0), "three four", "After"), kept(drawn, note))
        val three = text(pen(0), pen(4), pen(8), "One two three")
        assertEquals(text(pen(0), "One", pen(0), "two", pen(0), "three"), kept(three, three.replace("One two three", "One\ntwo\nthree")))
    }

    @Test
    fun `a line typed or a blank one put between a line and its strokes does not take them`() {
        val drawn = text("Before", pen(4), "{x_campfire_mark: tool=\"stamp\" at=\"2\"}", "One two", "After")
        listOf("A new line\n", "\n", "One\n").forEach { typed ->
            val expected = text("Before", *typed.dropLast(1).split("\n").toTypedArray(), *drawn.lines().drop(1).toTypedArray())
            assertEquals(expected, kept(drawn, drawn.replace("One two", typed + "One two")), typed)
        }
    }

    @Test
    fun `strokes whose line is gone or cannot be told stay as they are written`() {
        listOf(
            song.replace("[G]One two [C]three four\n", ""),
            song.replace("[G]One two [C]three four", "Something else entirely"),
            song.replace("[G]One two [C]three four", ""),
            song.replace("One two", "One and two").replace(pen(4), pen(5)),
            song.replace("[G]One two [C]three four\nLast of all\n", ""),
        ).forEach { assertEquals(it, kept(song, it)) }
    }

    @Test
    fun `an undo and another save move no stroke twice`() {
        val typed = song.replace("One two", "One and two")
        val saved = kept(song, typed)
        fun again(text: String) = ChordProLyricMarks.withMarksKept(listOf(saved, song), text)
        assertEquals(saved, again(typed))
        assertEquals(saved, again(saved))
        assertEquals(song, again(song))
        assertEquals(saved.replace("One", "Only one").replace("8", "13").replace("17", "22"), again(typed.replace("One", "Only one")))
        val split = song.replace("two [C]", "two\n[C]")
        val savedSplit = kept(song, split)
        assertEquals(savedSplit, ChordProLyricMarks.withMarksKept(listOf(savedSplit, song), split))
    }

    @Test
    fun `each of several lines drawn on alike keeps its own strokes and so does a copy`() {
        val drawn = text(pen(3), "La la la", pen(3), "La la la", pen(3), "La la la")
        val typed = text(pen(3), "La la la", pen(3), "Oh La la la", pen(3), "La la la")
        assertEquals(typed.replace("${pen(3)}\nOh", "${pen(6)}\nOh"), kept(drawn, typed))
        val copied = "$song\n\n" + song.replace("One two", "One and two")
        assertEquals("$song\n\n" + kept(song, song.replace("One two", "One and two")), kept(song, copied))
        val above = song.replace(pen(4) + "\n", pen(4) + "\n" + along(4, 13) + "\nOh One two three four\n" + pen(4) + "\n")
        assertEquals(above.replaceFirst(pen(4), pen(7)).replaceFirst(along(4, 13), along(7, 16)), kept(song, above))
    }

    @Test
    fun `strokes parted from their line by a directive and a file’s line breaks are kept`() {
        val drawn = text("{sov}", "Before", pen(4), "{c: Softly}", "One two", "{eov}").replace("\n", "\r\n")
        val typed = drawn.replace("One", "Oh One")
        assertEquals(typed.replace(pen(4), pen(7)), kept(drawn, typed))
    }

    @Test
    fun `strokes on tabs and on words are each kept on their own`() {
        val note = "{x_campfire_mark: tool=\"pen\" color=\"red\" note=\"1\" path=\"0 0\"}"
        val drawn = text(pen(4), "One two", "", note, "{sot}", "e|-0-1-|", "{eot}")
        val typed = drawn.replace("One", "Oh One").replace("e|", "e|-7-")
        assertEquals(typed.replace(pen(4), pen(7)).replace("note=\"1\"", "note=\"2\""), kept(drawn, typed))
    }

    private fun down(lines: Int, at: Int = 0) = pen(at, " down=\"$lines\" drop=\"900\"")

    private val verse = text("{sov}", "Before", down(2), "One two", "", "Three four", "Five six", "Seven eight", "{eov}")

    @Test
    fun `a stroke over several lines still ends on the last of them once lines are added or taken out or moved`() {
        fun assertEnds(lines: Int, typed: String) = assertEquals(typed.replace(down(2), down(lines)), kept(verse, typed))
        assertEnds(3, verse.replace("Five", "New\nFive"))
        assertEnds(1, verse.replace("Three four\n", ""))
        assertEnds(2, verse.replace("Seven", "New\nSeven"))
        assertEnds(2, verse.replace("Before", "Before\nNew"))
        assertEnds(2, verse.replace("Five six", "Five sixes"))
        assertEnds(3, verse.replace("Five six", "New\nFive sixes"))
        assertEnds(1, verse.replace("Five six\n", ""))
        assertEnds(1, verse.replace("Five six\nSeven eight\n", ""))
        assertEnds(3, verse.replace("Five six\nSeven eight", "Seven eight\nFive six"))
        assertEnds(2, verse.replace("[G]", "").replace("Three", "[C]Three"))
    }

    @Test
    fun `a stroke over several lines keeps its height once none of the others is left`() {
        val alone = verse.replace("\n\nThree four\nFive six\nSeven eight", "")
        assertEquals(alone.replace(down(2), pen(0, "")), kept(verse, alone))
        listOf(verse, verse.replace(down(2), down(9)), alone).forEach { assertEquals(it, kept(it, it)) }
    }

    @Test
    fun `a stroke over several lines left without its own line ends on the same line from the next one`() {
        val emptied = verse.replace("One two", "")
        assertEquals(emptied.replace(down(2), down(1)), kept(verse, emptied))
        val short = verse.replace(down(2), down(1))
        assertEquals(emptied.replace(down(2), pen(0)), kept(short, short.replace("One two", "")))
    }

    @Test
    fun `a stroke over several lines reaches as far once its own line is split or typed into`() {
        val split = verse.replace("One two", "One\ntwo")
        assertEquals(split.replace(down(2), down(3)), kept(verse, split))
        val typed = verse.replace("One two", "Oh one two").replace("Five", "New\nFive").replace(down(2), down(2, at = 4))
        val before = verse.replace(down(2), down(2, at = 4))
        assertEquals(typed.replace(down(2, at = 4), down(3, at = 7)), kept(before, typed))
        assertEquals(split.replace(down(2), down(3)), kept(verse, split.replace(down(2), down(3))))
        assertEquals(split.replace(down(2), down(3)), ChordProLyricWords.withWordsEdited(verse, verse.lines().indexOf("One two"), ChordProLyricEdit(start = 3, end = 4, words = "\n")))
    }

    @Test
    fun `a stroke over several lines whose last line is split or joined to the next still ends on it`() {
        fun assertEnds(lines: Int, before: String, typed: String) = assertEquals(typed.replace(down(2), down(lines)), ChordProLyricMarks.withFallsFollowed(before, typed))
        assertEnds(3, verse, verse.replace("Five six", "Five\nsix"))
        assertEnds(2, verse, verse.replace("Five six\nSeven", "Five six Seven"))
        assertEnds(1, verse, verse.replace("four\nFive", "four Five"))
        val last = verse.replace("\nSeven eight", "")
        assertEnds(3, last, last.replace("Five six", "Five\nsix"))
    }

    @Test
    fun `a stroke over several lines is left as the edit of its own line wrote it`() {
        val split = ChordProLyricWords.withWordsEdited(verse, verse.lines().indexOf("One two"), ChordProLyricEdit(start = 3, end = 4, words = "\n"))
        assertEquals(split, ChordProLyricMarks.withFallsFollowed(verse, split))
        assertEquals(verse.replace("One two", "Onetwo"), ChordProLyricWords.withLineJoined(split, split.lines().indexOf("two")))
        listOf("Oh one two", "Five").forEach { words -> verse.replace("One two", words).let { assertEquals(it, ChordProLyricMarks.withFallsFollowed(verse, it)) } }
    }

    @Test
    fun `a stroke over several lines drawn while the song was edited elsewhere ends on the same line`() {
        val bare = ChordProLyricMarks.withoutMarks(verse)
        val now = bare.replace("Before", "New\nBefore").replace("Five", "New\nFive")
        val drawn = ChordProLyricMarks.marksIn(verse).values.single()
        val line = bare.lines().indexOf("One two")
        val merged = ChordProLyricMarks.withMarksMoved(bare, now, setOf(line)) { _, _, moved -> drawn.map(moved) }
        assertEquals(now.replace("One two", down(3) + "\nOne two"), merged)
    }

    @Test
    fun `finding the lines of a long song again takes time in proportion to it`() {
        fun songOf(lines: Int, words: String) = (1..lines).joinToString("\n") { "${pen(4)}\n$words number $it" }
        assertTakesTimeInProportion(wholeSize = 6400, inputOf = { songOf(it, "One two").let { before -> before to before.replace("One two number 1\n", "Oh One two number 1\n") } }) { (before, now) -> kept(before, now) }
    }
}
