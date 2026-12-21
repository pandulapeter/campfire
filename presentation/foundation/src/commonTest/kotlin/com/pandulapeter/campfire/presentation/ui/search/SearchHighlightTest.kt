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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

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
}
