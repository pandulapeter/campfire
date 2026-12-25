/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.scales

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.scales.ScaleFamily
import com.pandulapeter.campfire.chordpro.scales.Scales
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScaleLibraryTest {

    @Test
    fun `the first chip lists the common scales and every other one a family`() {
        assertEquals(Scales.common, scaleLibraryScales(0))
        ScaleFamily.entries.forEachIndexed { index, family -> assertEquals(Scales.of(family), scaleLibraryScales(index + 1)) }
    }

    @Test
    fun `a family index this version has no family for lists the common scales`() =
        assertEquals(Scales.common, scaleLibraryScales(ScaleFamily.entries.size + 1))

    private val hungarian = mapOf(
        "major" to "Dúr",
        "dorian" to "Dór",
        "phrygian_dominant" to "Fríg domináns",
        "dorian_sharp_4" to "Dór ♯4",
        "mixolydian_flat_6" to "Mixolíd \u2066♭6\u2069",
        "locrian_natural_6" to "Lokriszi ♮6",
        "diminished" to "Szűkített (egész–fél)",
    )

    private val hungarianAliases = mapOf("double_harmonic" to "Bizánci, Cigány dúr", "melodic_minor" to "Jazz-moll")

    private fun results(query: String, notation: ChordNotation = ChordNotation.STANDARD) = scaleLibraryResults(
        familyIndex = 3,
        query = query,
        keyName = "C",
        notation = notation,
        nameOf = { hungarian[it.id] ?: it.id },
        aliasesOf = { hungarianAliases[it.id] },
    )

    private fun search(query: String) = results(query).scales.map { it.id }

    @Test
    fun `a blank search lists the family picked in the key`() =
        assertEquals(ScaleLibraryResults("C", "", scaleLibraryScales(3)), results("  "))

    @Test
    fun `a search that starts with a note finds the rest on that note - whatever the key`() {
        val dorian = results("d dor")
        assertEquals("D", dorian.rootName)
        assertEquals("dor", dorian.query)
        assertTrue("dorian" in dorian.scales.map { it.id })
        assertEquals("F#", results("f#-dur").rootName)
        assertEquals("Bb", results("bb  mixolid").rootName)
        assertEquals("B", results("h dur", ChordNotation.GERMAN).rootName)
    }

    @Test
    fun `a search whose first word is no note alone is a name in the key`() {
        assertEquals(ScaleLibraryResults("C", "dor #4", listOf(Scales.all.first { it.id == "dorian_sharp_4" })), results("dor #4"))
        assertEquals("C", results("dm dor").rootName)
        assertEquals("C", results("d/f# dor").rootName)
    }

    @Test
    fun `a note the rest of which finds nothing is a name in the key`() {
        val found = results("a maqam")
        assertEquals("C", found.rootName)
        assertEquals("a maqam", found.query)
        assertTrue(found.scales.isEmpty())
    }

    @Test
    fun `a search finds scales of every family by their name - ignoring case and accents`() {
        assertEquals(listOf("dorian", "dorian_sharp_4", "phrygian_dominant", "mixolydian_flat_6"), search("DO").filter { it in hungarian })
        assertEquals("major", search("dur").first())
        assertTrue("phrygian_dominant" in search("fríg"))
    }

    @Test
    fun `a search finds a scale by another name - after the ones found by theirs`() {
        assertEquals(listOf("phrygian_dominant", "double_harmonic"), search("hijaz"))
        val ionian = search("ionian")
        assertEquals("major", ionian.last())
    }

    @Test
    fun `a search finds a scale by another name in the app’s language`() {
        assertEquals(listOf("double_harmonic"), search("cigany dur"))
        assertEquals(listOf("melodic_minor"), search("jazz-moll"))
        assertTrue("melodic_minor" in search("jazz minor"))
    }

    @Test
    fun `a search finds a scale by its signs typed as a keyboard has them`() {
        assertEquals(listOf("dorian_sharp_4"), search("dor #4"))
        assertEquals(listOf("mixolydian_flat_6"), search("mixolid b6"))
        assertEquals(listOf("locrian_natural_6"), search("lokriszi 6"))
        assertTrue("locrian_natural_6" in search("locrian natural 6"))
        assertEquals(listOf("diminished"), search("egesz-fel"))
    }

    @Test
    fun `a half-typed Greek name in capitals is found when it ends in a sigma`() {
        val results = scaleLibraryResults(
            familyIndex = 0,
            query = "ΠΕΡΣ",
            keyName = "C",
            notation = ChordNotation.STANDARD,
            nameOf = { if (it.id == "dorian") "Περσική" else it.id },
            aliasesOf = { null },
        )
        assertEquals(listOf("dorian"), results.scales.map { it.id })
    }

    @Test
    fun `a search no scale matches finds nothing`() = assertTrue(search("maqam").isEmpty())
}
