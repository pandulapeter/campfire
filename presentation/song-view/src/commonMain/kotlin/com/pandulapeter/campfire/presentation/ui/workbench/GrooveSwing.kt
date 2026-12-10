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
import com.pandulapeter.campfire.presentation.ui.backing.canSwing

/**
 * The swing of the groove edited, at the end of its head's row (spaced by the row, which it may wrap in). Always there,
 * so that it is found where a groove is edited, its buttons disabled where the groove cannot swing ([canSwing]: the
 * automatic style, which has no groove to write it in, or a resolution with no off-beats); nothing comes or goes as the
 * groove changes.
 */
@Composable
internal fun GrooveSwing(modifier: Modifier = Modifier, style: BackingStyle?, onSwingChanged: (Int) -> Unit) = SwingStepper(
    modifier = modifier,
    swing = style?.swing ?: BackingStyle.STRAIGHT,
    isEnabled = style != null && canSwing(style),
    onSwingChanged = onSwingChanged,
)

/** A swing set by the stepper, a run of steps being one undo step, as the tempo's is. */
internal fun BackingEdits.changeSwing(swing: Int) {
    println("Backing swing set: $swing")
    changeStyle(merge = SwingSteps) { current, _ -> current.copy(swing = swing) }
}
