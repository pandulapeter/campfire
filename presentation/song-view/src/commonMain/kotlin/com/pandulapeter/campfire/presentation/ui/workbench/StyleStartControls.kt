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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_chart_replace
import com.pandulapeter.campfire.presentation.resources.ic_check
import com.pandulapeter.campfire.presentation.resources.style_default
import com.pandulapeter.campfire.presentation.resources.style_main_name
import com.pandulapeter.campfire.presentation.resources.style_replace_title
import com.pandulapeter.campfire.presentation.resources.style_start_from
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.StyleStart
import com.pandulapeter.campfire.presentation.ui.backing.fits
import com.pandulapeter.campfire.presentation.ui.components.animatePlacement
import com.pandulapeter.campfire.presentation.ui.components.controls.PickerChip
import com.pandulapeter.campfire.presentation.ui.components.controls.SelectableChip
import com.pandulapeter.campfire.presentation.ui.stylePicker.StyleStartSheet
import org.jetbrains.compose.resources.painterResource

/**
 * The head of a song's style edited (a song's style sheet, the song editor's Visual pane): Replace… (Start from… on
 * the automatic style, which holds nothing a pick would replace), opening the starting points to pour one into it ([BackingSession.pour] of [session], From scratch emptying it; one undo step, its
 * name kept), offered in the style's meter (else [timeSignature]), the swing where the style can swing, the
 * [actions] where given (the side panel's Rename and Remove), then Default style where the style may be the default of
 * [reading] ([canBeDefault]), wrapping as the row narrows.
 */
@Composable
internal fun StyleStartControls(
    modifier: Modifier,
    reading: BackingDraftReading,
    style: BackingStyle?,
    session: BackingSession,
    timeSignature: TimeSignature,
    styles: BackingStyles,
    subtitle: String,
    edits: BackingEdits,
    actions: (@Composable () -> Unit)? = null,
) {
    var isPickerOpen by remember { mutableStateOf(false) }
    if (isPickerOpen) {
        val mainName = stringResource(Res.string.style_main_name)
        StyleStartSheet(
            styles = styles,
            timeSignature = style?.let { TimeSignature(it.beats, it.unit) } ?: timeSignature,
            subtitle = subtitle,
            replaced = style?.name,
            onPicked = { choice, tab -> session.pour(StyleStart.StartingPoint(choice, tab), mainName) },
            onBlank = { session.pour(StyleStart.Blank, mainName) },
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
        val label = stringResource(if (style == null) Res.string.style_start_from else Res.string.backing_chart_replace)
        // A plain pill, not a StylePill: it acts on the style already open here rather than picking one, so the style
        // mark would only repeat what the panel around it says.
        PickerChip(
            modifier = placement,
            text = label,
            onClickLabel = if (style == null) label else stringResource(Res.string.style_replace_title),
            onClick = { isPickerOpen = true },
        )
        StyleSwing(modifier = placement, style = style, onSwingChanged = edits::changeSwing)
        if (actions != null) Box(modifier = placement) { actions() }
        AnimatedVisibility(
            modifier = placement,
            visible = canBeDefault(reading, style),
            enter = fadeIn() + expandHorizontally(),
            exit = fadeOut() + shrinkHorizontally(),
        ) {
            DefaultStyleChip(
                isDefault = style != null && style.name == reading.style?.name,
                onChanged = { isDefault -> style?.let { if (isDefault) session.nameSongStyle(it.name) else session.clearSongStyle() } },
            )
        }
    }
}

/**
 * Default style, a checkbox rather than a button, so that the song's default shows it too: checked on the style every
 * part naming none plays, where a press leaves the song with no default (those parts then play the automatic style).
 */
@Composable
private fun DefaultStyleChip(isDefault: Boolean, onChanged: (isDefault: Boolean) -> Unit) = SelectableChip(
    isSelected = isDefault,
    role = Role.Checkbox,
    onClick = { onChanged(!isDefault) },
) { contentColor ->
    AnimatedVisibility(visible = isDefault, enter = fadeIn() + expandHorizontally(), exit = fadeOut() + shrinkHorizontally()) {
        Icon(
            modifier = Modifier.padding(end = 8.dp).size(FilterChipDefaults.IconSize),
            painter = painterResource(Res.drawable.ic_check),
            contentDescription = null,
            tint = contentColor,
        )
    }
    Text(text = stringResource(Res.string.style_default), style = MaterialTheme.typography.labelLarge, color = contentColor)
}

/**
 * Whether [style], one the song read as [reading] holds, may be the song's default: it is of the song's meter, or is
 * the default already (which can always be unchecked).
 */
internal fun canBeDefault(reading: BackingDraftReading, style: BackingStyle?) =
    style != null && (style.name == reading.style?.name || style.fits(reading.timeSignature))
