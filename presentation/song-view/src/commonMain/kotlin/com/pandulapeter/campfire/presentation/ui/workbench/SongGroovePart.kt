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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_groove
import com.pandulapeter.campfire.presentation.resources.backing_groove_automatic
import com.pandulapeter.campfire.presentation.resources.edit_groove
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.fits
import com.pandulapeter.campfire.presentation.ui.components.animatePlacement
import com.pandulapeter.campfire.presentation.ui.groovePicker.GroovePill
import com.pandulapeter.campfire.presentation.ui.songBacking.LocalSongGrooveOpener

/**
 * The song's groove and time signature at the head of a song's Visual page, under the Groove heading, always shown whole:
 * the groove on a [GroovePill] (its name, "Automatic" where the song names none) opening the groove sheet on it, the
 * one song details opens ([LocalSongGrooveOpener]: its steps, swing, starting point, and the song's other grooves), so
 * that a groove is edited in one way everywhere; the time signature on its pill ([TimeSignaturePill]), refitting the
 * grooves of the song's meter. The tempo stands under them as a part of its own.
 */
@Composable
internal fun SongGroovePart(
    reading: BackingDraftReading,
    edits: BackingEdits,
    contentPadding: PaddingValues,
) = BackingPart(
    title = stringResource(Res.string.backing_groove),
    contentPadding = contentPadding,
) {
    val layoutDirection = LocalLayoutDirection.current
    val opener = LocalSongGrooveOpener.current
    val timeSignature = reading.timeSignature
    // Wrapping rather than cutting a pill short at a large text size, as the Backing screen's row does.
    val placement = Modifier.animatePlacement(MaterialTheme.motionScheme.defaultSpatialSpec())
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = contentPadding.calculateStartPadding(layoutDirection) + STEP_GRID_MARGIN,
                end = contentPadding.calculateEndPadding(layoutDirection) + STEP_GRID_MARGIN,
            ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        GroovePill(
            modifier = placement,
            text = reading.style?.name ?: stringResource(Res.string.backing_groove_automatic),
            onClickLabel = stringResource(Res.string.edit_groove),
            isEnabled = opener != null,
            onClick = { opener?.openSongGroove() },
        )
        TimeSignaturePill(
            modifier = placement,
            timeSignature = timeSignature,
            grooves = reading.grooves.filter { it.fits(timeSignature) },
            onTimeSignatureChanged = { picked, opening -> edits.changeTimeSignature(timeSignature, picked, opening) },
        )
    }
}
