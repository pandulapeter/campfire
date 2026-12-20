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
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_swing
import com.pandulapeter.campfire.presentation.resources.backing_swing_less
import com.pandulapeter.campfire.presentation.resources.backing_swing_more
import com.pandulapeter.campfire.presentation.resources.backing_swing_shuffle
import com.pandulapeter.campfire.presentation.resources.backing_swing_straight
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.resources.ic_subtract
import com.pandulapeter.campfire.presentation.ui.components.controls.Stepper
import org.jetbrains.compose.resources.painterResource

/**
 * The style's swing ([BackingStyle.swing]) beside its time signature: "Swing 60%", stepped by [SWING_STEP] and reset to
 * straight, each step written into the style; how far the off-beats are moved towards a triplet's long-short, which is
 * the most and is named as musicians name it, "Shuffle", so that the percentages say what they are a share of.
 */
@Composable
internal fun SwingStepper(
    modifier: Modifier = Modifier,
    swing: Int,
    onSwingChanged: (Int) -> Unit,
) = Stepper(
    modifier = modifier,
    value = if (swing == BackingStyle.MAX_SWING) stringResource(Res.string.backing_swing_shuffle) else textResource(Res.string.backing_swing, swingText(swing)),
    widestValues = listOf(stringResource(Res.string.backing_swing_shuffle), textResource(Res.string.backing_swing, swingText(BackingStyle.MAX_SWING - SWING_STEP))),
    isDefault = swing == BackingStyle.STRAIGHT,
    decreaseIcon = painterResource(Res.drawable.ic_subtract),
    decreaseLabel = stringResource(Res.string.backing_swing_less),
    canDecrease = swing > BackingStyle.STRAIGHT,
    onDecrease = { onSwingChanged(swingStepped(swing, isMore = false)) },
    increaseIcon = painterResource(Res.drawable.ic_add),
    increaseLabel = stringResource(Res.string.backing_swing_more),
    canIncrease = swing < BackingStyle.MAX_SWING,
    onIncrease = { onSwingChanged(swingStepped(swing, isMore = true)) },
    resetLabel = stringResource(Res.string.backing_swing_straight),
    onReset = { onSwingChanged(BackingStyle.STRAIGHT) },
)

/**
 * The swing a step of the stepper makes of [swing]: the next multiple of [SWING_STEP] up or down, so that one written
 * between them by hand (`0.67`) lands on the stepper's own values; kept within straight and a triplet's.
 */
internal fun swingStepped(swing: Int, isMore: Boolean): Int {
    val stepped = if (isMore) (swing / SWING_STEP + 1) * SWING_STEP else (swing + SWING_STEP - 1) / SWING_STEP * SWING_STEP - SWING_STEP
    return stepped.coerceIn(BackingStyle.STRAIGHT, BackingStyle.MAX_SWING)
}

/** A share in hundredths written as a percentage, as the text size's is: the sign is read the same in every language. */
private fun swingText(swing: Int) = "$swing%"

/** How far one press moves the swing, in hundredths of a triplet's delay. */
internal const val SWING_STEP = 10

/** What a run of the swing stepper's presses names as its merge, so that the run is one undo step. */
internal data object SwingSteps
