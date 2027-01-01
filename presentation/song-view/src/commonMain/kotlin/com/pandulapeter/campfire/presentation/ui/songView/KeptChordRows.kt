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

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Whether every row a lyric line with chords wraps onto has room for chords, one holding none too ([ChordedRows]). Provided
 * by song details for a song with strokes or drawn on: a stroke hangs from a letter at whatever height it was drawn, and on a
 * row without that room it would be on the words over it.
 */
val LocalKeepsChordRows = staticCompositionLocalOf { false }
