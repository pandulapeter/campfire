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

import com.pandulapeter.campfire.presentation.resources.metronome_time_signature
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
import com.pandulapeter.campfire.data.model.style.StyleOrigin
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_discard_changes_text
import com.pandulapeter.campfire.presentation.resources.backing_discard_changes_title
import com.pandulapeter.campfire.presentation.resources.backing_style
import com.pandulapeter.campfire.presentation.resources.backing_style_name_edited
import com.pandulapeter.campfire.presentation.resources.song_editor_discard
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.isStyleOnlyInDraft
import com.pandulapeter.campfire.presentation.ui.backing.StyleChoice
import com.pandulapeter.campfire.presentation.ui.backing.StyleChoices
import com.pandulapeter.campfire.presentation.ui.backing.StylePickerTab
import com.pandulapeter.campfire.presentation.ui.components.animatePlacement
import com.pandulapeter.campfire.presentation.ui.dialogs.ConfirmationDialog
import com.pandulapeter.campfire.presentation.ui.stylePicker.StylePickerSheet
import com.pandulapeter.campfire.presentation.ui.stylePicker.StylePill

/**
 * What the Backing screen's draft is played as, a row at the head of the style ([BackingStylePart]), under its heading,
 * the grid's width: the style, named on a [StylePill] opening the style picker ([StylePickerSheet]: the built-ins, the
 * library's styles, and the songs' own styles of the meter of the style edited, [styleTimeSignature]; a style picked
 * is a copy loaded onto the draft, never a link), `*` beside its name while it differs from the version picked or saved
 * ([isEdited]), the one place the style is named, the heading over it saying only Style; the song's time signature
 * ([TimeSignaturePill]); and the style's swing ([StyleSwing]). The row wraps rather than cutting a pill short, the swing
 * first. The picker's library styles are renamed and deleted through [libraryStyles]. The tempo and the key are the
 * draft's own, both heading the chart ([BackingChartPart]). While read only mode locks the draft ([isLocked]) a style is
 * still picked to play, nothing else set.
 */
@Composable
internal fun BackingSettingsRow(
    modifier: Modifier = Modifier,
    style: BackingStyle?,
    isEdited: Boolean,
    styles: List<BackingStyle>,
    origin: StyleOrigin?,
    choices: StyleChoices?,
    timeSignature: TimeSignature,
    styleTimeSignature: TimeSignature,
    normalizeForSearch: (String) -> String,
    libraryStyles: BackingStyles,
    onStylePicked: (StyleChoice, StylePickerTab) -> Unit,
    onNewStyle: () -> Unit,
    onTimeSignatureChanged: (picked: TimeSignature, opening: TimeSignatureSheetOpening) -> Unit,
    onSwingChanged: (Int) -> Unit,
    isLocked: Boolean,
) {
    var isPickerOpen by remember { mutableStateOf(false) }
    // The load asked for over a style changed since it was picked or saved, held until the loss is confirmed.
    var pendingLoad by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun loadOrAsk(load: () -> Unit) {
        // Read only mode hides Undo, which otherwise brings back a style never saved.
        if (isEdited || (isLocked && isStyleOnlyInDraft(style, choices))) pendingLoad = load else load()
    }
    if (isPickerOpen) {
        StylePickerSheet(
            choices = choices,
            style = style,
            origin = origin,
            timeSignature = styleTimeSignature,
            normalizeForSearch = normalizeForSearch,
            onPicked = { choice, tab -> loadOrAsk { onStylePicked(choice, tab) } },
            onNewStyle = if (isLocked) null else ({ loadOrAsk(onNewStyle) }),
            libraryStyles = libraryStyles,
            onDismiss = { isPickerOpen = false },
        )
    }
    pendingLoad?.let { load ->
        ConfirmationDialog(
            title = stringResource(Res.string.backing_discard_changes_title),
            text = textResource(Res.string.backing_discard_changes_text, style?.name.orEmpty()),
            confirmLabel = stringResource(Res.string.song_editor_discard),
            onDismiss = { pendingLoad = null },
            onConfirm = {
                pendingLoad = null
                println("Backing style changes discarded")
                load()
            },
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
        val title = stringResource(Res.string.backing_style)
        StylePill(
            modifier = placement,
            text = style?.name?.let { name -> if (isEdited) textResource(Res.string.backing_style_name_edited, name) else name } ?: title,
            // The first edit of a step brings the mark in, under the finger tapping the grid below: nothing may move.
            lengthOf = style?.name ?: title,
            onClickLabel = title,
            onClick = { isPickerOpen = true },
        )
        LockableValue(modifier = placement, isLocked = isLocked, value = timeSignature.toString(), name = stringResource(Res.string.metronome_time_signature)) {
            TimeSignaturePill(timeSignature = timeSignature, styles = styles, onTimeSignatureChanged = onTimeSignatureChanged)
        }
        StyleSwing(modifier = placement, style = style.takeUnless { isLocked }, onSwingChanged = onSwingChanged)
    }
}
