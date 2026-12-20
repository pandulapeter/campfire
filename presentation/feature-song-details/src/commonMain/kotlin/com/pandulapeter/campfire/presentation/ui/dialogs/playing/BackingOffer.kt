/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.playing

import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.song.Song

/**
 * Whether the Tempo sheet says where [song]'s backing is changed: with the Backing tracks on, for a song that has a chart,
 * song details only playing it.
 */
internal fun isBackingEditedFor(song: Song, userPreferences: UserPreferences?) =
    userPreferences != null && userPreferences.areBackingTracksEnabled && song.backingChart != null

/**
 * Whether the Tempo sheet offers a backing made from [song]'s chords: with the Backing tracks and the chords on, for a
 * song that has chords and no chart ([Song.backingChart] null where the file names no grid), which the editor's Chart
 * from chords makes into one.
 */
internal fun isBackingOfferedFor(song: Song, userPreferences: UserPreferences?) =
    userPreferences != null && userPreferences.areBackingTracksEnabled && userPreferences.areChordsEnabled && song.hasChords && song.backingChart == null
