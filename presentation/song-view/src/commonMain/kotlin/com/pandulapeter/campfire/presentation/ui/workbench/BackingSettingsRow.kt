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
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_groove
import com.pandulapeter.campfire.presentation.resources.backing_groove_name_edited
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.GrooveChoice
import com.pandulapeter.campfire.presentation.ui.backing.GrooveChoices
import com.pandulapeter.campfire.presentation.ui.backing.GroovePickerTab
import com.pandulapeter.campfire.presentation.ui.components.animatePlacement
import com.pandulapeter.campfire.presentation.ui.groovePicker.GroovePickerSheet
import com.pandulapeter.campfire.presentation.ui.groovePicker.GroovePill

/**
 * What the Backing screen's draft is played as, a row at the head of the groove ([BackingGroovePart]), under its heading,
 * the grid's width: the style, named on a [GroovePill] opening the groove picker ([GroovePickerSheet]: the built-ins, the
 * library's grooves, and the songs' own styles of the meter of the groove edited, [grooveTimeSignature]; a style picked
 * is a copy loaded onto the draft, never a link), `*` beside its name while it differs from the version picked or saved
 * ([isEdited]), the one place the groove is named, the heading over it saying only Groove; the song's time signature
 * ([TimeSignaturePill]); and the style's swing ([GrooveSwing]). The row wraps rather than cutting a pill short, the swing
 * first. The picker's library grooves are renamed and deleted through [libraryGrooves]. The tempo and the key are the
 * draft's own ([BackingTempoPart], [BackingChartPart]).
 */
@Composable
internal fun BackingSettingsRow(
    modifier: Modifier = Modifier,
    style: BackingStyle?,
    isEdited: Boolean,
    grooves: List<BackingStyle>,
    origin: GrooveOrigin?,
    choices: GrooveChoices?,
    timeSignature: TimeSignature,
    grooveTimeSignature: TimeSignature,
    normalizeForSearch: (String) -> String,
    libraryGrooves: BackingGrooves,
    onGroovePicked: (GrooveChoice, GroovePickerTab) -> Unit,
    onNewGroove: () -> Unit,
    onTimeSignatureChanged: (picked: TimeSignature, opening: TimeSignatureSheetOpening) -> Unit,
    onSwingChanged: (Int) -> Unit,
) {
    var isPickerOpen by remember { mutableStateOf(false) }
    if (isPickerOpen) {
        GroovePickerSheet(
            choices = choices,
            style = style,
            origin = origin,
            timeSignature = grooveTimeSignature,
            normalizeForSearch = normalizeForSearch,
            onPicked = onGroovePicked,
            onNewGroove = onNewGroove,
            libraryGrooves = libraryGrooves,
            onDismiss = { isPickerOpen = false },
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
        val title = stringResource(Res.string.backing_groove)
        GroovePill(
            modifier = placement,
            text = style?.name?.let { name -> if (isEdited) textResource(Res.string.backing_groove_name_edited, name) else name } ?: title,
            onClickLabel = title,
            onClick = { isPickerOpen = true },
        )
        TimeSignaturePill(modifier = placement, timeSignature = timeSignature, grooves = grooves, onTimeSignatureChanged = onTimeSignatureChanged)
        GrooveSwing(modifier = placement, style = style, onSwingChanged = onSwingChanged)
    }
}
