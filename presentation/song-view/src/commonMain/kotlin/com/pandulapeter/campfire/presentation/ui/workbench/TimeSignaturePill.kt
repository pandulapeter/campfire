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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.metronome_time_signature
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftText
import com.pandulapeter.campfire.presentation.ui.components.controls.PickerChip

/**
 * The song's time signature on a pill opening the shared picker in a sheet ([BackingTimeSignatureSheet]), every pick of
 * one opening passed with it ([TimeSignatureSheetOpening], refitting the [grooves] of the meter it opened on).
 */
@Composable
internal fun TimeSignaturePill(
    modifier: Modifier = Modifier,
    timeSignature: TimeSignature,
    grooves: List<BackingStyle>,
    onTimeSignatureChanged: (picked: TimeSignature, opening: TimeSignatureSheetOpening) -> Unit,
) {
    var sheetOpening by remember { mutableStateOf<TimeSignatureSheetOpening?>(null) }
    sheetOpening?.let { opening ->
        BackingTimeSignatureSheet(
            timeSignature = timeSignature,
            onChange = { picked -> onTimeSignatureChanged(picked, opening) },
            onDismiss = { sheetOpening = null },
        )
    }
    PickerChip(
        modifier = modifier,
        text = timeSignature.toString(),
        onClickLabel = stringResource(Res.string.metronome_time_signature),
        onClick = { sheetOpening = TimeSignatureSheetOpening(grooves) },
    )
}

/** A time signature picked on [TimeSignaturePill] written into the draft, refitting the grooves of the song's meter. */
internal fun BackingEdits.changeTimeSignature(current: TimeSignature, picked: TimeSignature, opening: TimeSignatureSheetOpening) {
    if (picked == current) return
    println("Backing time signature changed: $picked")
    change(merge = opening) { text -> BackingDraftText.withTimeSignature(text, picked, opening.styles) }
}
