/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_pattern_bars
import com.pandulapeter.campfire.presentation.resources.backing_pattern_fewer_bars
import com.pandulapeter.campfire.presentation.resources.backing_pattern_more_bars
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.ic_subtract
import com.pandulapeter.campfire.presentation.ui.components.controls.Stepper
import org.jetbrains.compose.resources.painterResource

/**
 * The pattern's length in the step grid's footer: "4 bars", a bar taken from or added to its end by each press
 * ([withPatternBars]), up to [MAX_STEPPED_PATTERN_BARS]. It names the grid's length whatever it is, as many bars as
 * are drawn, so a longer one written by hand is still shortened here. The number is not typed: every digit on the way to it would be a
 * length of its own, and typing 12 would first cut the pattern to its first bar.
 */
@Composable
internal fun PatternBarsStepper(
    modifier: Modifier = Modifier,
    bars: Int,
    onPatternBarsPicked: (Int) -> Unit,
) = Stepper(
    modifier = modifier,
    value = pluralTextResource(Res.plurals.backing_pattern_bars, bars, bars.toString()),
    // Every length rather than the range's ends: a language's plural forms differ in length ("1 takt", "5 taktů").
    widestValues = (1..MAX_STEPPED_PATTERN_BARS).map { pluralTextResource(Res.plurals.backing_pattern_bars, it, it.toString()) },
    isDefault = true,
    decreaseIcon = painterResource(Res.drawable.ic_subtract),
    decreaseLabel = stringResource(Res.string.backing_pattern_fewer_bars),
    canDecrease = bars > 1,
    onDecrease = { onPatternBarsPicked(bars - 1) },
    increaseIcon = painterResource(Res.drawable.ic_add),
    increaseLabel = stringResource(Res.string.backing_pattern_more_bars),
    canIncrease = bars < MAX_STEPPED_PATTERN_BARS,
    onIncrease = { onPatternBarsPicked(bars + 1) },
    resetLabel = null,
    onReset = null,
)

/**
 * The longest pattern the stepper makes, in bars: a twelve-bar blues and a sixteen-bar phrase fit, and every bar is a
 * row of cells drawn for each track. The format has no limit: a longer pattern written by hand is drawn and played whole.
 */
internal const val MAX_STEPPED_PATTERN_BARS = 16

/** What a run of the pattern length stepper's presses names as its merge, so that the run is one undo step. */
internal data object PatternBarSteps
