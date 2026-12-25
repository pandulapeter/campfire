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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.metronome.api.model.TimeSignature
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_chart_replace
import com.pandulapeter.campfire.presentation.resources.backing_new_style
import com.pandulapeter.campfire.presentation.resources.style_default_for_song
import com.pandulapeter.campfire.presentation.resources.style_default_other_meter
import com.pandulapeter.campfire.presentation.resources.style_default_unfit
import com.pandulapeter.campfire.presentation.resources.style_main_name
import com.pandulapeter.campfire.presentation.resources.style_replace_title
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingStyles
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.StyleStart
import com.pandulapeter.campfire.presentation.ui.backing.fits
import com.pandulapeter.campfire.presentation.ui.components.animatePlacement
import com.pandulapeter.campfire.presentation.ui.components.controls.PICKER_CHIP_HEIGHT
import com.pandulapeter.campfire.presentation.ui.components.controls.PickerChip
import com.pandulapeter.campfire.presentation.ui.stylePicker.StyleStartSheet

/**
 * The head of a song's style edited (a song's style sheet, the song editor's Visual pane): Replace… (New style, as everywhere else one is started, on
 * the automatic style, which holds nothing a pick would replace), opening the starting points to pour one into it ([BackingSession.pour] of [session], From scratch emptying it; one undo step, its
 * name kept), offered in the style's meter (else [timeSignature]), the swing where the style can swing, the
 * [actions] where given (the side panel's Rename and Remove), then Default style for the song on every style, greyed out where
 * its meter is not the song's ([defaultStyleFitOf]), wrapping as the row narrows; under them, what such a meter means.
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
    val fit = defaultStyleFitOf(reading, style)
    Column(modifier = modifier) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            val label = stringResource(if (style == null) Res.string.backing_new_style else Res.string.backing_chart_replace)
            // A plain pill, not a StylePill: it acts on the style already open here rather than picking one, so the style
            // mark would only repeat what the panel around it says.
            PickerChip(
                modifier = placement,
                text = label,
                onClickLabel = if (style == null) label else stringResource(Res.string.style_replace_title),
                onClick = { isPickerOpen = true },
            )
            StyleTimeSignaturePill(modifier = placement, style = style, edits = edits)
            StyleSwing(modifier = placement, style = style, onSwingChanged = edits::changeSwing)
            if (actions != null) Box(modifier = placement) { actions() }
            AnimatedVisibility(modifier = placement, visible = style != null, enter = fadeIn() + expandHorizontally(), exit = fadeOut() + shrinkHorizontally()) {
                DefaultStyleCheckbox(
                    isDefault = fit != DefaultStyleFit.OTHER_METER && style != null && style.name == reading.style?.name,
                    isEnabled = fit != DefaultStyleFit.OTHER_METER,
                    onChanged = { isDefault -> style?.let { if (isDefault) session.nameSongStyle(it.name) else session.clearSongStyle() } },
                )
            }
        }
        DefaultStyleMeterNote(fit = fit, style = style, songs = reading.timeSignature)
    }
}

/** Why Default style is greyed out, or why the default checked plays nowhere: the style's meter is not the song's ([fit]). */
@Composable
private fun DefaultStyleMeterNote(fit: DefaultStyleFit?, style: BackingStyle?, songs: TimeSignature) {
    val unfit = style?.takeIf { fit == DefaultStyleFit.OTHER_METER || fit == DefaultStyleFit.UNFIT_DEFAULT }
    AnimatedVisibility(visible = unfit != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
        // Kept while it leaves, so that it leaves saying what it said. Not a state: nothing is redrawn for it.
        val shown = remember { arrayOfNulls<String>(1) }
        if (unfit != null) {
            shown[0] = textResource(
                if (fit == DefaultStyleFit.OTHER_METER) Res.string.style_default_other_meter else Res.string.style_default_unfit,
                TimeSignature(unfit.beats, unfit.unit).toString(),
                songs.toString(),
            )
        }
        Text(
            modifier = Modifier.padding(top = 8.dp),
            text = shown[0].orEmpty(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Default style for the song, a checkbox rather than a button, so that the song's default shows it too: checked on the
 * style every part naming none plays, where a press leaves the song with no default (those parts then play the automatic
 * style); greyed out, never left out, on a style that cannot be the default ([DefaultStyleMeterNote] saying why). A box
 * with its label, as tall as the pills beside it, rather than a chip, whose check arriving would move its label. The
 * label toggles the box too, so the whole row is the one control a screen reader lands on.
 */
@Composable
private fun DefaultStyleCheckbox(isDefault: Boolean, isEnabled: Boolean, onChanged: (isDefault: Boolean) -> Unit) = Row(
    modifier = Modifier
        .clip(MaterialTheme.shapes.small)
        .toggleable(value = isDefault, enabled = isEnabled, role = Role.Checkbox, onValueChange = onChanged)
        .heightIn(min = PICKER_CHIP_HEIGHT)
        .padding(start = 4.dp, end = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Checkbox(checked = isDefault, onCheckedChange = null, enabled = isEnabled)
    Text(
        text = stringResource(Res.string.style_default_for_song),
        style = MaterialTheme.typography.labelLarge,
        color = animateColorAsState(MaterialTheme.colorScheme.onSurface.copy(alpha = if (isEnabled) 1f else DISABLED_LABEL_ALPHA)).value,
    )
}

/** Material's own fade of a disabled control's label. */
private const val DISABLED_LABEL_ALPHA = 0.38f

/** How a style's meter stands to its song's, which decides what Default style offers and says. */
internal enum class DefaultStyleFit {

    /** Of the song's meter: it may be the default, or is. */
    FITS,

    /** Of another meter and not the default: it cannot be, since only a section of its meter can play it. */
    OTHER_METER,

    /** The default, of another meter than the song's now: no part plays it, and it can still be unchecked. */
    UNFIT_DEFAULT,
}

/** The [DefaultStyleFit] of [style], one the song read as [reading] holds; null for the automatic style, which is no style. */
internal fun defaultStyleFitOf(reading: BackingDraftReading, style: BackingStyle?) = when {
    style == null -> null
    style.fits(reading.timeSignature) -> DefaultStyleFit.FITS
    style.name == reading.style?.name -> DefaultStyleFit.UNFIT_DEFAULT
    else -> DefaultStyleFit.OTHER_METER
}
