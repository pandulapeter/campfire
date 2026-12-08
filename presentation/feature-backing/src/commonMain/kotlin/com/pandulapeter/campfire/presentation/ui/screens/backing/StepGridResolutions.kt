/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import com.pandulapeter.campfire.chordpro.backing.BackingStyle

/**
 * One choice of the step grid's steps per beat: [steps] cells a bar, [perQuarter] of them a quarter note (1 for quarters
 * to 4 for sixteenths, which names it), and whether picking it would drop a step that sounds ([BackingStyle.atResolution]).
 */
internal data class StepResolution(
    val steps: Int,
    val perQuarter: Int,
    val dropsSoundingStep: Boolean,
)

/**
 * What the steps per beat of [style]'s grid offers: the meter's [BackingStyle.resolutionsOf], each named by its steps a
 * quarter note, or none where the meter allows one only (a meter no quarter-note step fills), which leaves nothing to
 * choose.
 */
internal fun stepResolutionsOf(style: BackingStyle): List<StepResolution> {
    val resolutions = BackingStyle.resolutionsOf(style.beats, style.unit)
    val quarterSteps = style.beats * QUARTERS_IN_A_WHOLE_NOTE
    if (resolutions.size < 2 || quarterSteps <= 0) return emptyList()
    return resolutions.mapNotNull { steps ->
        val perQuarter = (steps * style.unit).takeIf { it % quarterSteps == 0 }?.div(quarterSteps)
        if (perQuarter == null || perQuarter !in 1..4) {
            null
        } else {
            StepResolution(steps = steps, perQuarter = perQuarter, dropsSoundingStep = style.dropsSoundingStepAt(steps))
        }
    }
}

/** Quarter notes in a whole note, which turn a bar's steps into steps a quarter note given the meter's unit. */
private const val QUARTERS_IN_A_WHOLE_NOTE = 4
