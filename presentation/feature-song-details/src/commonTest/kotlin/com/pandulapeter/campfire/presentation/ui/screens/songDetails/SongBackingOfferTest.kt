/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SongBackingOfferTest {

    private val preferences = testPreferences().copy(areBackingTracksEnabled = true, areChordsEnabled = true)

    @Test
    fun `a song with chords and no chart is offered a backing`() {
        assertTrue(isBackingOfferedFor(song(), preferences))
    }

    @Test
    fun `a song with a chart is offered none`() {
        assertFalse(isBackingOfferedFor(song(backingChart = "{start_of_grid}\n| G |\n{end_of_grid}"), preferences))
    }

    @Test
    fun `a song with no chords is offered none`() {
        assertFalse(isBackingOfferedFor(song(hasChords = false), preferences))
    }

    @Test
    fun `none is offered with the Backing tracks or the chords switched off`() {
        assertFalse(isBackingOfferedFor(song(), preferences.copy(areBackingTracksEnabled = false)))
        assertFalse(isBackingOfferedFor(song(), preferences.copy(areChordsEnabled = false)))
    }

    @Test
    fun `the card heads a song offered a backing until it is closed and only where the song can be edited`() {
        fun isShown(preferences: UserPreferences = this.preferences, isReadOnly: Boolean = false, isImportPreview: Boolean = false, turnsByColumn: Boolean = false) =
            isBackingOfferShownFor(song(), preferences, isReadOnly = isReadOnly, isImportPreview = isImportPreview, turnsByColumn = turnsByColumn)
        assertTrue(isShown())
        assertFalse(isShown(preferences = preferences.copy(isBackingOfferDismissed = true)))
        assertFalse(isShown(isReadOnly = true))
        assertFalse(isShown(isImportPreview = true))
        assertFalse(isShown(turnsByColumn = true))
        assertFalse(isBackingOfferShownFor(song(hasChords = false), preferences, isReadOnly = false, isImportPreview = false, turnsByColumn = false))
    }

    private fun song(hasChords: Boolean = true, backingChart: String? = null) = Song(
        fileName = "song.cho", title = "Song", artist = "", key = null, transpose = 0, tags = emptyList(), languages = emptyList(),
        coverArtUrl = null, hasChords = hasChords, canUpdateFileName = false, lastModified = 0, size = 0, backingChart = backingChart,
    )
}
