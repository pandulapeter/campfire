/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.navigation

import kotlinx.serialization.Serializable

/**
 * The categories of the settings screen, in the order they are read in: what sets the app up (General, where else the
 * library goes, which instruments follow it, what it holds here, and which of the app's parts it has at all), then the other pages of the Preferences
 * (how a song is read, how chords are drawn and written, how the click is played, how a backing is played, how the
 * audience screen looks), each, as General, the same component the Preferences sheet shows under the same name; and what
 * the app is last. A narrow window opens on the list of them, a wide one on [HOME] beside it, whose first row is read
 * only mode: that switch decides what the rest of the app is still allowed to do, and it is the only way back out of the
 * mode, so it must never be something to go looking for. Serializable because the open one is saved with the back stack, see
 * [SettingsSession].
 */
@Serializable
enum class SettingsCategory {
    GENERAL,
    SYNC,
    MIDI,
    LIBRARY,
    FEATURES,
    SONG,
    CHORDS,
    METRONOME,
    BACKING,
    AUDIENCE,
    ABOUT,
    ;

    companion object {
        /** The category a wide window shows beside the list while none is picked. */
        val HOME = GENERAL
    }
}
