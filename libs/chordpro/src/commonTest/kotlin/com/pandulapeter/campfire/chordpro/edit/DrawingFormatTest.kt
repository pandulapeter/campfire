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
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.chordpro.model.LyricMark.Anchor
import com.pandulapeter.campfire.chordpro.model.runMarks
import kotlin.test.Test
import kotlin.test.assertEquals

/** Every version of the drawing format released is read as its document says and written back as it was. */
class DrawingFormatTest {

    private fun marksIn(text: String): List<LyricMark> = ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Section>()
        .flatMap { it.lines }.flatMap { if (it is ChordProLine.Lyrics) it.marks else it.runMarks }

    @Test
    fun `a song of version 1 reads as the format says`() {
        val marks = marksIn(DrawingFormatV1.SONG)
        assertEquals(
            listOf(Anchor.CHARACTER to 6, Anchor.CHARACTER to 0, Anchor.CHARACTER to 0, Anchor.CHARACTER to 9, Anchor.CHARACTER to 3, Anchor.NOTE to 2, Anchor.NOTE to 0, Anchor.BAR to 0, Anchor.NOTE to 1, Anchor.LINE to 1),
            marks.map { it.anchor to it.position },
        )
        assertEquals(listOf(null, 11 to 560, null, null, null, null, 3 to 720, 1 to 600, null, null), marks.map { mark -> mark.reach?.let { it.position to it.distance } })
        assertEquals(listOf(null, null, LyricMark.Fall(lines = 2, distance = 840), LyricMark.Fall(lines = 1, distance = 300, position = 3)) + List(6) { null }, marks.map { it.fall })
        assertEquals(listOf(4), marks.indices.filter { marks[it].isOnChord })
        assertEquals(listOf(0, -40, 12, -37, 52, -45), marks.first().path)
        assertEquals(LyricMark.Tool.HIGHLIGHTER to LyricMark.Color.YELLOW, marks[1].tool to marks[1].color)
    }

    @Test
    fun `strokes of version 1 taken off and drawn again are written as they were`() {
        val text = DrawingFormatV1.SONG
        val lines = text.lines()
        val bare = ChordProLyricMarks.withoutMarks(text)
        val drawn = lines.indices.filter { "x_campfire_mark" !in lines[it] && lines.getOrNull(it - 1).orEmpty().startsWith("{x_campfire_mark") }
        val marks = marksIn(text).toMutableList()
        val byLine = drawn.associate { line ->
            val count = (line - 1 downTo 0).takeWhile { "x_campfire_mark" in lines[it] }.size
            bare.lines().indexOf(lines[line]) to List(count) { marks.removeAt(0) }
        }
        assertEquals(text, ChordProLyricMarks.withMarks(bare, byLine))
    }

    @Test
    fun `a stroke says both how many lines it goes down over and how far that was or neither`() {
        fun markOf(attributes: String) = marksIn("{x_campfire_mark: tool=\"pen\" $attributes path=\"0 0 0 900\"}\nOne\nTwo").single()
        assertEquals(LyricMark.Fall(1, 300), markOf("at=\"0\" down=\"1\" drop=\"300\"").fall)
        listOf("down=\"1\"", "drop=\"300\"", "down=\"0\" drop=\"300\"", "down=\"1\" drop=\"-300\"", "down=\"1\" drop=\"0\"").forEach { assertEquals(null, markOf("at=\"0\" $it").fall, it) }
        val both = markOf("at=\"0\" to=\"2\" span=\"90\" down=\"1\" drop=\"300\"")
        assertEquals(null to LyricMark.Fall(1, 300, position = 2), both.reach to both.fall)
        val note = marksIn("{x_campfire_mark: tool=\"pen\" note=\"0\" down=\"1\" drop=\"300\" path=\"0 0\"}\n{sot}\ne|-0-|\n{eot}").single()
        assertEquals(null, note.fall)
    }

    @Test
    fun `what a later version adds is read as far as it is known and kept as it is`() {
        val mark = marksIn(DrawingFormatV1.LATER).single()
        assertEquals(Triple(Anchor.NOTE, 0, LyricMark.Color.RED), Triple(mark.anchor, mark.position, mark.color))
        val edited = DrawingFormatV1.LATER.replace("e|-0-1-|", "e|-7-0-1-|")
        assertEquals(edited.replaceFirst("note=\"0\"", "note=\"1\""), ChordProLyricMarks.withMarksKept(listOf(DrawingFormatV1.LATER), edited))
    }
}
