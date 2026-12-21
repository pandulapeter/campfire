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

import com.pandulapeter.campfire.presentation.ui.playing.testPreferences
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SongBackingOfferTest {

    private val preferences = testPreferences().copy(areBackingTracksEnabled = true, areChordsEnabled = true, isBackingOfferDismissed = false)

    @Test
    fun `a backing is offered until the card is closed and only where the song can be edited`() {
        assertTrue(isBackingOffered(preferences, isReadOnly = false, isImportPreview = false))
        assertFalse(isBackingOffered(preferences.copy(isBackingOfferDismissed = true), isReadOnly = false, isImportPreview = false))
        assertFalse(isBackingOffered(preferences, isReadOnly = true, isImportPreview = false))
        assertFalse(isBackingOffered(preferences, isReadOnly = false, isImportPreview = true))
        assertFalse(isBackingOffered(null, isReadOnly = false, isImportPreview = false))
    }

    @Test
    fun `none is offered with the Backing tracks or the chords switched off`() {
        assertFalse(isBackingOffered(preferences.copy(areBackingTracksEnabled = false), isReadOnly = false, isImportPreview = false))
        assertFalse(isBackingOffered(preferences.copy(areChordsEnabled = false), isReadOnly = false, isImportPreview = false))
    }
}
