/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.presentation.ui.backing.SungWordPlace

/**
 * A lyric line's text as far as the words sung on it are placed in it: its [length], and where each of the line's chords
 * starts in it ([chordStarts]), null where the text is the words alone, which the chords are placed in as written.
 */
@Immutable
internal data class SungText(val length: Int, val chordStarts: List<Int>? = null) {

    /** Where [place] is in the text. Told by its chord and not its position, which two chords with no word between them share. */
    fun positionOf(place: SungWordPlace) = if (chordStarts == null) place.position else chordStarts.getOrNull(place.chord) ?: 0
}
