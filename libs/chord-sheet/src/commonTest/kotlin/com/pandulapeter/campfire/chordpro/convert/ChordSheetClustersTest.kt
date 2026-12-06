/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Chord rows over lyrics in every script, read by the columns a monospace display gives the lyric's clusters. */
class ChordSheetClustersTest {

    private fun convert(text: String) = ChordSheetConverter.convert(ChordSheet.ofPlainText(text), guessesTitle = false).single().trimEnd()

    @Test
    fun `a vowel sign drawn beside its consonant takes a column of a Hindi lyric and one over or under it none`() {
        assertEquals("[C]तुम [G]ही [Am]हो", convert("C  G  Am\nतुम ही हो"))
    }

    @Test
    fun `a conjunct takes a column a consonant and is never cut by a chord`() {
        assertEquals("[C]नमस्ते [G]दुनि[D]या", convert("C    G  D\nनमस्ते दुनिया"))
        // Over the conjunct's second consonant, the chord is the syllable's.
        assertEquals("[C]नम[G]स्ते दुनिया", convert("C  G\nनमस्ते दुनिया"))
        assertEquals("[C]महारा[G]ष्ट्र", convert("C    G\nमहाराष्ट्र"))
        assertEquals("[C]महारा[G]ष्ट्र", convert("C      G\nमहाराष्ट्र"))
    }

    @Test
    fun `the other Indic scripts are read by their syllables`() {
        assertEquals("[C]আমার [G]সোনার [D]বাংলা", convert("C    G     D\nআমার সোনার বাংলা"))
        assertEquals("[C]ਤੂੰ [G]ਮੇਰਾ [D]ਪ੍ਰੀਤ", convert("C G   D\nਤੂੰ ਮੇਰਾ ਪ੍ਰੀਤ"))
        assertEquals("[C]எந்தன் [G]காத[D]லே", convert("C    G  D\nஎந்தன் காதலே"))
        assertEquals("[C]నీవే [G]నా [D]ప్రా[A]ణం", convert("C  G D A\nనీవే నా ప్రాణం"))
        assertEquals("[C]ನನ್ನ [G]ಜೀವ", convert("C   G\nನನ್ನ ಜೀವ"))
        assertEquals("[C]എന്റെ [G]മന[D]സ്സിൽ", convert("C    G D\nഎന്റെ മനസ്സിൽ"))
    }

    @Test
    fun `Thai tone marks and vowels above take no column - sara am takes one`() {
        assertEquals("[C]รักเธอ[G]หมดใจ", convert("C    G\nรักเธอหมดใจ"))
        assertEquals("[C]น้ำใจ[G]ของเธอ", convert("C   G\nน้ำใจของเธอ"))
        assertEquals("[C]น้ำ[G]ตา[Am]ไหลริน[F]ทุกคืน", convert("C G Am   F\nน้ำตาไหลรินทุกคืน"))
    }

    @Test
    fun `a decomposed Vietnamese accent takes no column`() {
        assertEquals("[C]Tình [G]yêu [Am]ơi", convert("C    G   Am\nTình yêu ơi"))
    }

    @Test
    fun `CJK and Hangul take two columns each`() {
        assertEquals("[C]我[G]爱[Am]你 [F]中国", convert("C G Am F\n我爱你 中国"))
        assertEquals("[C]사랑[G]해요", convert("C   G\n사랑해요"))
        // Over a wide character’s right half, the chord is still that character’s.
        assertEquals("[C]我[G]爱你", convert("C  G\n我爱你"))
    }

    @Test
    fun `an emoji joined of several takes two columns`() {
        assertEquals("[C]Hi 👨‍👩‍👧 [G]there", convert("C     G\nHi 👨‍👩‍👧 there"))
        assertEquals("[C]Hi 👍🏽 [G]there", convert("C     G\nHi 👍🏽 there"))
        assertEquals("[C]🇭🇺🇷🇴 [G]szia", convert("C     G\n🇭🇺🇷🇴 szia"))
    }

    @Test
    fun `a joiner after a Latin letter or a space is left out - one after a letter of a joining script stays`() {
        assertEquals("[Am]Hello [G]my friend", convert("Am\u200c   G\u200d\nHello my friend"))
        assertFalse('\u200c' in convert("C        G\nHello beau\u200ctiful world"))
        assertEquals("[C]\u0915\u094d\u200d\u0937 \u0924\u094d\u0930 [G]\u091c\u094d\u091e", convert("C     G\n\u0915\u094d\u200d\u0937 \u0924\u094d\u0930 \u091c\u094d\u091e"))
        val persian = "\u0645\u06cc\u200c\u062e\u0648\u0627\u0647\u0645"
        assertTrue(persian in convert("C        G\n$persian \u062a\u0648 \u0631\u0627"))
    }

    @Test
    fun `chords set by a page before characters come back to the same syllables in every script`() {
        val lines = listOf(
            "[C]तुम [G]ही [Am]हो, अब [F]तुम ही हो",
            "[C]नमस्ते [G]दुनि[D]या",
            "[D]আমার [A]সোনার [G]বাংলা",
            "[C]ਤੂੰ [G]ਮੇਰਾ [F]ਪ੍ਰੀਤ",
            "[C]எந்தன் [G]காத[Am]லே",
            "[D]నీవే నా [G]ప్రా[A]ణం",
            "[C]ನನ್ನ [G]ಜೀವ",
            "[G]എന്റെ [C]മന[D]സ്സിൽ",
            "[C]รักเธอ [G]หมด[Am]ใจ",
            "[C]Tình [G]yêu [Am]ơi",
            "[C]사랑[G]해 [F]요",
            "[C]我[G]爱[Am]你",
            "[C]Hi 👨‍👩‍👧 [G]there",
        )
        lines.forEach { chordPro ->
            val lyrics = (ChordProParser.parse(chordPro).blocks.single() as ChordProBlock.Section).lines.single() as ChordProLine.Lyrics
            val html = buildString {
                append("<p>")
                var start = 0
                lyrics.chords.forEach { chord ->
                    append(lyrics.text, start, chord.position)
                    append("<span data-chord=\"${chord.name}\"></span>")
                    start = chord.position
                }
                append(lyrics.text.substring(start))
                append("</p>")
            }
            val sheet = ChordSheetHtml.chordSheetText(html)!!
            assertEquals(chordPro, convert(sheet), sheet)
        }
    }
}
