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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.backing.BackingInstrument
import com.pandulapeter.campfire.presentation.localization.pluralTextResource
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_add_track
import com.pandulapeter.campfire.presentation.resources.backing_pattern_bars
import com.pandulapeter.campfire.presentation.resources.backing_pattern_length
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.ui.chart.PART_HEAD_MAX_WIDTH
import com.pandulapeter.campfire.presentation.ui.components.RadioListItem
import com.pandulapeter.campfire.presentation.ui.components.animatePlacement
import com.pandulapeter.campfire.presentation.ui.components.controls.PickerChip
import com.pandulapeter.campfire.presentation.ui.components.list.LIST_ITEM_KEYLINE
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSectionTitle
import org.jetbrains.compose.resources.painterResource

/**
 * Under the step grid's rows, scrolling with them: Add track, a dropdown of the instruments Campfire plays (disabled
 * once the style holds [MAX_ADDED_TRACKS]), the steps per beat ([StepsPerBeatPicker], where the meter offers a choice),
 * and the pattern's length, a pill whose dropdown offers [PATTERN_BAR_COUNTS]: the pill names the longest pattern's
 * length whatever it is (three bars written by hand), and a pick, undoable, cuts a longer pattern or repeats a shorter
 * one ([withPatternBars]). The pills keep to the end, each wrapping whole to a line of its own where the row is narrow.
 */
@Composable
internal fun StepGridFooter(
    modifier: Modifier = Modifier,
    grid: StepGrid,
    onTrackAdded: (BackingInstrument) -> Unit,
    onStepsPerBeatPicked: (Int) -> Unit,
    onPatternBarsPicked: (Int) -> Unit,
) = FlowRow(
    // Capped at the start edge, so that on a wide window the pills stay by the grid they act on.
    modifier = modifier.widthIn(max = PART_HEAD_MAX_WIDTH).fillMaxWidth().padding(top = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    // Four items rather than a group of the pills: a weighted spacer keeps them at the end of Add track's line, and where
    // they do not fit, each wraps whole to the next line from its start. A weighted group would be squeezed to its
    // shortest word beside Add track, and a flow's arrangement places a line whole, so it cannot end-align a group alone.
    val placement = Modifier.animatePlacement(MaterialTheme.motionScheme.defaultSpatialSpec())
    OverflowMenu(
        modifier = placement,
        button = { open ->
            FilledTonalButton(
                onClick = open,
                enabled = canAddTrack(grid),
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
            ) {
                Icon(
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                    painter = painterResource(Res.drawable.ic_add),
                    contentDescription = null,
                )
                Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(Res.string.backing_add_track))
            }
        },
    ) { select ->
        BackingInstrument.entries.forEach { instrument ->
            CampfireMenuItem(
                text = { Text(instrumentNameOf(instrument)) },
                onClick = { select { onTrackAdded(instrument) } },
            )
        }
    }
    Spacer(modifier = Modifier.weight(1f))
    // The choices last offered stay drawn while the pill leaves, a meter of one resolution offering none.
    val shown = remember { ShownResolutions(grid.resolutions) }
    if (grid.resolutions.isNotEmpty()) shown.resolutions = grid.resolutions
    AnimatedVisibility(
        modifier = placement,
        visible = grid.resolutions.isNotEmpty(),
        enter = fadeIn() + expandHorizontally(expandFrom = Alignment.End),
        exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.End),
    ) {
        StepsPerBeatPicker(
            steps = grid.steps,
            resolutions = shown.resolutions,
            onStepsPerBeatPicked = onStepsPerBeatPicked,
        )
    }
    PatternLengthPicker(modifier = placement, bars = grid.bars, onPatternBarsPicked = onPatternBarsPicked)
}

@Composable
private fun PatternLengthPicker(
    modifier: Modifier = Modifier,
    bars: Int,
    onPatternBarsPicked: (Int) -> Unit,
) {
    val title = stringResource(Res.string.backing_pattern_length)
    OverflowMenu(
        modifier = modifier,
        button = { open ->
            PickerChip(
                text = pluralTextResource(Res.plurals.backing_pattern_bars, bars, bars.toString()),
                onClickLabel = title,
                onClick = open,
            )
        },
    ) { select ->
        SettingsSectionTitle(
            modifier = Modifier.width(STEP_GRID_MENU_WIDTH),
            text = title,
            contentPadding = STEP_GRID_MENU_TITLE_PADDING,
        )
        PATTERN_BAR_COUNTS.forEach { count ->
            RadioListItem(
                modifier = Modifier.width(STEP_GRID_MENU_WIDTH),
                title = pluralTextResource(Res.plurals.backing_pattern_bars, count, count.toString()),
                isSelected = count == bars,
                onSelected = { select { if (count != bars) onPatternBarsPicked(count) } },
            )
        }
    }
}

/** How wide the footer's dropdowns are, each headed by what it sets. */
internal val STEP_GRID_MENU_WIDTH = 200.dp

/** The padding of a footer dropdown's title, at the list items' keyline. */
internal val STEP_GRID_MENU_TITLE_PADDING = PaddingValues(start = LIST_ITEM_KEYLINE, end = LIST_ITEM_KEYLINE, top = 8.dp, bottom = 4.dp)

/** Not state: written while composing, and read by the same composition. */
private class ShownResolutions(var resolutions: List<StepResolution>)
