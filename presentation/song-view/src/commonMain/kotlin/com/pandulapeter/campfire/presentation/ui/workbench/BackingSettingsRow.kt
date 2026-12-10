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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.data.model.groove.GrooveOrigin
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_style
import com.pandulapeter.campfire.presentation.resources.groove_starting_point
import com.pandulapeter.campfire.presentation.resources.metronome_time_signature
import com.pandulapeter.campfire.presentation.ui.backing.GrooveChoice
import com.pandulapeter.campfire.presentation.ui.backing.GrooveChoices
import com.pandulapeter.campfire.presentation.ui.backing.GroovePickerTab
import com.pandulapeter.campfire.presentation.ui.backing.canSwing
import com.pandulapeter.campfire.presentation.ui.components.controls.PickerChip
import com.pandulapeter.campfire.presentation.ui.groovePicker.GroovePickerSheet

/**
 * What the draft is played as, a row at the head of the groove ([BackingGroovePart]), under its name, the grid's width:
 * the style, named on a pill opening the groove picker ([GroovePickerSheet]: the built-ins, the library's grooves, and
 * the songs' own styles of the meter of the groove edited, [grooveTimeSignature]; a style picked is a copy loaded onto the
 * draft, never a link); the song's time signature, on a pill opening the shared picker in a sheet, every pick of one
 * opening passed with it
 * ([TimeSignatureSheetOpening]); and the style's swing ([SwingStepper]), only where its resolution can swing
 * ([canSwing]), folding away where it cannot. The style pill gives up its width first. A song's own grooves
 * ([isPickedMarked] false, the song editor's) mark no row of the picker, which they call Starting point: a pick is a copy
 * that is the song's. The tempo and the key are the song's
 * ([BackingTempoPart], [BackingChartPart]).
 */
@Composable
internal fun BackingSettingsRow(
    modifier: Modifier = Modifier,
    style: BackingStyle?,
    grooves: List<BackingStyle>,
    origin: GrooveOrigin?,
    choices: GrooveChoices?,
    timeSignature: TimeSignature,
    grooveTimeSignature: TimeSignature,
    normalizeForSearch: (String) -> String,
    onGroovePicked: (GrooveChoice, GroovePickerTab) -> Unit,
    onNewGroove: () -> Unit,
    onTimeSignatureChanged: (picked: TimeSignature, opening: TimeSignatureSheetOpening) -> Unit,
    onSwingChanged: (Int) -> Unit,
    isPickedMarked: Boolean,
) {
    var sheetOpening by remember { mutableStateOf<TimeSignatureSheetOpening?>(null) }
    var isPickerOpen by remember { mutableStateOf(false) }
    if (isPickerOpen) {
        GroovePickerSheet(
            choices = choices,
            style = style.takeIf { isPickedMarked },
            origin = origin.takeIf { isPickedMarked },
            timeSignature = grooveTimeSignature,
            normalizeForSearch = normalizeForSearch,
            onPicked = onGroovePicked,
            onNewGroove = onNewGroove,
            title = if (isPickedMarked) null else stringResource(Res.string.groove_starting_point),
            onDismiss = { isPickerOpen = false },
        )
    }
    sheetOpening?.let { opening ->
        BackingTimeSignatureSheet(
            timeSignature = timeSignature,
            onChange = { picked -> onTimeSignatureChanged(picked, opening) },
            onDismiss = { sheetOpening = null },
        )
    }
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // A song's groove is its own, so what its pill opens is a starting point, not a style it is.
        val title = stringResource(if (isPickedMarked) Res.string.backing_style else Res.string.groove_starting_point)
        PickerChip(
            modifier = Modifier.weight(1f, fill = false),
            text = style?.name ?: title,
            onClickLabel = title,
            onClick = { isPickerOpen = true },
        )
        Spacer(modifier = Modifier.width(8.dp))
        PickerChip(
            text = timeSignature.toString(),
            onClickLabel = stringResource(Res.string.metronome_time_signature),
            onClick = { sheetOpening = TimeSignatureSheetOpening(grooves) },
        )
        AnimatedVisibility(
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
    }
}
