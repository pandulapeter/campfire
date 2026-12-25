/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit

/**
 * The density to write lines of [lineHeights] at, one over another, in chrome that stays [height] tall whatever the
 * text size: the system's text size, but no larger than they fit at, since past it their letters are cut off.
 */
@Composable
fun densityFitting(height: Dp, lineHeights: List<TextUnit>): Density {
    val density = LocalDensity.current
    val linesHeight = with(density) { lineHeights.fold(0f) { sum, lineHeight -> sum + lineHeight.toPx() }.toDp() }
    return if (linesHeight <= height) {
        density
    } else {
        Density(density = density.density, fontScale = height.value / lineHeights.fold(0f) { sum, lineHeight -> sum + lineHeight.value })
    }
}
