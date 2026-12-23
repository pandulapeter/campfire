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

import com.pandulapeter.campfire.chordpro.model.ChordProLine

/** A line of lyrics as it is drawn under its chords: [roomed], with room for its pictures, and that [padded] to fit its chords. */
internal class PaddedLine(val roomed: ChordProLine.Lyrics, val padded: ChordProLine.Lyrics)
