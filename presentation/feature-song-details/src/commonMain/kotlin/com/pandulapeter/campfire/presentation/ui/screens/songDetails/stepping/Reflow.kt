/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping

import androidx.compose.ui.unit.IntOffset

/**
 * A scroll at [value] of [maxValue], sideways where it [isAcross], that a new layout came to, for the viewport's height alone
 * or not ([isHeightAlone]), and whether its sections glide there.
 */
internal class Reflow(val value: Int, val maxValue: Int, val isAcross: Boolean, var isHeightAlone: Boolean) {
    var isGliding = false
}

/** Where a scroll at [value] of [maxValue] has the song's top left corner, from where the screen starts, or for a strip from the right where it ends. */
internal fun songStartOf(value: Int, maxValue: Int, isAcross: Boolean, readsLeftwards: Boolean) = when {
    !isAcross -> IntOffset(0, -value)
    readsLeftwards -> IntOffset(value - maxValue, 0)
    else -> IntOffset(-value, 0)
}
