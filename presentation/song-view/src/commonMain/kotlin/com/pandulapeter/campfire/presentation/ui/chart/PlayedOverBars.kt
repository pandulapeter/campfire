/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.runtime.Immutable

/** The bars a lyric part is played over, as its head's [BarsMenu] names them: the grid's [title] and where it stands ([grid]). */
@Immutable
internal data class PlayedOverBars(val title: String, val grid: PartJump.Grid)
