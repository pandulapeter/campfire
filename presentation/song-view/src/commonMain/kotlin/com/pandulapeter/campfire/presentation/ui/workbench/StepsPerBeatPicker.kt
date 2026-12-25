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

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_steps_drops
import com.pandulapeter.campfire.presentation.resources.backing_steps_eighths
import com.pandulapeter.campfire.presentation.resources.backing_steps_per_beat
import com.pandulapeter.campfire.presentation.resources.backing_steps_quarters
import com.pandulapeter.campfire.presentation.resources.backing_steps_sixteenths
import com.pandulapeter.campfire.presentation.resources.backing_steps_triplets
import com.pandulapeter.campfire.presentation.ui.components.RadioListItem
import com.pandulapeter.campfire.presentation.ui.components.controls.PickerChip
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSectionTitle
import org.jetbrains.compose.resources.StringResource

/**
 * The step grid's steps per beat: a pill naming the grid's [steps] by the note each step is, its dropdown offering
 * [resolutions], the current one marked. A pick is written as the tracks' steps ([BackingStyle.atResolution][
 * com.pandulapeter.campfire.chordpro.backing.BackingStyle.atResolution]), undoable and never confirmed, the loop going
 * on; a choice that would drop a step heard says so under its name, so the loss is never a surprise.
 */
@Composable
internal fun StepsPerBeatPicker(
    modifier: Modifier = Modifier,
    steps: Int,
    resolutions: List<StepResolution>,
    onStepsPerBeatPicked: (Int) -> Unit,
) {
    val title = stringResource(Res.string.backing_steps_per_beat)
    val current = resolutions.firstOrNull { it.steps == steps }
    OverflowMenu(
        modifier = modifier,
        button = { open ->
            PickerChip(
                text = current?.let { stringResource(nameOf(it.perQuarter)) } ?: steps.toString(),
                onClickLabel = title,
                onClick = open,
            )
        },
    ) { select ->
        SettingsSectionTitle(
            modifier = Modifier.width(menuWidthOf(STEP_GRID_MENU_WIDTH)),
            text = title,
            contentPadding = STEP_GRID_MENU_TITLE_PADDING,
        )
        resolutions.forEach { resolution ->
            val isSelected = resolution.steps == steps
            RadioListItem(
                modifier = Modifier.width(menuWidthOf(STEP_GRID_MENU_WIDTH)),
                title = stringResource(nameOf(resolution.perQuarter)),
                description = if (resolution.dropsSoundingStep && !isSelected) stringResource(Res.string.backing_steps_drops) else null,
                isSelected = isSelected,
                onSelected = { select { if (!isSelected) onStepsPerBeatPicked(resolution.steps) } },
            )
        }
    }
}

private fun nameOf(perQuarter: Int): StringResource = when (perQuarter) {
    1 -> Res.string.backing_steps_quarters
    2 -> Res.string.backing_steps_eighths
    3 -> Res.string.backing_steps_triplets
    else -> Res.string.backing_steps_sixteenths
}
