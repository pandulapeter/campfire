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

/**
 * A line of a lyric section sung over a grid as the section's backing names it: the [ordinal] of its `{x_campfire_over}`
 * (`SungOver.ordinal`) and the [line]'s index among the section's lines as written, every piece of it in order (what
 * `ChordProSungBars` matches), whatever lyrics-only mode or a trimmed blank line leaves out of the drawing.
 */
@Immutable
data class SungLine(val ordinal: Int, val line: Int)
