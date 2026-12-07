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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_bar_hold
import com.pandulapeter.campfire.presentation.ui.chords.CHORD_LIBRARY_QUALITIES
import com.pandulapeter.campfire.presentation.ui.components.controls.SelectableChip

/**
 * The chord of a bar's part, picked as the Chords tab lists chords: a root among the twelve keys spelled as the reader
 * asked (`libraryKeys`), or Previous chord where the part is a whole cell (a half cannot hold in grid syntax), then the
 * chord on that root among the qualities the Chords tab lists, each named whole. Names are drawn in the reader's notation
 * and written in the standard one.
 *
 * @param chord The part's chord in the standard notation, or null for a cell holding the chord before.
 * @param onPicked The chord picked, or null for Previous chord.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun BarChordPicker(
    chord: String?,
    canHold: Boolean,
    keys: List<String>,
    notation: ChordNotation,
    onPicked: (String?) -> Unit,
) = Column(modifier = Modifier.fillMaxWidth()) {
    val rootIndex = rootIndexIn(keys, chord)
    ChipRow {
        if (canHold) {
            PickerChoice(text = stringResource(Res.string.backing_bar_hold), isSelected = chord == null) { onPicked(null) }
        }
        keys.forEachIndexed { index, key ->
            PickerChoice(text = laneChordNameOf(key, notation), isSelected = index == rootIndex) {
                if (index != rootIndex) onPicked(withRoot(chord, key))
            }
        }
    }
    AnimatedVisibility(visible = chord != null) {
        // The last chord stays drawn while the row leaves, rather than the row emptying first.
        val shown = chord ?: return@AnimatedVisibility
        val quality = qualityOf(shown)
        ChipRow {
            CHORD_LIBRARY_QUALITIES.forEach { choice ->
                PickerChoice(text = laneChordNameOf(withQuality(shown, choice), notation), isSelected = choice == quality) {
                    if (choice != quality) onPicked(withQuality(shown, choice))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(content: @Composable () -> Unit) = FlowRow(
    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp).selectableGroup(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) { content() }

@Composable
private fun PickerChoice(text: String, isSelected: Boolean, onClick: () -> Unit) = SelectableChip(
    isSelected = isSelected,
    role = Role.RadioButton,
    onClick = onClick,
) { contentColor ->
    Text(text = text, style = MaterialTheme.typography.labelLarge, color = contentColor)
}
