/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView.model

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.chords.ChordNotation

/**
 * What the scale chips of song details' dock need beyond the song, null where they are off (the Scales or the Scale
 * suggestions switch, or the chords): what they do.
 *
 * @param onScaleClicked Opens the sheet of a scale, by its id, the note it is played on in the standard notation, and
 *   [capo]. Offered in read only mode too: the sheet changes nothing.
 * @param notation What the scales' roots are named in.
 * @param capo The fret the song is played above, which the scale sheet dims the neck below on an instrument that takes a
 *   capo (`shapeCapoOf`): the scales themselves are named in the key that sounds, whatever the capo.
 */
@Immutable
data class ScaleSuggestions(
    val onScaleClicked: (scaleId: String, rootName: String, capo: Int) -> Unit,
    val notation: ChordNotation,
    val capo: Int = 0,
)
