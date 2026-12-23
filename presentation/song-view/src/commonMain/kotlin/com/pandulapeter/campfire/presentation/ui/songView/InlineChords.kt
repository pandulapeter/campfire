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
 * Whether the chords of a lyric line are written among its words in brackets rather than drawn over them, the reader's Show
 * chords inline (`UserPreferences.areChordsShownInline`). Provided by song details, each page holding the place its
 * chords have until they faded out of it ([SongChange]), the song editor's Visual pane, and the onboarding's preview; the PDF
 * is laid out with them over the words.
 */
val LocalChordsInline = staticCompositionLocalOf { false }
