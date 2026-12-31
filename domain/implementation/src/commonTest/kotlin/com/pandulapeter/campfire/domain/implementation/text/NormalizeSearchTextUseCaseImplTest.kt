/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.text

import com.pandulapeter.campfire.data.model.library.normalizedToNfc
import com.pandulapeter.campfire.testing.HardName
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

internal class NormalizeSearchTextUseCaseImplTest {

    private val normalizeSearchText = NormalizeSearchTextUseCaseImpl(normalizeText = NormalizeTextUseCaseImpl())

    @Test
    fun `punctuation and spaces are ignored`() {
        assertEquals("ymca", normalizeSearchText("Y.M.C.A."))
        assertEquals("acdc", normalizeSearchText("AC/DC"))
        assertEquals("acdc", normalizeSearchText(" ac dc "))
        assertEquals("dontstopmenow", normalizeSearchText("Don't Stop Me Now!"))
        assertEquals("rockroll", normalizeSearchText("Rock & Roll"))
    }

    @Test
    fun `accents and case are folded as for sorting`() {
        assertEquals("tukorfurogep", normalizeSearchText("Tükörfúrógép"))
        assertEquals("катюша", normalizeSearchText("Катюша"))
    }

    @Test
    fun `an arabic query finds a word stretched by tatweel or carrying the small marks of a religious text`() {
        assertEquals(normalizeSearchText("\u0633\u0644\u0627\u0645"), normalizeSearchText("\u0633\u0640\u0644\u0640\u0627\u0645"))
        assertEquals(normalizeSearchText("\u0645\u062d\u0645\u062f"), normalizeSearchText("\u0645\u062d\u0645\u062f\u0610"))
        assertEquals(normalizeSearchText("\u0627\u0644\u0644\u0647"), normalizeSearchText("\u0627\u0644\u0644\u0651\u0670\u0647\u06e1"))
    }

    @Test
    fun `an unpointed hebrew query finds the pointed word`() {
        assertTrue(normalizeSearchText("שָׁלוֹם עֲלֵיכֶם").contains(normalizeSearchText("שלום")))
    }

    @Test
    fun `a word typed with its final letter finds it inside a longer word`() {
        assertTrue(normalizeSearchText("שלומית").contains(normalizeSearchText("שלום")))
    }

    @Test
    fun `a greek query finds a word whatever its accents and its final sigma`() {
        assertEquals(normalizeSearchText("αγαπη"), normalizeSearchText("Αγάπη"))
        assertEquals(normalizeSearchText("προυπολογισμος"), normalizeSearchText("ΠΡΟΫΠΟΛΟΓΙΣΜΟΣ"))
        assertTrue(normalizeSearchText("Οδοσήμανση").contains(normalizeSearchText("οδός")))
    }

    @Test
    fun `a persian word is found whichever keyboard typed its letters and digits`() {
        listOf(
            "\u06CC\u06A9\u06CC" to "\u064A\u0643\u064A",
            "\u06CC\u06A9\u06CC" to "\u0649\u0643\u0649",
            "\u0632\u062E\u0645\u06C0" to "\u0632\u062E\u0645\u0647\u0654",
            "\u06F1\u06F2 \u0633\u062A\u0627\u0631\u0647" to "12 \u0633\u062A\u0627\u0631\u0647",
            "\u06F1\u06F2" to "\u0661\u0662",
            "\u0645\u06CC\u200C\u062E\u0648\u0627\u0647\u0645" to "\u0645\u064A\u062E\u0648\u0627\u0647\u0645",
        ).forEach { (persian, other) -> assertEquals(normalizeSearchText(persian), normalizeSearchText(other)) }
    }

    @Test
    fun `a ukrainian word is found whichever apostrophe it is typed with or without one`() {
        listOf("п'ят", "п’ят", "п\u02BCят", "пят").forEach { typed ->
            listOf("П'ятниця", "П’ятниця", "П\u02BCятниця").forEach { title -> assertTrue(normalizeSearchText(title).startsWith(normalizeSearchText(typed)), "$typed in $title") }
        }
    }

    @Test
    fun `romanian commas and cedillas and hebrew geresh and quotes are found by each other`() {
        assertEquals(normalizeSearchText("Știință și țară"), normalizeSearchText("Ştiinţă şi ţară"))
        assertEquals(normalizeSearchText("ג\u05F3ורג\u05F3 צה\u05F4ל"), normalizeSearchText("ג'ורג' צה\"ל"))
    }

    @Test
    fun `letters that only look alike are kept apart`() {
        listOf("\u0622" to "\u0627", "ґ" to "г", "ї" to "і", "й" to "и", "є" to "е").forEach { (one, other) ->
            assertNotEquals(normalizeSearchText(one), normalizeSearchText(other))
        }
    }

    @Test
    fun `marks of other scripts are kept`() {
        assertEquals("नमस्ते", normalizeSearchText("नमस्ते"))
    }

    @Test
    fun `letters printed as one are found by the letters typed`() {
        assertEquals("fire office flow difficult ruffle".replace(" ", ""), normalizeSearchText("\uFB01re o\uFB03ce \uFB02ow di\uFB03cult ru\uFB04e"))
        assertEquals("offstst", normalizeSearchText("o\uFB00 \uFB05 \uFB06"))
    }

    @Test
    fun `text with nothing searchable is empty`() {
        assertEquals("", normalizeSearchText(" ... "))
    }

    @Test
    fun `a name is found by itself typed in any case and in either Unicode form`() {
        HardName.entries.forEach { name ->
            val folded = normalizeSearchText(name.text)
            // A capital that is two letters (`ﬁ` is `FI`) does not say which one it was.
            val capitals = name.text.uppercase().takeIf { it.length == name.text.length } ?: name.text
            listOf(name.text.normalizedToNfc(), capitals, name.text.lowercase()).forEach { typed ->
                assertEquals(folded, normalizeSearchText(typed), "$name typed as \"$typed\"")
            }
            assertEquals(folded, normalizeSearchText(folded), name.name)
        }
        listOf(
            HardName.HUNGARIAN to HardName.HUNGARIAN_DECOMPOSED,
            HardName.CYRILLIC to HardName.CYRILLIC_DECOMPOSED,
            HardName.KOREAN to HardName.KOREAN_DECOMPOSED,
            HardName.PERSIAN to HardName.PERSIAN_ON_ARABIC_KEYS,
            HardName.UKRAINIAN to HardName.UKRAINIAN_STRAIGHT_APOSTROPHE,
        ).forEach { (one, other) ->
            assertEquals(normalizeSearchText(one.text), normalizeSearchText(other.text), one.name)
        }
    }
}
