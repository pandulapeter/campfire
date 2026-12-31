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

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * What a song that is stepped through leaves to the buttons drawn over it: [atEnd] beside its lines, or [atBottom] under
 * them. A song read whole has no buttons, so none of it is left there, unless [isKept]: they are there whatever the song
 * then, paging to the songs beside it in a setlist, or to the [CutSongNotice] under it.
 */
data class StepButtonRoom(val atEnd: Dp = 0.dp, val atBottom: Dp = 0.dp, val isKept: Boolean = false)
