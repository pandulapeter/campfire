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
 * The meter of the style edited, alone: a song's style plays only over parts of its own meter, so this is how one made
 * for another meter, or left behind by the song's, is moved to the one it should play in. The parts' meters are their
 * own (`SongValuesRow`, a section's sheet). None for the automatic style, nor for one a later version wrote.
 */
@Composable
internal fun StyleTimeSignaturePill(
    modifier: Modifier = Modifier,
    style: BackingStyle?,
    edits: BackingEdits,
) = AnimatedVisibility(
    modifier = modifier,
    visible = style != null && !style.needsNewerVersion,
    enter = fadeIn() + expandHorizontally(),
    exit = fadeOut() + shrinkHorizontally(),
) {
    // The last style shown stays drawn while the pill leaves.
    val shown = remember { arrayOfNulls<BackingStyle>(1) }
    if (style != null) shown[0] = style
    val drawn = shown[0] ?: return@AnimatedVisibility
    var opening by remember { mutableStateOf<StyleTimeSignatureOpening?>(null) }
    val timeSignature = TimeSignature(drawn.beats, drawn.unit)
    opening?.let { opened ->
        BackingTimeSignatureSheet(
            timeSignature = timeSignature,
            onChange = { picked -> edits.changeStyleTimeSignature(picked, opened) },
            onDismiss = { opening = null },
        )
    }
    PickerChip(
        text = timeSignature.toString(),
        onClickLabel = stringResource(Res.string.metronome_time_signature),
        onClick = { opening = StyleTimeSignatureOpening(drawn) },
    )
}

/** The style as one opening of the sheet found it, which every pick of that opening refits, and their one undo step. */
private class StyleTimeSignatureOpening(val style: BackingStyle)

private fun BackingEdits.changeStyleTimeSignature(picked: TimeSignature, opening: StyleTimeSignatureOpening) {
    println("Backing style time signature changed: $picked")
    change(merge = opening) { current -> BackingDraftText.withStyleTimeSignature(current, opening.style, picked) }
}
