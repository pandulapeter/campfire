/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs

import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import kotlin.test.Test
import kotlin.test.assertEquals

class PreferencesPagesTest {

    @Test
    fun `song details shows every page - general first`() = assertEquals(
        listOf(PreferencesPage.GENERAL, PreferencesPage.SONG, PreferencesPage.CHORDS, PreferencesPage.METRONOME, PreferencesPage.BACKING, PreferencesPage.AUDIENCE),
        preferencesPages(context = PreferencesContext.SONG_DETAILS, userPreferences = testPreferences(), isAudienceScreenSupported = true),
    )

    @Test
    fun `the lists and the chord tools show the general and the chords pages`() = listOf(PreferencesContext.LISTS, PreferencesContext.CHORD_TOOLS).forEach { context ->
        assertEquals(listOf(PreferencesPage.GENERAL, PreferencesPage.CHORDS), preferencesPages(context = context, userPreferences = testPreferences(), isAudienceScreenSupported = true))
    }

    @Test
    fun `a page whose feature is switched off is left out - the general and the chords pages always staying`() {
        val everythingOff = testPreferences().copy(areSongsEnabled = false, isMetronomeEnabled = false, areBackingTracksEnabled = false)
        listOf(PreferencesContext.SONG_DETAILS, PreferencesContext.CHORD_TOOLS).forEach { context ->
            assertEquals(listOf(PreferencesPage.GENERAL, PreferencesPage.CHORDS), preferencesPages(context = context, userPreferences = everythingOff, isAudienceScreenSupported = true))
        }
        assertEquals(
            listOf(PreferencesPage.GENERAL, PreferencesPage.SONG, PreferencesPage.CHORDS, PreferencesPage.BACKING, PreferencesPage.AUDIENCE),
            preferencesPages(context = PreferencesContext.SONG_DETAILS, userPreferences = testPreferences().copy(isMetronomeEnabled = false), isAudienceScreenSupported = true),
        )
    }

    @Test
    fun `the metronome page goes with the song’s own click taken out of its toolbar`() = assertEquals(
        listOf(PreferencesPage.GENERAL, PreferencesPage.SONG, PreferencesPage.CHORDS, PreferencesPage.BACKING, PreferencesPage.AUDIENCE),
        preferencesPages(context = PreferencesContext.SONG_DETAILS, userPreferences = testPreferences().copy(isDockMetronomeEnabled = false), isAudienceScreenSupported = true),
    )

    @Test
    fun `the backing screen shows the general - the metronome - and the backing pages - the metronome switched off or not`() {
        listOf(testPreferences(), testPreferences().copy(isMetronomeEnabled = false, isDockMetronomeEnabled = false)).forEach { preferences ->
            assertEquals(
                listOf(PreferencesPage.GENERAL, PreferencesPage.METRONOME, PreferencesPage.BACKING),
                preferencesPages(context = PreferencesContext.BACKING, userPreferences = preferences, isAudienceScreenSupported = true),
            )
        }
    }

    @Test
    fun `the song editor shows every page but the chords page - the metronome page as long as it plays a backing`() {
        assertEquals(
            listOf(PreferencesPage.GENERAL, PreferencesPage.SONG, PreferencesPage.METRONOME, PreferencesPage.BACKING),
            preferencesPages(context = PreferencesContext.SONG_EDITOR, userPreferences = testPreferences().copy(isMetronomeEnabled = false), isAudienceScreenSupported = true),
        )
        assertEquals(
            listOf(PreferencesPage.GENERAL, PreferencesPage.SONG),
            preferencesPages(context = PreferencesContext.SONG_EDITOR, userPreferences = testPreferences().copy(areBackingTracksEnabled = false), isAudienceScreenSupported = true),
        )
    }

    @Test
    fun `the backing page goes with the backing tracks`() {
        val off = testPreferences().copy(areBackingTracksEnabled = false)
        assertEquals(listOf(PreferencesPage.GENERAL, PreferencesPage.METRONOME), preferencesPages(context = PreferencesContext.BACKING, userPreferences = off, isAudienceScreenSupported = true))
        assertEquals(
            listOf(PreferencesPage.GENERAL, PreferencesPage.SONG, PreferencesPage.CHORDS, PreferencesPage.METRONOME, PreferencesPage.AUDIENCE),
            preferencesPages(context = PreferencesContext.SONG_DETAILS, userPreferences = off, isAudienceScreenSupported = true),
        )
    }

    @Test
    fun `the audience page is song details’ alone - gone with the feature and where the platform can show no audience screen`() {
        assertEquals(listOf(PreferencesContext.SONG_DETAILS), PreferencesContext.entries.filter { PreferencesPage.AUDIENCE in it.pages })
        val others = PreferencesContext.SONG_DETAILS.pages - PreferencesPage.AUDIENCE
        assertEquals(others, preferencesPages(context = PreferencesContext.SONG_DETAILS, userPreferences = testPreferences().copy(isAudienceScreenEnabled = false), isAudienceScreenSupported = true))
        assertEquals(others, preferencesPages(context = PreferencesContext.SONG_DETAILS, userPreferences = testPreferences(), isAudienceScreenSupported = false))
    }

    @Test
    fun `preferences not yet read show every page of the context`() {
        PreferencesContext.entries.forEach { context ->
            assertEquals(context.pages, preferencesPages(context = context, userPreferences = null, isAudienceScreenSupported = true))
        }
    }
}
