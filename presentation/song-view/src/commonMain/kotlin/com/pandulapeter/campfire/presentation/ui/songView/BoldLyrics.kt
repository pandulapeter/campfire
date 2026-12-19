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
 * Whether a song's lyrics are drawn in bold, the reader's Bold lyrics (`UserPreferences.areLyricsBold`), for reading from
 * a distance: the words only, never the interface's own sentences in the song, and the file untouched. The chords, bold
 * already, are still told apart by their color and their row above the words. Provided by song details and the song
 * editor's Visual pane; the PDF has settings of its own.
 */
val LocalBoldLyrics = staticCompositionLocalOf { false }
