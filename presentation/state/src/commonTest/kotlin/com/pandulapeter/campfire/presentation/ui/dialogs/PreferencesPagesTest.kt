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
        listOf(PreferencesPage.GENERAL, PreferencesPage.SONG, PreferencesPage.CHORDS, PreferencesPage.METRONOME, PreferencesPage.BACKING),
        preferencesPages(context = PreferencesContext.SONG_DETAILS, userPreferences = testPreferences()),
    )

    @Test
    fun `the chord tools show the general and the chords pages`() {
        assertEquals(listOf(PreferencesPage.GENERAL, PreferencesPage.CHORDS), preferencesPages(context = PreferencesContext.CHORD_TOOLS, userPreferences = testPreferences()))
    }

    @Test
    fun `a page whose feature is switched off is left out - the general and the chords pages always staying`() {
        val everythingOff = testPreferences().copy(areSongsEnabled = false, isMetronomeEnabled = false, areBackingTracksEnabled = false)
        listOf(PreferencesContext.SONG_DETAILS, PreferencesContext.CHORD_TOOLS).forEach { context ->
            assertEquals(listOf(PreferencesPage.GENERAL, PreferencesPage.CHORDS), preferencesPages(context = context, userPreferences = everythingOff))
        }
        assertEquals(
            listOf(PreferencesPage.GENERAL, PreferencesPage.SONG, PreferencesPage.CHORDS, PreferencesPage.BACKING),
            preferencesPages(context = PreferencesContext.SONG_DETAILS, userPreferences = testPreferences().copy(isMetronomeEnabled = false)),
        )
    }

    @Test
    fun `the metronome page goes with the song’s own click taken out of its toolbar`() = assertEquals(
        listOf(PreferencesPage.GENERAL, PreferencesPage.SONG, PreferencesPage.CHORDS, PreferencesPage.BACKING),
        preferencesPages(context = PreferencesContext.SONG_DETAILS, userPreferences = testPreferences().copy(isDockMetronomeEnabled = false)),
    )

    @Test
    fun `the backing screen shows the general - the metronome - and the backing pages - the metronome switched off or not`() {
        listOf(testPreferences(), testPreferences().copy(isMetronomeEnabled = false, isDockMetronomeEnabled = false)).forEach { preferences ->
            assertEquals(
                listOf(PreferencesPage.GENERAL, PreferencesPage.METRONOME, PreferencesPage.BACKING),
                preferencesPages(context = PreferencesContext.BACKING, userPreferences = preferences),
            )
        }
    }

    @Test
    fun `the song editor shows every page but the chords page - the metronome page as long as it plays a backing`() {
        assertEquals(
            listOf(PreferencesPage.GENERAL, PreferencesPage.SONG, PreferencesPage.METRONOME, PreferencesPage.BACKING),
            preferencesPages(context = PreferencesContext.SONG_EDITOR, userPreferences = testPreferences().copy(isMetronomeEnabled = false)),
        )
        assertEquals(
            listOf(PreferencesPage.GENERAL, PreferencesPage.SONG),
            preferencesPages(context = PreferencesContext.SONG_EDITOR, userPreferences = testPreferences().copy(areBackingTracksEnabled = false)),
        )
    }

    @Test
    fun `the backing page goes with the backing tracks`() {
        val off = testPreferences().copy(areBackingTracksEnabled = false)
        assertEquals(listOf(PreferencesPage.GENERAL, PreferencesPage.METRONOME), preferencesPages(context = PreferencesContext.BACKING, userPreferences = off))
        assertEquals(
            listOf(PreferencesPage.GENERAL, PreferencesPage.SONG, PreferencesPage.CHORDS, PreferencesPage.METRONOME),
            preferencesPages(context = PreferencesContext.SONG_DETAILS, userPreferences = off),
        )
    }

    @Test
    fun `the audience screen’s pill opens its page beside general - gone with the feature and with the songs`() {
        assertEquals(listOf(PreferencesPage.GENERAL, PreferencesPage.AUDIENCE), preferencesPages(context = PreferencesContext.AUDIENCE, userPreferences = testPreferences()))
        listOf(testPreferences().copy(isAudienceScreenEnabled = false), testPreferences().copy(areSongsEnabled = false)).forEach { off ->
            assertEquals(listOf(PreferencesPage.GENERAL), preferencesPages(context = PreferencesContext.AUDIENCE, userPreferences = off))
        }
    }

    @Test
    fun `preferences not yet read show every page of the context`() {
        PreferencesContext.entries.forEach { context ->
            assertEquals(context.pages, preferencesPages(context = context, userPreferences = null))
        }
    }
}
