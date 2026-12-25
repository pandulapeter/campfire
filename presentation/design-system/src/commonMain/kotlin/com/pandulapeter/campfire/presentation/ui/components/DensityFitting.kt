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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The density to write a line of each of [styles] at, one over another, in chrome that stays [height] tall whatever the
 * text size: the system's text size, but no larger than they fit at, since past it their letters are cut off.
 */
@Composable
fun densityFitting(height: Dp, styles: List<TextStyle>): Density = LocalDensity.current.fitting(height = height, styles = styles)

internal fun Density.fitting(height: Dp, styles: List<TextStyle>): Density =
    if (styles.fold(0.dp) { sum, style -> sum + drawnLineHeight(style) } <= height) {
        this
    } else {
        EvenDensity(density = density, fontScale = height.value / styles.fold(0f) { sum, style -> sum + style.lineHeight.value })
    }

/**
 * A density enlarging every text size by the same [fontScale]. The one Compose builds follows Android's tables there,
 * by which text would come out larger or smaller than a [fontScale] worked out from a height says.
 */
private data class EvenDensity(override val density: Float, override val fontScale: Float) : Density {

    override fun TextUnit.toDp(): Dp = (value * fontScale).dp

    override fun Dp.toSp(): TextUnit = (value / fontScale).sp
}
