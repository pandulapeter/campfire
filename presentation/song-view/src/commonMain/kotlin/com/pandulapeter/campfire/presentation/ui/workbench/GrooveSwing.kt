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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.presentation.ui.backing.canSwing

/** The swing of the groove edited, at the end of its head's row, only where its resolution can swing ([canSwing]). */
@Composable
internal fun RowScope.GrooveSwing(style: BackingStyle?, onSwingChanged: (Int) -> Unit) = AnimatedVisibility(
    visible = style != null && canSwing(style),
    enter = fadeIn() + expandHorizontally(),
    exit = fadeOut() + shrinkHorizontally(),
) {
    SwingStepper(
        modifier = Modifier.padding(start = 8.dp),
        swing = style?.swing ?: BackingStyle.STRAIGHT,
        onSwingChanged = onSwingChanged,
    )
}

/** A swing set by the stepper, a run of steps being one undo step, as the tempo's is. */
internal fun BackingEdits.changeSwing(swing: Int) {
    println("Backing swing set: $swing")
    changeStyle(merge = SwingSteps) { current, _ -> current.copy(swing = swing) }
}
