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

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.localization.isolatedLeftToRight
import com.pandulapeter.campfire.presentation.ui.backing.SungWordPlace
import com.pandulapeter.campfire.presentation.ui.backing.SungWords
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class InlineChordTextTest {

    @Test
    fun `the words before the first chord stay before the inline chord when lit`() {
        val inline = inlineTextOf("Oh, [G]give me a [D]home")
        assertEquals("Oh, ", inline.litOf(from = SungWordPlace.startOf(0), until = place(chord = 0, position = 4)))
        assertEquals("[G]give me a ", inline.litOf(from = place(chord = 0, position = 4), until = place(chord = 1, position = 14)))
    }

    @Test
    fun `chords with no word between them are lit one at a time`() {
        val inline = inlineTextOf("[G][C]word")
        assertEquals("[G]", inline.litOf(from = place(chord = 0, position = 0), until = place(chord = 1, position = 0)))
        assertEquals("[C]word", inline.litOf(from = place(chord = 1, position = 0), until = null))
    }

    @Test
    fun `a chord after the last word is lit by itself`() =
        assertEquals("[C]", inlineTextOf("[G]word[C]").litOf(from = place(chord = 1, position = 4), until = null))

    @Test
    fun `markup reaching over a chord sets the words on both sides of it and not the chord`() {
        val inline = inlineTextOf("<span color=\"red\">Hello [G]world</span> <b>and [C]on</b>")
        assertEquals("Hello [G]world and [C]on", inline.text.text)
        val chordsAndColors = inline.text.spanStyles.filter { it.item.color == CHORD_COLOR }.map { inline.text.text.substring(it.start, it.end) }
        assertEquals(listOf("[G]", "[C]"), chordsAndColors)
        val markup = inline.text.spanStyles.filter { it.item.color != CHORD_COLOR }
        assertEquals(listOf("Hello ", "world", "and ", "on"), markup.map { inline.text.text.substring(it.start, it.end) })
        assertEquals(listOf(null, null, FontWeight.Bold, FontWeight.Bold), markup.map { it.item.fontWeight })
    }

    @Test
    fun `a chord among Hebrew or Persian words is kept in its own order`() {
        listOf("שלום [G#]עולם" to "שלום ", "سلام [G#]دنیا" to "سلام ").forEach { (line, before) ->
            val inline = inlineTextOf(line, isRightToLeft = true)
            assertTrue(inline.text.text.startsWith(before + "[G#]".isolatedLeftToRight()), inline.text.text)
            assertEquals("[G#]".isolatedLeftToRight(), inline.text.text.substring(inline.chordRanges.single()))
        }
    }

    @Test
    fun `a chord on a word of the other direction stays on that word’s side`() {
        val (ltr, rtl) = "\u200E" to "\u200F"
        val (g, c) = "[G]".isolatedLeftToRight() to "[C]".isolatedLeftToRight()
        val latin = inlineTextOf("[G]Hello [C]world", isRightToLeft = true)
        assertEquals("$ltr${g}Hello $ltr${c}world", latin.text.text)
        assertEquals(listOf(g, c), latin.chordRanges.map { latin.text.text.substring(it) })
        assertEquals("$rtl${g}שלום", inlineTextOf("[G]שלום").text.text)
        assertEquals("Hello$c$ltr", inlineTextOf("Hello[C]", isRightToLeft = true).text.text)
    }

    @Test
    fun `a chord stays on the row of its word whatever that starts with`() {
        assertEquals("oh [C]\u2060(Oh)", inlineTextOf("oh [C](Oh)").text.text)
        assertEquals("[C]\u2060¿Qué", inlineTextOf("[C]¿Qué").text.text)
        assertEquals("[C]\u2060漢", inlineTextOf("[C]漢").text.text)
        assertEquals("Ama[G]\u2060[C]zing", inlineTextOf("Ama[G][C]zing").text.text)
        listOf("[C] word", "[C]word", "[Am][F]word", "[Am][F]").forEach { assertEquals(it, inlineTextOf(it).text.text) }
    }

    @Test
    fun `a chord row’s mark is never first on a row`() =
        assertEquals("[G] [C]\u00A0x4", inlineTextOf("[G] [C] x4").text.text)

    @Test
    fun `a chord is never broken after a sign in its name`() = listOf("D/" to "F#", "C-" to "7", "C\u2013" to "7", "C!" to "7", "C7(b9)" to "(#13)").forEach { (start, end) ->
        assertEquals("[$start\u2060$end]go", inlineTextOf("[$start$end]go").text.text)
    }

    @Test
    fun `a chord on a background leaves room for its name in place of its brackets`() {
        val inline = inlineTextOf("Hello [G]world [*softly]and [D/F#]on", hasBackgrounds = true)
        assertEquals("Hello \u00A0G\u00A0world [softly]and \u00A0D/\u2060F#\u00A0on", inline.text.text)
        val names = inline.chordRanges.filter { "[" !in inline.text.text.substring(it) }
        assertEquals(2, names.size)
        names.forEach { range ->
            val style = inline.text.spanStyles.single { it.start == range.first && it.end == range.last + 1 }
            assertEquals(Color.Transparent, style.item.color)
        }
    }

    @Test
    fun `a row of chords on backgrounds may still break between two of them`() =
        assertEquals("\u00A0Am\u00A0\u200B\u00A0F\u00A0", inlineTextOf("[Am][F]", hasBackgrounds = true).text.text)

    @Test
    fun `a screen reader hears the line as ChordPro writes it`() {
        assertEquals("שלום [D/F#]עולם", lineOf("שלום [D/F#]עולם").withChordsInline())
        assertEquals("[Am]There is a [C]house", lineOf("[Am]There is a [C]house").withChordsInline())
    }

    private fun place(chord: Int, position: Int) = SungWordPlace(line = 0, chord = chord, position = position)

    private fun lineOf(text: String) = ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Section>().single().lines.single() as ChordProLine.Lyrics

    private fun inlineTextOf(text: String, isRightToLeft: Boolean = false, hasBackgrounds: Boolean = false) =
        lineOf(text).inlineChordText(background = Color.White, isRightToLeft = isRightToLeft, hasBackgrounds = hasBackgrounds) { CHORD_COLOR }

    private fun InlineChordText.litOf(from: SungWordPlace, until: SungWordPlace?) =
        SungWords(from = from, until = until, color = null).rangeOn(line = 0, length = text.length, positionOf = sungText::positionOf)?.let { text.text.substring(it) }
}

private val CHORD_COLOR = Color.Blue
