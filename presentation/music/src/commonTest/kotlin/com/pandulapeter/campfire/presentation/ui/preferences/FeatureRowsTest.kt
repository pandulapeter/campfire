/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.preferences

import com.pandulapeter.campfire.data.model.preferences.AudienceSettings
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FeatureRowsTest {

    @Test
    fun `every row is there with the defaults and before the preferences are read`() {
        listOf(testPreferences(), null).forEach { preferences ->
            assertTrue(isDockMetronomeSwitchShown(preferences))
            assertTrue(isDockTunerSwitchShown(preferences))
            assertTrue(isScaleSuggestionsSwitchShown(preferences))
            assertTrue(isChordDegreesSwitchShown(preferences))
            assertTrue(areChordSpellingRowsShown(preferences))
            assertTrue(areSongCapoRowsShown(preferences))
            assertTrue(isSetlistsSectionShown(preferences))
            assertTrue(areChordRowsShown(preferences))
            assertTrue(areRowsOfChordsOverWordsShown(preferences))
            assertTrue(isDockSectionShown(preferences))
            assertTrue(isChordNamesRowShown(preferences))
            assertTrue(isAudienceSectionShown(preferences, isAudienceScreenSupported = true))
            assertTrue(isAudienceWordlessSectionsRowShown(preferences))
            assertTrue(isAudiencePlayedSectionRowShown(preferences))
        }
    }

    @Test
    fun `the audience section goes with the audience screen and with the songs - and is missing where there can be none`() {
        assertFalse(isAudienceSectionShown(testPreferences().copy(isAudienceScreenEnabled = false), isAudienceScreenSupported = true))
        assertFalse(isAudienceSectionShown(testPreferences().copy(areSongsEnabled = false), isAudienceScreenSupported = true))
        assertFalse(isAudienceSectionShown(testPreferences(), isAudienceScreenSupported = false))
    }

    @Test
    fun `the audience’s sections with nothing to sing are asked about only while sections are named`() =
        assertFalse(isAudienceWordlessSectionsRowShown(testPreferences().copy(audienceSettings = AudienceSettings(areSectionNamesShown = false))))

    @Test
    fun `the audience’s highlight of what is played is asked about only while there are backing tracks to play it`() =
        assertFalse(isAudiencePlayedSectionRowShown(testPreferences().copy(areBackingTracksEnabled = false)))

    @Test
    fun `the setlists section goes with the setlists and with the songs they need`() {
        assertFalse(isSetlistsSectionShown(testPreferences().copy(areSetlistsEnabled = false)))
        assertFalse(isSetlistsSectionShown(testPreferences().copy(areSongsEnabled = false)))
    }

    @Test
    fun `the metronome feature off hides the dock’s metronome switch`() =
        assertFalse(isDockMetronomeSwitchShown(testPreferences().copy(isMetronomeEnabled = false)))

    @Test
    fun `the scales feature off hides the scale suggestions`() =
        assertFalse(isScaleSuggestionsSwitchShown(testPreferences().copy(areScalesEnabled = false)))

    @Test
    fun `the chords off hide every row that needs them and keep the rest`() {
        val preferences = testPreferences().copy(areChordsEnabled = false)
        assertFalse(areChordRowsShown(preferences))
        assertFalse(areRowsOfChordsOverWordsShown(preferences))
        assertFalse(isScaleSuggestionsSwitchShown(preferences.copy(isChordLibraryEnabled = false)))
        assertFalse(isDockTunerSwitchShown(preferences))
        assertFalse(areSongCapoRowsShown(preferences))
        assertFalse(isChordNamesRowShown(preferences))
        assertTrue(isDockMetronomeSwitchShown(preferences))
        assertTrue(isDockSectionShown(preferences))
        assertTrue(isChordDegreesSwitchShown(preferences))
        assertFalse(isChordDegreesSwitchShown(preferences.copy(areScalesEnabled = false)))
    }

    @Test
    fun `the chords written inline hide the chord change lines and keep the rest`() {
        val preferences = testPreferences().copy(areChordsShownInline = true)
        assertFalse(areRowsOfChordsOverWordsShown(preferences))
        assertTrue(areChordRowsShown(preferences))
    }

    @Test
    fun `the chords off keep the scale suggestions while the chords tab’s sheets still end in scales`() {
        val preferences = testPreferences().copy(areChordsEnabled = false, isMetronomeEnabled = false)
        assertTrue(isScaleSuggestionsSwitchShown(preferences))
        assertTrue(isDockSectionShown(preferences))
    }

    @Test
    fun `the dock section goes once the chords and the metronome are both off`() =
        assertFalse(
            isDockSectionShown(testPreferences().copy(areChordsEnabled = false, isMetronomeEnabled = false, isChordLibraryEnabled = false)),
        )

    @Test
    fun `the degrees hide under a numbering and with the diagrams off unless a scale sheet can carry them`() {
        val noScales = testPreferences().copy(areScalesEnabled = false)
        assertFalse(isChordDegreesSwitchShown(noScales.copy(areChordDiagramsEnabled = false)))
        assertFalse(isChordDegreesSwitchShown(noScales.copy(chordSpelling = UserPreferences.ChordSpelling.Default.copy(notation = UserPreferences.Notation.NASHVILLE))))
        assertTrue(isChordDegreesSwitchShown(noScales))
    }

    @Test
    fun `chord names with a capo hide on the keyboard but capo keeps the key stays`() {
        val keyboard = testPreferences().copy(instrument = UserPreferences.Instrument.KEYBOARD)
        assertFalse(isChordNamesRowShown(keyboard))
        assertTrue(areSongCapoRowsShown(keyboard))
    }

    @Test
    fun `the names go once nothing shown names a chord`() {
        val nothing = testPreferences().copy(areChordsEnabled = false, isChordLibraryEnabled = false, areScalesEnabled = false)
        assertFalse(areChordSpellingRowsShown(nothing))
        assertTrue(areChordSpellingRowsShown(nothing.copy(areScalesEnabled = true)))
    }

    @Test
    fun `the chord diagrams off keep the tuner switch shown`() =
        assertTrue(isDockTunerSwitchShown(testPreferences().copy(areChordDiagramsEnabled = false)))

    @Test
    fun `the tuner switch does not depend on the metronome`() =
        assertTrue(isDockTunerSwitchShown(testPreferences().copy(isMetronomeEnabled = false, isDockMetronomeEnabled = false)))

    @Test
    fun `the tuner feature off hides the tuner switch`() =
        assertFalse(isDockTunerSwitchShown(testPreferences().copy(isTunerEnabled = false)))

    @Test
    fun `the degrees go only once neither a song nor a scale sheet’s chords could carry them`() {
        val noSongs = testPreferences().copy(areSongsEnabled = false)
        assertTrue(isChordDegreesSwitchShown(noSongs))
        assertFalse(isChordDegreesSwitchShown(noSongs.copy(areScalesEnabled = false)))
        assertFalse(isChordDegreesSwitchShown(noSongs.copy(isChordLibraryEnabled = false)))
    }

    @Test
    fun `the capo rows go with the songs and the notation once nothing names a chord`() {
        val noSongs = testPreferences().copy(areSongsEnabled = false)
        assertFalse(areSongCapoRowsShown(noSongs))
        assertTrue(areChordSpellingRowsShown(noSongs.copy(areScalesEnabled = false)))
        assertFalse(areChordSpellingRowsShown(noSongs.copy(areScalesEnabled = false, isChordLibraryEnabled = false)))
    }
}
