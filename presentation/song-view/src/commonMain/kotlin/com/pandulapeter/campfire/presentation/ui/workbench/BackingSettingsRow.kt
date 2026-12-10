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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.MaterialTheme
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
import com.pandulapeter.campfire.presentation.resources.backing_groove
import com.pandulapeter.campfire.presentation.resources.backing_groove_automatic
import com.pandulapeter.campfire.presentation.resources.groove_starting_point
import com.pandulapeter.campfire.presentation.resources.metronome_time_signature
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.GrooveChoice
import com.pandulapeter.campfire.presentation.ui.backing.GrooveChoices
import com.pandulapeter.campfire.presentation.ui.backing.GroovePickerTab
import com.pandulapeter.campfire.presentation.ui.components.animatePlacement
import com.pandulapeter.campfire.presentation.ui.components.controls.PickerChip
import com.pandulapeter.campfire.presentation.ui.groovePicker.GroovePickerSheet

/**
 * What the draft is played as, a row at the head of the groove ([BackingGroovePart]), under its name, the grid's width:
 * the style, named on a pill opening the groove picker ([GroovePickerSheet]: the built-ins, the library's grooves, and
 * the songs' own styles of the meter of the groove edited, [grooveTimeSignature]; a style picked is a copy loaded onto the
 * draft, never a link); the song's time signature, on a pill opening the shared picker in a sheet, every pick of one
 * opening passed with it
 * ([TimeSignatureSheetOpening]); and the style's swing ([SwingStepper]), only where its resolution can swing
 * ([GrooveSwing]), folding away where it cannot. The row wraps rather than cutting a pill short, the swing first. A
 * song's own grooves ([isSongs], the song editor's) mark no row of the picker, which they call Starting point, led by From scratch
 * ([onFromScratch]) in place of New groove ([onNewGroove]): a pick is a copy that is the song's. The picker's library
 * grooves are renamed and deleted through [libraryGrooves]. The tempo and the key are the song's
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
    libraryGrooves: BackingGrooves,
    onGroovePicked: (GrooveChoice, GroovePickerTab) -> Unit,
    onNewGroove: (() -> Unit)?,
    onFromScratch: (() -> Unit)?,
    onTimeSignatureChanged: (picked: TimeSignature, opening: TimeSignatureSheetOpening) -> Unit,
    onSwingChanged: (Int) -> Unit,
    isSongs: Boolean,
) {
    var sheetOpening by remember { mutableStateOf<TimeSignatureSheetOpening?>(null) }
    var isPickerOpen by remember { mutableStateOf(false) }
    if (isPickerOpen) {
        GroovePickerSheet(
            choices = choices,
            style = style.takeUnless { isSongs },
            origin = origin.takeUnless { isSongs },
            timeSignature = grooveTimeSignature,
            normalizeForSearch = normalizeForSearch,
            onPicked = onGroovePicked,
            onNewGroove = onNewGroove,
            libraryGrooves = libraryGrooves,
            title = if (isSongs) stringResource(Res.string.groove_starting_point) else null,
            onFromScratch = onFromScratch,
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
    // A row that wraps rather than cuts a pill short, the swing going to a line of its own first, its items travelling to
    // their new places.
    val placement = Modifier.animatePlacement(MaterialTheme.motionScheme.defaultSpatialSpec())
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        // A song's groove is its own, so what its pill opens is a starting point, not a style it is.
        val title = stringResource(if (isSongs) Res.string.groove_starting_point else Res.string.backing_groove)
        PickerChip(
            modifier = placement,
            text = style?.name ?: if (isSongs) stringResource(Res.string.backing_groove_automatic) else title,
            onClickLabel = title,
            onClick = { isPickerOpen = true },
        )
        PickerChip(
            modifier = placement,
            text = timeSignature.toString(),
            onClickLabel = stringResource(Res.string.metronome_time_signature),
            onClick = { sheetOpening = TimeSignatureSheetOpening(grooves) },
        )
        GrooveSwing(modifier = placement, style = style, onSwingChanged = onSwingChanged)
    }
}
