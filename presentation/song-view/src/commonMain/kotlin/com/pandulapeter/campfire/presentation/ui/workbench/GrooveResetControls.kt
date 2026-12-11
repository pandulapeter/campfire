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
import androidx.compose.foundation.layout.Box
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
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.groove_reset
import com.pandulapeter.campfire.presentation.ui.backing.BackingGrooves
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.GrooveStart
import com.pandulapeter.campfire.presentation.ui.components.animatePlacement
import com.pandulapeter.campfire.presentation.ui.components.controls.PickerChip
import com.pandulapeter.campfire.presentation.ui.groovePicker.GrooveStartSheet

/**
 * The head of a song's groove edited (song details' groove sheet, the song editor's Visual pane): Reset, opening the
 * starting points to pour one into it ([BackingSession.pour] of [session], From scratch emptying it; one undo step, its
 * name kept), offered in the groove's meter (else [timeSignature]), the swing where the groove can swing, then the
 * [actions] where given (the side panel's Rename and Remove), wrapping as the row narrows.
 */
@Composable
internal fun GrooveResetControls(
    modifier: Modifier,
    style: BackingStyle?,
    session: BackingSession,
    timeSignature: TimeSignature,
    grooves: BackingGrooves,
    subtitle: String,
    edits: BackingEdits,
    actions: (@Composable () -> Unit)? = null,
) {
    var isPickerOpen by remember { mutableStateOf(false) }
    if (isPickerOpen) {
        GrooveStartSheet(
            grooves = grooves,
            timeSignature = style?.let { TimeSignature(it.beats, it.unit) } ?: timeSignature,
            subtitle = subtitle,
            onPicked = { choice, tab -> session.pour(GrooveStart.StartingPoint(choice, tab)) },
            onBlank = { name -> session.pour(GrooveStart.Blank(name)) },
            onDismiss = { isPickerOpen = false },
        )
    }
    // Wrapping rather than cutting the pill short, as the workbench's row does.
    val placement = Modifier.animatePlacement(MaterialTheme.motionScheme.defaultSpatialSpec())
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        val label = stringResource(Res.string.groove_reset)
        // A plain pill, not a GroovePill: it acts on the groove already open here rather than picking one, so the groove
        // mark would only repeat what the panel around it says.
        PickerChip(
            modifier = placement,
            text = label,
            onClickLabel = label,
            onClick = { isPickerOpen = true },
        )
        GrooveSwing(modifier = placement, style = style, onSwingChanged = edits::changeSwing)
        if (actions != null) Box(modifier = placement) { actions() }
    }
}
