/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.pictures

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.edit.ChordProLineDirections
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricChords
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricEdit
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricWords
import com.pandulapeter.campfire.chordpro.edit.ChordProPrettifier
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ImageAlignment
import com.pandulapeter.campfire.chordpro.model.InlineLength
import com.pandulapeter.campfire.chordpro.model.InlinePicture
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.text.ChordProSungLines
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChordProInlinePicturesTest {

    private fun line(text: String) = ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Section>().first().lines.filterIsInstance<ChordProLine.Lyrics>().first()

    private fun picture(tag: String) = line("a $tag").pictures.single()

    @Test
    fun `a picture is a place in the words and none of them`() {
        val plain = line("Nine [A]months or [G]better still")
        val line = line(FERMATA)

        assertEquals(plain.text, line.text)
        assertEquals(plain.chords, line.chords)
        val picture = line.pictures.single()
        assertEquals("Nine months or better ".length, picture.position)
        assertEquals(0.25 to 0.25, picture.scaleX to picture.scaleY)
        assertEquals<Pair<InlineLength?, InlineLength?>>(InlineLength.Points(0.0) to InlineLength.Points(14.0), picture.advance to picture.dy)
        assertEquals(56f, assertNotNull(picture.svg?.picture).width)
        assertEquals(listOf("Nine months or better still"), ChordProSungLines.of(FERMATA))
    }

    @Test
    fun `sizes are points or the size of the text and what cannot be read is left out`() {
        assertEquals(
            InlinePicture(
                position = 2, src = "a b.png", width = InlineLength.Points(12.0), height = InlineLength.Ems(1.5), scaleX = 0.5, scaleY = 2.0, dx = InlineLength.Points(-3.5),
                dy = InlineLength.Ems(0.5), advance = InlineLength.Points(20.0), lineHeight = InlineLength.Points(0.0), alignment = ImageAlignment.RIGHT,
            ),
            picture("""<img src="a b.png" width=12 height=1.5em scale=50%,2 dx=-3.5pt dy=1ex w=20 h=0 align=Right/>"""),
        )
        assertEquals(InlinePicture(position = 2, src = "a.png"), picture("<img src=a.png width=-1 height=0 scale=1,2,3 dx=NaN dy=1e9 w=5% align=middle/>"))
        assertTrue(line("a <img/> b").pictures.isEmpty())
        assertEquals("a  b", line("a <img center chord=Am/> b").text)
    }

    @Test
    fun `an id names a block or a file wherever the song defines it`() {
        assertEquals("late.png", line("a <img id=x/>\n\n{image: id=x src=late.png}").pictures.single().src)
        assertEquals(6.0, line("a <img id=x scale=3/>\n\n{start_of_svg: id=x scale=2}\n$SVG\n{end_of_svg}").pictures.single().scaleX)
        assertEquals("own.png", line("a <img id=x src=own.png/>\n\n{image: id=x src=late.png}").pictures.single().src)
        assertNull(line("a <img id=x src=own.png/>\n\n{start_of_svg: id=x}\n$SVG\n{end_of_svg}").pictures.single().svg)
        assertEquals(null to null, line("a <img id=gone/> b").pictures.single().let { it.svg to it.src })
    }

    @Test
    fun `a picture knows whether the chord beside it is written after it`() {
        assertEquals(listOf(true, false), listOf("a <img id=x/>[G]b", "a [G]<img id=x/>b").map { line(it).pictures.single().isBeforeChords })
    }

    @Test
    fun `transposing and prettifying keep the tag and the block`() {
        val moved = ChordProTransposer.transposeText(FERMATA, 2)
        assertEquals(FERMATA.replace("[A]", "[B]").replace("[G]", "[A]"), moved)
        val pretty = ChordProPrettifier.prettify(FERMATA)
        assertTrue(TAG in pretty)
        assertTrue(FERMATA.substringAfter("\n\n").trim() in pretty, pretty)
    }

    @Test
    fun `brackets in a tag are part of it and no chord`() {
        val song = """[Am]Hi <img src="Riff [Am].png"/> the[C]re <img src=photo[1].png/>"""
        val line = line(song)
        assertEquals("Hi  there ", line.text)
        assertEquals(listOf("Am", "C"), line.chords.map { it.name })
        assertEquals(listOf<String?>("Riff [Am].png", "photo[1].png"), line.pictures.map { it.src })
        assertEquals("""[Bm]Hi <img src="Riff [Am].png"/> the[D]re <img src=photo[1].png/>""", ChordProTransposer.transposeText(song, 2))
        assertTrue(line("""<img src="[Am].png"/>""").chords.isEmpty())
        assertEquals("a [Am b", line("""a [Am b<img src="].png"/>""").text)
    }

    @Test
    fun `words and chords written after a tag leave its brackets as they are`() {
        val raw = """Hi <img src="a [.png"/>there"""
        val typed = ChordProLyricWords.withWordsEdited(raw, line = 0, ChordProLyricEdit(4, 4, "x", chords = listOf(ChordProLyricEdit.Chord(position = 0, name = "G"))))
        assertTrue("""src="a [.png"""" in typed, typed)
        assertEquals(listOf("G"), ChordProParser.parseLyrics(typed).chords.map { it.name })
        val added = ChordProLyricChords.withChordAdded(raw, line = 0, position = 5, name = "C")
        assertEquals("""Hi <img src="a [.png"/>th[C]ere""", added)
    }

    @Test
    fun `a line of tags and brackets is read in one pass`() {
        listOf("<", "<img ", "<img a=\"", "<img a='[", "<img src=\"[a]\"/>[Am]", "[<img src=a/>").forEach { piece ->
            assertTakesTimeInProportion(wholeSize = 32_000, inputOf = { "[" + piece.repeat(it) }) { ChordProDirectives.brackets(it) }
        }
        assertTakesTimeInProportion(wholeSize = 32_000, inputOf = { "[A]".repeat(it) + "<img id=a>".repeat(it) }) { ChordProParser.parseLyrics(it) }
        assertTakesTimeInProportion(wholeSize = 32_000, inputOf = "["::repeat) { ChordProLineDirections.directionOfLineAt(it, 0) }
    }

    @Test
    fun `words typed around a picture keep it where the model says it is`() {
        val raws = listOf("Hold <img id=x/>[G]still now", "Hold [G]<img id=x/>still now", "<img id=x/>Hold still", "Hold on<img id=x/>", "[G]Ho<img id=x/>ld [C]still", "[A]<img id=x/>[B]a")
        raws.forEach { raw ->
            val parsed = ChordProParser.parseLyrics(raw)
            for (start in 0..parsed.text.length) for (end in start..parsed.text.length) for (words in listOf("", "x", "x y")) {
                val edit = ChordProLyricEdit(start, end, words)
                val written = ChordProLyricWords.withWordsEdited(raw, line = 0, edit)
                assertEquals(1, Regex("<img id=x/>").findAll(written).count(), "$raw $start $end")
                if (written.isBlank() || written.startsWith(" ")) continue
                val expected = ChordProLyricWords.lyricsEdited(parsed, edit)
                val after = ChordProParser.parseLyrics(written)
                if (after.text == expected.text && after.chords == expected.chords) assertEquals(expected.pictures, after.pictures, "$raw [$start, $end) '$words' $written")
            }
        }
    }

    private companion object {
        const val TAG = """<img id="fermata" scale=0.25 w=0 dy=14/>"""
        const val SVG = "<svg xmlns=\"http://www.w3.org/2000/svg\" version=\"1.0\" width=\"56\" height=\"31\">\n<path d=\"M0 31a28 31 0 0 1 56 0z\"/>\n</svg>"
        const val FERMATA = "Nine [A]months or [G]better ${TAG}still\n\n{start_of_svg}\nid=fermata\n$SVG\n{end_of_svg}"
    }
}
