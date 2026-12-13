/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.grid.ChordProGridLengths.Refusal
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_chord_lengths
import com.pandulapeter.campfire.presentation.resources.backing_chords_longer
import com.pandulapeter.campfire.presentation.resources.backing_chords_shorter
import com.pandulapeter.campfire.presentation.resources.backing_lengths_split_cell
import com.pandulapeter.campfire.presentation.resources.backing_lengths_strum_row
import com.pandulapeter.campfire.presentation.resources.backing_lengths_unpaired
import com.pandulapeter.campfire.presentation.resources.ic_chords_longer
import com.pandulapeter.campfire.presentation.resources.ic_chords_shorter
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsMessage
import com.pandulapeter.campfire.presentation.ui.settingsPage.SettingsSectionTitle

/**
 * Half as long and Twice as long for every chord of a section (`ChordProGridLengths`), each disabled where its refusal
 * is given, the reason said under them (the one Half as long gives first, since it is the one refused most).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SectionLengthControls(
    shorterRefusal: Refusal?,
    longerRefusal: Refusal?,
    onShorter: () -> Unit,
    onLonger: () -> Unit,
) {
    SettingsSectionTitle(text = stringResource(Res.string.backing_chord_lengths))
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SectionAction(
            icon = Res.drawable.ic_chords_shorter,
            label = Res.string.backing_chords_shorter,
            isEnabled = shorterRefusal == null,
            onClick = onShorter,
        )
        SectionAction(
            icon = Res.drawable.ic_chords_longer,
            label = Res.string.backing_chords_longer,
            isEnabled = longerRefusal == null,
            onClick = onLonger,
        )
    }
    val refusal = shorterRefusal ?: longerRefusal
    AnimatedVisibility(visible = refusal != null) {
        refusal?.let { SettingsMessage(text = stringResource(it.message), isAnnounced = true) }
    }
}

private val Refusal.message
    get() = when (this) {
        Refusal.STRUM_ROW -> Res.string.backing_lengths_strum_row
        Refusal.UNPAIRED_BARS -> Res.string.backing_lengths_unpaired
        Refusal.SPLIT_CELL -> Res.string.backing_lengths_split_cell
    }
