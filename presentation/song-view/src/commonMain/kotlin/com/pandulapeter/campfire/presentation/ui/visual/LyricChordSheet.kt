/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.visual_add_chord
import com.pandulapeter.campfire.presentation.ui.chart.BarChordPicker
import com.pandulapeter.campfire.presentation.ui.chart.SheetRemoveButton
import com.pandulapeter.campfire.presentation.ui.chart.laneChordNameOf
import com.pandulapeter.campfire.presentation.ui.components.bounceVerticalScroll
import com.pandulapeter.campfire.presentation.ui.components.fadingTopEdge
import com.pandulapeter.campfire.presentation.ui.components.menu.CountAsOverlay
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.CampfireBottomSheet
import com.pandulapeter.campfire.presentation.ui.dialogs.sheet.sheetContainerColor

/**
 * What a chord of a lyric line opens on the Visual pane, or a place between its letters (Add chord): the chord picked as
 * a bar's is ([BarChordPicker], Previous chord where one sounds before it), with Remove in the header for a chord
 * written. Nothing to save: a pick is written at once, an added chord then being the one the sheet picks for.
 *
 * @param chord The chord in the standard notation, null for one being added.
 * @param onPicked The chord picked, or null for Previous chord.
 */
@Composable
internal fun LyricChordSheet(
    chord: String?,
    canHold: Boolean,
    keys: List<String>,
    notation: ChordNotation,
    onPicked: (String?) -> Unit,
    onRemove: () -> Unit,
    onDismiss: () -> Unit,
) = CampfireBottomSheet(
    title = chord?.let { laneChordNameOf(it, notation) } ?: stringResource(Res.string.visual_add_chord),
    actions = if (chord != null) {
        { close ->
            SheetRemoveButton(onRemove = onRemove, close = close)
        }
    } else {
        null
    },
    onDismiss = onDismiss,
) { contentPadding ->
    CountAsOverlay()
    val scrollState = rememberScrollState()
    Column(
        modifier = Modifier
            .weight(1f, fill = false)
            .fillMaxWidth()
            .fadingTopEdge(scrollState, sheetContainerColor())
            .bounceVerticalScroll(scrollState)
            .padding(contentPadding)
            .padding(bottom = 16.dp),
    ) {
        BarChordPicker(chord = chord, canHold = canHold, keys = keys, notation = notation, onPicked = onPicked)
    }
}
