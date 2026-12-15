/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/** A feature named on a listing image under its headline: one of the app's own icons and a few words. */
internal class ListingChip(
    val text: String,
    val icon: DrawableResource,
)

/** [chip] as a pill with its text in [textStyle], [fontSize] high, the measure everything else in it is a share of. */
@Composable
internal fun ListingChipPill(
    modifier: Modifier = Modifier,
    chip: ListingChip,
    textStyle: TextStyle,
    fontSize: Dp,
    isLight: Boolean,
) = Row(
    modifier = modifier
        .background(if (isLight) Color(0xFFFBF8FF) else Color(0xFF211E29), CircleShape)
        .padding(horizontal = fontSize * CHIP_PADDING, vertical = fontSize * 0.34f),
    horizontalArrangement = Arrangement.spacedBy(fontSize * CHIP_ICON_GAP),
    verticalAlignment = Alignment.CenterVertically,
) {
    Image(
        painter = painterResource(chip.icon),
        contentDescription = null,
        colorFilter = ColorFilter.tint(if (isLight) Color(0xFFD9650B) else Color(0xFFFE851E)),
        modifier = Modifier.size(fontSize * CHIP_ICON),
    )
    BasicText(
        text = chip.text,
        style = textStyle.copy(color = if (isLight) Color(0xFF1D1B20) else Color(0xFFE3E1EA)),
        maxLines = 1,
        softWrap = false,
    )
}

private const val CHIP_PADDING = 0.62f
private const val CHIP_ICON_GAP = 0.35f
private const val CHIP_ICON = 1.1f

/** How much wider than its text a chip is, in its text's size. */
internal const val CHIP_EXTRA_WIDTH = CHIP_PADDING * 2 + CHIP_ICON_GAP + CHIP_ICON
