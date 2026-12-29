/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.text

import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GraphemesTest {

    private fun clustersOf(text: String) = Graphemes.boundaries(text).toList().zipWithNext { start, end -> text.substring(start, end) }

    @Test
    fun `a Devanagari syllable keeps its vowel sign and a conjunct its consonants`() {
        assertEquals(listOf("न", "म", "स्ते"), clustersOf("नमस्ते"))
        assertEquals(listOf("म", "हा", "रा", "ष्ट्र"), clustersOf("महाराष्ट्र"))
        assertEquals(listOf("क्ष", "त्रि", "य"), clustersOf("क्षत्रिय"))
        assertEquals(listOf("तु", "म", " ", "ही", " ", "हो"), clustersOf("तुम ही हो"))
    }

    @Test
    fun `the other Indic scripts keep their syllables whole`() {
        assertEquals(listOf("আ", "মা", "র", " ", "সো", "না", "র", " ", "বাং", "লা"), clustersOf("আমার সোনার বাংলা"))
        assertEquals(listOf("ਪ੍ਰੀ", "ਤ"), clustersOf("ਪ੍ਰੀਤ"))
        assertEquals(listOf("த", "மி", "ழ்"), clustersOf("தமிழ்"))
        assertEquals(listOf("தெ", "லு", "கு"), clustersOf("தெலுகு"))
        assertEquals(listOf("తె", "లు", "గు"), clustersOf("తెలుగు"))
        assertEquals(listOf("ಕ", "ನ್ನ", "ಡ"), clustersOf("ಕನ್ನಡ"))
        assertEquals(listOf("മ", "ല", "യാ", "ളം"), clustersOf("മലയാളം"))
    }

    @Test
    fun `a Tamil pulli ends its syllable`() {
        assertEquals(listOf("ப", "க்", "க", "ம்"), clustersOf("பக்கம்"))
    }

    @Test
    fun `Thai keeps its vowels and tone marks on their consonant`() {
        assertEquals(listOf("น้ำ"), clustersOf("น้ำ"))
        assertEquals(listOf("ไ", "ม่"), clustersOf("ไม่"))
    }

    @Test
    fun `Arabic and Hebrew keep their points on their letters`() {
        assertEquals(listOf("سَ", "ل", "ا", "م"), clustersOf("سَلام"))
        assertEquals(listOf("שָׁ", "ל", "וֹ", "ם"), clustersOf("שָׁלוֹם"))
    }

    @Test
    fun `a decomposed Vietnamese vowel is one cluster as its precomposed form is`() {
        assertEquals(listOf("V", "i", "ệ", "t"), clustersOf("Việt"))
        assertEquals(listOf("V", "i", "ệ", "t"), clustersOf("Việt"))
        assertEquals(Graphemes.width("Việt"), Graphemes.width("Việt"))
    }

    @Test
    fun `Hangul jamo make up one syllable`() {
        assertEquals(listOf("한", "국"), clustersOf("한국"))
        assertEquals(listOf("한", "국"), clustersOf("한국"))
    }

    @Test
    fun `emoji keep their modifiers and their joined parts and their flags whole`() {
        assertEquals(listOf("👍🏽", " ", "👨‍👩‍👧", " ", "🇭🇺", "🇷🇴", " ", "❤️", "1️⃣"), clustersOf("👍🏽 👨‍👩‍👧 🇭🇺🇷🇴 ❤️1️⃣"))
    }

    @Test
    fun `CR LF is one cluster and a control character is one of its own`() {
        assertEquals(listOf("a", "\r\n", "b", "‎", "c"), clustersOf("a\r\nb‎c"))
    }

    @Test
    fun `a position inside a cluster belongs to its start`() {
        val text = "नमस्ते"
        assertEquals(2, Graphemes.clusterStart(text, 4))
        assertEquals(2, Graphemes.clusterStart(text, 2))
        assertTrue(Graphemes.isBoundary(text, 1))
        assertFalse(Graphemes.isBoundary(text, 3))
        assertEquals(text.length, Graphemes.clusterStart(text, text.length))
        assertEquals(0, Graphemes.clusterStart("👍🏽", 3))
    }

    @Test
    fun `marks over or under a letter take no column while a vowel sign beside it takes one and wide characters and emoji two`() {
        assertEquals(4, Graphemes.width("नमस्ते"))
        assertEquals(8, Graphemes.width("महाराष्ट्र"))
        assertEquals(4, Graphemes.width("தமிழ்"))
        assertEquals(2, Graphemes.width("น้ำ"))
        assertEquals(2, Graphemes.width("ນ້ຳ"))
        assertEquals(4, Graphemes.width("שָׁלוֹם"))
        assertEquals(4, Graphemes.width("你好"))
        assertEquals(4, Graphemes.width("한국"))
        assertEquals(2, Graphemes.width("한"))
        assertEquals(6, Graphemes.width("こんにちは".take(3)))
        assertEquals(2, Graphemes.width("👨‍👩‍👧"))
        assertEquals(2, Graphemes.width("👍🏽"))
        assertEquals(4, Graphemes.width("🇭🇺🇷🇴"))
        assertEquals(2, Graphemes.width("❤️"))
        assertEquals(1, Graphemes.width("©"))
        assertEquals(1, Graphemes.width("́"))
        assertEquals(0, Graphemes.width("‎"))
    }

    @Test
    fun `a text cut to a length ends at the end of a letter`() {
        assertEquals("fire", Graphemes.take("fire", 4))
        assertEquals("fire", Graphemes.take("fire🔥", 5))
        assertEquals("fire🔥", Graphemes.take("fire🔥🔥", 7))
        assertEquals("a", Graphemes.take("ae\u0301", 2))
        assertEquals("a", Graphemes.take("a👨‍👩‍👧", 6))
        assertEquals("", Graphemes.take("🔥", 1))
        // One letter with more marks than the limit has room for keeps those that fit.
        assertEquals("e" + "\u0301".repeat(9), Graphemes.take("e" + "\u0301".repeat(20), 10))
        assertEquals("", Graphemes.take("fire", 0))
    }

    @Test
    fun `a long line without whitespace is cut into clusters in time in proportion to its length`() {
        assertTakesTimeInProportion(wholeSize = 64_000, inputOf = { length -> "नमस्ते".repeat(length / 6) }) { line ->
            var index = 0
            while (index < line.length) index = Graphemes.clusterEnd(line, index)
        }
    }
}
