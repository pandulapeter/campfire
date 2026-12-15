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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.em
import com.pandulapeter.campfire.presentation.ui.theme.interFontFamily

/**
 * [chips] in one row centered over the devices, their text [fontSize] high or as much smaller as a longer translation
 * needs to stay within [availableWidth]: a second row would push into the devices.
 */
@Composable
internal fun ListingChips(
    modifier: Modifier = Modifier,
    chips: List<ListingChip>,
    fontSize: Dp,
    availableWidth: Dp,
    isLight: Boolean,
    isRightToLeft: Boolean,
) {
    val density = LocalDensity.current
    val style = TextStyle(
        fontFamily = interFontFamily(),
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.02).em,
        // A Hebrew chip that starts with a Latin word ("Campfire …") would otherwise take its base direction from it.
        textDirection = if (isRightToLeft) TextDirection.Rtl else TextDirection.Ltr,
    )
    val measurer = rememberTextMeasurer()
    val fullSize = with(density) { fontSize.toSp() }
    val textWidth = with(density) { chips.sumOf { measurer.measure(it.text, style.copy(fontSize = fullSize), softWrap = false).size.width }.toDp() }
    val fittingSize = fontSize * fittingScale(
        width = textWidth + fontSize * (CHIP_EXTRA_WIDTH * chips.size + CHIP_GAP * (chips.size - 1)),
        available = availableWidth,
        text = chips.joinToString { it.text },
    )
    CompositionLocalProvider(LocalLayoutDirection provides if (isRightToLeft) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        Row(
            modifier = modifier,
            horizontalArrangement = Arrangement.spacedBy(fittingSize * CHIP_GAP, Alignment.CenterHorizontally),
        ) {
            chips.forEach { chip ->
                ListingChipPill(
                    chip = chip,
                    textStyle = style.copy(fontSize = with(density) { fittingSize.toSp() }),
                    fontSize = fittingSize,
                    isLight = isLight,
                )
            }
        }
    }
}

/** The gap between two chips, in their text's size. */
private const val CHIP_GAP = 0.4f
