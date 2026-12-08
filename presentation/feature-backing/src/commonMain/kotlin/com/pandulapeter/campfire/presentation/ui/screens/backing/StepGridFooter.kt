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

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.pandulapeter.campfire.presentation.ui.components.RadioListItem
import com.pandulapeter.campfire.presentation.ui.components.controls.PickerChip
import com.pandulapeter.campfire.presentation.ui.components.list.LIST_ITEM_KEYLINE
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSectionTitle
import org.jetbrains.compose.resources.painterResource

/**
 * Under the step grid's rows, scrolling with them: Add track, a dropdown of the instruments Campfire plays (disabled
 * once the style holds [MAX_ADDED_TRACKS]), and the pattern's length, a pill whose dropdown offers [PATTERN_BAR_COUNTS]:
 * the pill names the longest pattern's length whatever it is (three bars written by hand), and a pick, undoable, cuts a
 * longer pattern or repeats a shorter one ([withPatternBars]).
 */
@Composable
internal fun StepGridFooter(
    modifier: Modifier = Modifier,
    bars: Int,
    isAddTrackEnabled: Boolean,
    onTrackAdded: (BackingInstrument) -> Unit,
    onPatternBarsPicked: (Int) -> Unit,
) = Row(
    modifier = modifier.fillMaxWidth().padding(top = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    OverflowMenu(
        button = { open ->
            FilledTonalButton(
                onClick = open,
                enabled = isAddTrackEnabled,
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
    PatternLengthPicker(bars = bars, onPatternBarsPicked = onPatternBarsPicked)
}

@Composable
private fun PatternLengthPicker(
    bars: Int,
    onPatternBarsPicked: (Int) -> Unit,
) {
    val title = stringResource(Res.string.backing_pattern_length)
    OverflowMenu(
        button = { open ->
            PickerChip(
                text = pluralTextResource(Res.plurals.backing_pattern_bars, bars, bars.toString()),
                onClickLabel = title,
                onClick = open,
            )
        },
    ) { select ->
        SettingsSectionTitle(
            modifier = Modifier.width(PATTERN_MENU_WIDTH),
            text = title,
            contentPadding = PaddingValues(start = LIST_ITEM_KEYLINE, end = LIST_ITEM_KEYLINE, top = 8.dp, bottom = 4.dp),
        )
        PATTERN_BAR_COUNTS.forEach { count ->
            RadioListItem(
                modifier = Modifier.width(PATTERN_MENU_WIDTH),
                title = pluralTextResource(Res.plurals.backing_pattern_bars, count, count.toString()),
                isSelected = count == bars,
                onSelected = { select { if (count != bars) onPatternBarsPicked(count) } },
            )
        }
    }
}

private val PATTERN_MENU_WIDTH = 200.dp
