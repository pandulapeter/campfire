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

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import com.pandulapeter.campfire.presentation.resources.ic_add
import com.pandulapeter.campfire.presentation.ui.components.controls.SegmentedChoice
import com.pandulapeter.campfire.presentation.ui.components.menu.CampfireMenuItem
import com.pandulapeter.campfire.presentation.ui.components.menu.OverflowMenu
import org.jetbrains.compose.resources.painterResource

/**
 * Under the step grid's rows, scrolling with them: Add track, a dropdown of the instruments Campfire plays (disabled
 * once the style holds [MAX_ADDED_TRACKS]), and the pattern's length, one bar or two, offered only while the style's
 * longest pattern is one of those, since cutting a longer one written by hand down to two would lose bars nobody asked
 * to lose.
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
    if (bars in PATTERN_BAR_COUNTS) {
        Spacer(modifier = Modifier.weight(1f))
        SegmentedChoice(
            modifier = Modifier.weight(1f, fill = false).widthIn(max = PATTERN_LENGTH_MAX_WIDTH),
            options = PATTERN_BAR_COUNTS.map { count -> count to pluralTextResource(Res.plurals.backing_pattern_bars, count, count.toString()) },
            selected = bars,
            shouldApplyPadding = false,
            onSelected = onPatternBarsPicked,
        )
    }
}

/** As wide as "2 bars" needs beside its check mark in any language, so the choice reads as one control, not a tab bar. */
private val PATTERN_LENGTH_MAX_WIDTH = 240.dp
