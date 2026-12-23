/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.onboarding

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import kotlin.test.Test
import kotlin.test.assertEquals

class OnboardingSongPreviewTest {

    @Test
    fun `the chords are shown as written where the accidentals are left alone`() {
        assertEquals(listOf("E", "E7", "A", "E", "E", "C♯m", "B"), namesIn(ChordNotation.STANDARD, UserPreferences.Accidentals.ORIGINAL))
    }

    @Test
    fun `flats respell the black key chord`() {
        assertEquals("D♭m", namesIn(ChordNotation.STANDARD, UserPreferences.Accidentals.FLATS)[SIXTH])
    }

    @Test
    fun `the accidentals are applied before the notation`() {
        val names = namesIn(ChordNotation.LATIN, UserPreferences.Accidentals.FLATS)
        assertEquals("Re♭m", names[SIXTH])
        assertEquals("Si", names.last())
    }

    @Test
    fun `german turns the fifth into an h`() {
        assertEquals("H", namesIn(ChordNotation.GERMAN, UserPreferences.Accidentals.SHARPS).last())
    }

    @Test
    fun `a numbering counts every chord from the key whatever the accidentals`() {
        assertEquals(
            namesIn(ChordNotation.NASHVILLE, UserPreferences.Accidentals.SHARPS),
            namesIn(ChordNotation.NASHVILLE, UserPreferences.Accidentals.FLATS),
        )
    }

    @Test
    fun `sargam names every chord by its swara with the key as sa`() {
        assertEquals(
            listOf("Sa", "Sa7", "Ma", "Sa", "Sa", "Dham", "Pa"),
            namesIn(ChordNotation.SARGAM, UserPreferences.Accidentals.ORIGINAL),
        )
    }

    /** The names of the preview's chords, in the order they are played. */
    private fun namesIn(notation: ChordNotation, accidentals: UserPreferences.Accidentals) =
        onboardingPreviewLines(notation, accidentals).flatMap { line -> line.chords.map { it.name } }

    private companion object {
        /** Where the C#m is among them. */
        const val SIXTH = 5
    }
}
