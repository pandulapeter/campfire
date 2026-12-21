/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state

import com.pandulapeter.campfire.data.model.preferences.UserPreferences

/**
 * Whether song details' dock has its instrument card under [preferences], which is where the instrument is changed over a
 * song: with the chords on, and either their diagrams or the tuner the card holds (never an import preview's, which has
 * none). Decided once for the dock and for the tuner and scale sheets opened over the song, which have the instrument pill
 * exactly where the dock has no card, so that neither is ever about an instrument there is no way to change, nor offers two.
 */
fun isDockInstrumentCardShown(preferences: UserPreferences?, isImportPreview: Boolean): Boolean {
    if (preferences == null || !preferences.areChordsEnabled) return false
    val isTunerInCard = !isImportPreview && preferences.isTunerEnabled && preferences.isDockTunerEnabled
    return SongSections.of(preferences).areDiagramsShown || isTunerInCard
}
