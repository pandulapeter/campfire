/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songLayout

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.InlinePicture
import com.pandulapeter.campfire.presentation.ui.drawing.WordPlaces
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class PictureRoomsTest {

    /** [text] read, each of its pictures 24 by 12 points large. */
    private fun line(text: String): ChordProLine.Lyrics =
        ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Section>().single().lines.filterIsInstance<ChordProLine.Lyrics>().single().let { line -> line.copy(pictures = line.pictures.map { it.copy(size = InlinePicture.Size(width = 24f, height = 12f)) }) }

    private fun box(tag: String) = line("a <img src=a $tag/>").pictureBoxes(EM).single()

    /** What the text would show where nothing is drawn: every invisible character by a letter, so that a failure can be read. */
    private fun String.shown() = replace(PADDING, '_').replace(PADDING_MARK, '^').replace(BREAK_OPPORTUNITY, '~')

    @Test
    fun `a picture takes its width in the words and moves what follows it`() {
        val rooms = line("One <b>big</b> <img src=a/>[G]<b>word</b>").withPictureRooms(EM, paddingWidth = 12f)

        assertEquals("One big ____^word", rooms.line.text.shown())
        assertEquals(listOf("G" to 13), rooms.line.chords.map { it.name to it.position })
        assertEquals(listOf(4 to 7, 13 to 17), rooms.line.formatting.map { it.start to it.end })
        assertEquals(8, rooms.line.pictures.single().position)
        assertEquals(listOf(7, 13, 16), listOf(7, 8, 11).map(rooms.placesIn(WordPlaces())::drawnOf))
    }

    @Test
    fun `a chord written before the picture stands over it`() {
        val rooms = line("One [G]<img src=a/>word").withPictureRooms(EM, paddingWidth = 12f)

        assertEquals(4, rooms.line.chords.single().position)
        assertEquals("One ____^word", rooms.line.text.shown())
    }

    @Test
    fun `a sign that takes no room leaves the line as it is`() {
        val line = line("One <img src=a w=0 dy=14/>[G]word")

        val rooms = line.withPictureRooms(EM, paddingWidth = 12f)

        assertSame(line, rooms.line)
        assertEquals(1, rooms.boxes.size)
    }

    @Test
    fun `a picture is no wider than its column and its room no wider either`() {
        val box = line("a <img src=a scale=3/>").pictureBoxes(EM, columnWidth = 100f).single()
        assertEquals(listOf(100f, 50f, 100f), listOf(box.width, box.height, box.advance))
        assertEquals(100f, line("a <img src=a dx=40/>").pictureBoxes(EM, columnWidth = 100f).single().advance)
        assertEquals("a ________^", line("a <img src=a scale=3/>").withPictureRooms(EM, paddingWidth = 12f, columnWidth = 100f).line.text.shown())
    }

    @Test
    fun `a row may end between two pictures side by side`() {
        assertEquals("a____^~____^b", line("a<img src=a/><img src=a/>b").withPictureRooms(EM, paddingWidth = 12f).line.text.shown())
        assertEquals("____^a____^", line("<img src=a/>a<img src=a w=0/><img src=a/>").withPictureRooms(EM, paddingWidth = 12f).line.text.shown())
    }

    @Test
    fun `a row may end on either side of a picture too wide to share one with its word`() {
        val rooms = line("One[C]<img src=a/><b>word</b>").withPictureRooms(EM, paddingWidth = 12f, columnWidth = 60f)
        assertEquals("One~____^~word", rooms.line.text.shown())
        assertEquals(4 to 4, rooms.line.pictures.single().position to rooms.line.chords.single().position)
        assertEquals(10, rooms.line.formatting.single().start)
        assertEquals("One ____^", line("One <img src=a/>").withPictureRooms(EM, paddingWidth = 12f, columnWidth = 60f).line.text.shown())
    }

    @Test
    fun `the chords’ own padding goes around the room and the picture stays at its start`() {
        listOf("One <img src=a/>[Gmaj7]to [C]b", "One [Gmaj7]<img src=a/>to [C]b", "<img src=a/>[Gmaj7]<img src=a/>to").forEach { text ->
            val rooms = line(text).withPictureRooms(EM, paddingWidth = 12f, marksPadding = true)
            val padded = rooms.line.padLyricsToFitChords(
                chordWidths = rooms.line.chords.map { it.name.length * 24f },
                gap = 12f,
                paddingWidth = 12f,
                measureWidth = { fragment -> fragment.count { it != PADDING_MARK } * 12f },
                widestJoined = 200f,
                paragraphDirection = null,
                marksPadding = true,
            )

            padded.pictures.forEach { assertEquals("^____^^", padded.text.shown().substring(it.position, it.position + 7), text) }
            val written = line(text)
            val places = rooms.placesIn(WordPlaces(rooms.line.chords.map { it.position }, padded.chords.map { it.position }))
            written.text.indices.filter { written.text[it].isLetter() }.forEach { assertEquals(written.text[it], padded.text[places.drawnOf(it)], text) }
        }
    }

    @Test
    fun `the rooms of a line are told from its words`() {
        listOf("<img src=a/>One <img src=a w=0/>[G]two<img src=a/><img src=a/>", "One", "One<img src=a/>", "One<img src=a/>two[G]<img src=a/>.", "One\u200B<img src=a/>\u200Btwo<img src=a/>").forEach { text ->
            listOf(Float.POSITIVE_INFINITY, 60f).forEach { columnWidth ->
                val line = line(text)
                val roomed = line.withPictureRooms(EM, paddingWidth = 12f, columnWidth = columnWidth).line
                val words = StringBuilder(line.text)

                roomed.roomsAddedTo(line).forEach { (start, room) -> words.insert(start, room) }

                assertEquals(roomed.text, words.toString())
            }
        }
    }

    @Test
    fun `sizes past any number still make a picture that fits its line`() {
        val huge = "9".repeat(60)
        listOf("scale=$huge", "width=$huge", "height=$huge scale=$huge,1", "scale=0.${"0".repeat(60)}1", "dx=$huge dy=$huge w=$huge h=$huge").forEach { tag ->
            val box = box(tag)
            with(box) { listOf(left, width, height, foot, advance, rise) }.forEach { assertTrue(it.isFinite() && it >= 0f && it <= 16 * EM, "$tag: $box") }
        }
    }

    @Test
    fun `a point is a twelfth of the text and sizes ask as ChordPro reads them`() {
        assertEquals(InlinePictureBox(left = 0f, width = 48f, height = 24f, foot = 0f, advance = 48f, rise = 24f), box(""))
        assertEquals(InlinePictureBox(left = 0f, width = 12f, height = 6f, foot = 28f, advance = 0f, rise = 34f), box("scale=0.25 w=0 dy=14"))
        assertEquals(24f to 12f, box("width=12").let { it.width to it.height })
        assertEquals(48f to 48f, box("height=2em").let { it.width to it.height })
        assertEquals(listOf(-6f, 6f, 18f), listOf("left", "center", "right").map { box("width=1em w=2em dx=-3 align=$it").left })
        assertEquals(0f, box("h=0").rise)
    }

    @Test
    fun `in words read from the right a picture reaches leftwards from its place`() {
        assertEquals(listOf(102f, 98f - 12f), listOf(false, true).map { box("scale=0.25 w=0 dx=1").leftFrom(start = 100f, isRightToLeft = it) })
    }

    @Test
    fun `nothing asked for makes a picture larger than a line can show`() {
        listOf("width=1000000", "height=1000000", "scale=1000000", "width=1000000 height=1 scale=1,1000000 dx=1000000 dy=-1000000 w=1000000 h=1000000").forEach { tag ->
            val box = box(tag)
            assertTrue(box.width <= 12 * EM + 1 && box.height <= 8 * EM + 1 && box.advance <= 12 * EM + 1 && box.rise <= 16 * EM + 1 && abs(box.left) <= 24 * EM, "$tag $box")
        }
        assertEquals(2f, box("scale=1000000").let { it.width / it.height }, 0.01f)
    }

    @Test
    fun `a picture in the words pushes the chords up and a sign over them stands among them`() {
        val picture = InlinePictureBox(left = 0f, width = 10f, height = 40f, foot = 0f, advance = 10f, rise = 40f)
        val sign = picture.copy(foot = 28f, height = 12f, advance = 0f)

        assertEquals(15f, listOf(picture).extraRoom(EM, ascent = 20f, distance = 5f, chordRow = 30f))
        assertEquals(0f, listOf(sign).extraRoom(EM, ascent = 20f, distance = 5f, chordRow = 30f))
        assertEquals(20f, listOf(sign, sign.copy(rise = 10f)).extraRoom(EM, ascent = 20f))
        assertEquals(0f, emptyList<InlinePictureBox>().extraRoom(EM, ascent = 20f))
    }

    private companion object {
        const val EM = 24f
    }
}
