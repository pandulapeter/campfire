/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro

import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.text.Graphemes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChordProParserClusterTest {

    private fun line(text: String) = (ChordProParser.parse(text).blocks.single() as ChordProBlock.Section).lines.single() as ChordProLine.Lyrics

    private fun placed(text: String) = line(text).let { line -> line.text to line.chords.map { it.position to it.name } }

    @Test
    fun `a chord written inside a Devanagari conjunct stands before the syllable`() {
        assertEquals("नमस्ते" to listOf(2 to "G"), placed("नमस[G]्ते"))
        assertEquals("नमस्ते" to listOf(2 to "G"), placed("नमस्[G]ते"))
        assertEquals("नमस्ते" to listOf(2 to "G"), placed("नमस्त[G]े"))
    }

    @Test
    fun `a chord between two syllables stays where it was written`() {
        assertEquals("नमस्ते" to listOf(0 to "C", 2 to "G"), placed("[C]नम[G]स्ते"))
        assertEquals("Hello" to listOf(3 to "G"), placed("Hel[G]lo"))
    }

    @Test
    fun `a chord inside a syllable of any script stands before it`() {
        assertEquals(listOf(0 to "Am"), placed("น้[Am]ำ").second)
        assertEquals(listOf(1 to "A"), placed("ಕನ[A]್ನಡ").second)
        assertEquals(listOf(0 to "E"), placed("ס[E]ָלַח").second)
        assertEquals(listOf(2 to "F"), placed("Vie[F]̣̂t").second)
        assertEquals(listOf(0 to "G"), placed("ᄒ[G]ᅡᆫ").second)
        assertEquals(listOf(0 to "C"), placed("👍[C]🏽").second)
        assertEquals(listOf(0 to "C"), placed("\uD83D[C]\uDC4D").second)
        assertEquals(listOf(0 to "D"), placed("👨‍[D]👩‍👧").second)
    }

    @Test
    fun `every chord of a line in any script stands on a cluster boundary`() {
        val lines = listOf(
            "तु[C]म ही [G]हो, अब [Am]तुम ही [F]हो",
            "আমা[D]র সো[A]নার বাং[G]লা",
            "ਤੂੰ [C]ਮੇ[G]ਰਾ ਪ੍[F]ਰੀਤ",
            "எ[C]ன் கா[G]த[Am]லே",
            "నీ[D]వే నా [G]ప్రా[A]ణం",
            "ನೀ[C]ನೇ ನ[G]ನ್[F]ನ ಜೀ[C]ವ",
            "എ[G]ന്റെ [C]മ[D]നസ്സി[G]ൽ",
            "รัก[C]เธอ ห[G]มด[Am]ใจ",
            "يا [Am]حبي[Dm]بي",
            "Tình [C]yê[G]u ơ[Am]i",
            "사[C]랑[G]해 [F]요",
            "我[C]爱[G]你",
        )
        lines.forEach { text ->
            val line = line(text)
            line.chords.forEach { chord -> assertTrue(Graphemes.isBoundary(line.text, chord.position), "$text: ${chord.name}") }
        }
    }
}
