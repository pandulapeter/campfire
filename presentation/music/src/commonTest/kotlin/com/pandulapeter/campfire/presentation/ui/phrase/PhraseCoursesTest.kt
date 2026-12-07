/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.phrase

import com.pandulapeter.campfire.chordpro.model.ChordTuning
import com.pandulapeter.campfire.chordpro.model.ChordVoicing
import com.pandulapeter.campfire.tuner.api.model.InstrumentTuning
import com.pandulapeter.campfire.tuner.api.model.StringCourses
import kotlin.test.Test
import kotlin.test.assertEquals

class PhraseCoursesTest {

    private val openE = ChordVoicing.Fretted(listOf(0, 2, 2, 1, 0, 0))

    @Test
    fun `a twelve-string doubles its four lowest strings an octave up and its two highest in unison`() = assertEquals(
        listOf(52, 59, 64, 68, 59, 64),
        openE.soundingPartners(ChordTuning.GUITAR, capo = 0, courses = StringCourses.TWELVE_STRING),
    )

    @Test
    fun `a course’s second string is fretted and capoed with its first and muted with it`() = assertEquals(
        listOf(59, 64, 71, 64, 68),
        ChordVoicing.Fretted(listOf(null, 0, 0, 2, 3, 2)).soundingPartners(ChordTuning.GUITAR, capo = 2, courses = StringCourses.TWELVE_STRING),
    )

    @Test
    fun `single strings and keys have no second strings`() {
        assertEquals(List(6) { null }, openE.soundingPartners(ChordTuning.GUITAR, capo = 0, courses = StringCourses.SINGLE))
        assertEquals(emptyList(), ChordVoicing.Keys(listOf(0, 4, 7)).soundingPartners(ChordTuning.KEYBOARD, capo = 0, courses = StringCourses.SINGLE))
    }

    @Test
    fun `a scale note takes the course of the highest string not above it`() = assertEquals(
        listOf(43 + 12, 55 + 12, 60, 64),
        scalePartnersOf(listOf(43, 55, 60, 64), StringCourses.TWELVE_STRING, InstrumentTuning.GUITAR),
    )

    @Test
    fun `a note under every string takes the lowest string’s course`() =
        assertEquals(listOf(48), scalePartnersOf(listOf(36), StringCourses.TWELVE_STRING, InstrumentTuning.GUITAR))

    @Test
    fun `a mandolin doubles every scale note in unison`() =
        assertEquals(listOf(60, 67, 72), scalePartnersOf(listOf(60, 67, 72), StringCourses.UNISON_PAIRS, InstrumentTuning.MANDOLIN))

    @Test
    fun `single strings double no scale note`() =
        assertEquals(listOf(null, null), scalePartnersOf(listOf(60, 62), StringCourses.SINGLE, InstrumentTuning.GUITAR))
}
