/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chords

import androidx.compose.runtime.mutableIntStateOf
import com.pandulapeter.campfire.presentation.ui.scales.ScaleLibraryState

/** Where the Chords and the Scales tabs were left, for the view model's life. */
internal class ChordToolStates {

    /** The key both tabs list, see [ChordLibraryState.keyIndex]. */
    private val keyIndex = mutableIntStateOf(0)

    /** Where the Chords tab was left. */
    val chords = ChordLibraryState(keyIndex = keyIndex)

    /** Where the Scales tab was left. */
    val scales = ScaleLibraryState(keyIndex = keyIndex)
}
