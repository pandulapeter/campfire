/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.search

import com.pandulapeter.campfire.data.model.library.normalizedToNfc
import com.pandulapeter.campfire.domain.api.text.foldedForSorting
import com.pandulapeter.campfire.testing.HardName
import com.pandulapeter.campfire.testing.HardText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SearchHighlightTest {

    private val normalize = { text: String -> text.lowercase().replace('é', 'e').filter { it.isLetterOrDigit() } }

    private fun marked(query: String, text: String) = assertNotNull(SearchHighlight.of(query, normalize)).rangesIn(text).map(text::substring)

    @Test
    fun `every place that holds the query is marked whatever its case and accents`() {
        assertEquals(listOf("Été", "été"), marked("ete", "Été, un été"))
        assertEquals(emptyList(), marked("etex", "Été, un été"))
    }

    @Test
    fun `the punctuation and spaces the search ignores are marked between letters but not around them`() {
        assertEquals(listOf("AC/DC"), marked("ac dc", "(AC/DC)"))
        assertEquals(listOf("Don't St"), marked("dontst", "Don't Stop"))
    }

    @Test
    fun `letters printed as one are marked whole wherever the search ends in them`() {
        val spellingOut = { text: String -> normalize(text).replace("\uFB01", "fi") }
        fun marked(query: String) = assertNotNull(SearchHighlight.of(query, spellingOut)).rangesIn("a \uFB01re").map("a \uFB01re"::substring)
        assertEquals(listOf("\uFB01"), marked("fi"))
        assertEquals(listOf("\uFB01re"), marked("ire"))
    }

    @Test
    fun `an accent written after its letter is marked with it`() {
        assertEquals(listOf("e\u0301"), marked("e", "e\u0301a"))
    }

    @Test
    fun `a letter with a form of its own at the end of a word is marked whichever form was typed`() {
        // Lowercasing a whole word gives a capital sigma its final form, which a letter lowercased alone never takes.
        val foldingSigma = { text: String -> normalize(text).replace('ς', 'σ') }
        fun marked(query: String, text: String) = assertNotNull(SearchHighlight.of(query, foldingSigma)).rangesIn(text).map(text::substring)
        assertEquals(listOf("ΟΔΟΣ"), marked("οδος", "ΟΔΟΣ ΟΝΕΙΡΩΝ"))
        assertEquals(listOf("οδος"), marked("ΟΔΟΣ", "οδος ονειρων"))
        assertEquals(listOf("ΟΝΕΙΡΩΝ", "ΟΔΟΣ"), marked("οδος ονειρων", "ΟΝΕΙΡΩΝ ΟΔΟΣ"))
    }

    @Test
    fun `a word is marked whichever form of its letters and its apostrophe was typed`() {
        val folding = { text: String -> foldedForSorting(text).filter { it.isLetterOrDigit() } }
        fun marked(query: String, text: String) = assertNotNull(SearchHighlight.of(query, folding)).rangesIn(text).map(text::substring)
        listOf("п'ят", "п’ят", "п\u02BCят").forEach { assertEquals(listOf("П\u02BCят"), marked(it, "О, П\u02BCятниця!")) }
        assertEquals(listOf("\u064A\u0643\u064A"), marked("\u06CC\u06A9\u06CC", "( \u064A\u0643\u064A )"))
        assertEquals(listOf("ніч", "П\u02BCятниця"), marked("п'ятниця ніч", "ніч, П\u02BCятниця"))
    }

    @Test
    fun `places that overlap are marked once`() {
        assertEquals(listOf("ana"), marked("ana", "banana"))
    }

    @Test
    fun `words in another order are marked where all of them are there`() {
        assertEquals(listOf("ris", "sun"), marked("sun ris", "They call the rising sun"))
        assertEquals(emptyList(), marked("sun moon", "They call the rising sun"))
    }

    @Test
    fun `a query with nothing to search for marks nothing`() {
        assertNull(SearchHighlight.of(" ...", normalize))
    }

    @Test
    fun `a letter spelled as one character is marked where it is spelled as two and the other way around`() {
        val composing = { text: String -> text.normalizedToNfc().lowercase().filter { it.isLetterOrDigit() } }
        listOf(HardName.HUNGARIAN to HardName.HUNGARIAN_DECOMPOSED, HardName.CYRILLIC to HardName.CYRILLIC_DECOMPOSED, HardName.KOREAN to HardName.KOREAN_DECOMPOSED).forEach { (composed, decomposed) ->
            assertEquals(listOf(decomposed.text), assertNotNull(SearchHighlight.of(composed.text, composing)).rangesIn(decomposed.text).map(decomposed.text::substring))
            assertEquals(listOf(composed.text), assertNotNull(SearchHighlight.of(decomposed.text, composing)).rangesIn(composed.text).map(composed.text::substring))
        }
    }

    @Test
    fun `any name typed is marked where it stands in any text`() = HardName.entries.forEach { typed ->
        val highlight = SearchHighlight.of(typed.text, normalize) ?: return@forEach
        assertEquals(typed.text.filter { it.isLetterOrDigit() }, highlight.rangesIn(typed.text).joinToString("") { typed.text.substring(it) }.filter { it.isLetterOrDigit() }, typed.name)
        (HardName.entries.map { it.text } + HardText.entries.map { it.text }).forEach { text ->
            val ranges = highlight.rangesIn(text)
            assertTrue(ranges.all { it.first in text.indices && it.last in text.indices } && ranges.zipWithNext().all { (first, second) -> first.last < second.first }, "$typed in ${text.take(50)}: $ranges")
        }
    }
}
