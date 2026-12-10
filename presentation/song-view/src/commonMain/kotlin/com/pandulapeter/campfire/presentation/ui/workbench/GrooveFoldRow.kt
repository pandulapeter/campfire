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
import androidx.compose.runtime.Composable
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_groove_and_tempo_hide
import com.pandulapeter.campfire.presentation.resources.backing_groove_and_tempo_show
import com.pandulapeter.campfire.presentation.resources.backing_groove_automatic
import com.pandulapeter.campfire.presentation.resources.song_details_tempo
import com.pandulapeter.campfire.presentation.resources.songs_filters_show_less
import com.pandulapeter.campfire.presentation.ui.components.animatePlacement
import com.pandulapeter.campfire.presentation.ui.components.controls.PickerChip

/**
 * The song editor's groove and tempo folded into one row at the head of its Visual page: folded, the groove's name
 * ([grooveName], else "Groove"), the time signature, and the tempo, each a pill unfolding the parts in place
 * ([onFoldChanged]); unfolded, one pill folding them again ("Show fewer", heard as hiding them), in the same spot, so
 * the press that opened them closes them.
 * Not animated: the parts it uncovers are today's, as they are drawn on the Backing screen.
 */
@Composable
internal fun GrooveFoldRow(
    isFolded: Boolean,
    grooveName: String?,
    timeSignature: String,
    bpm: Int,
    onFoldChanged: (isFolded: Boolean) -> Unit,
    contentPadding: PaddingValues,
) {
    val layoutDirection = LocalLayoutDirection.current
    // A row that wraps rather than cuts a pill short at a large text size, its pills travelling to their new places.
    val placement = Modifier.animatePlacement(MaterialTheme.motionScheme.defaultSpatialSpec())
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = contentPadding.calculateStartPadding(layoutDirection) + STEP_GRID_MARGIN,
                end = contentPadding.calculateEndPadding(layoutDirection) + STEP_GRID_MARGIN,
                top = 8.dp,
            ),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (isFolded) {
            val show = stringResource(Res.string.backing_groove_and_tempo_show)
            PickerChip(
                modifier = placement,
                text = grooveName ?: stringResource(Res.string.backing_groove_automatic),
                onClickLabel = show,
                onClick = { onFoldChanged(false) },
            )
            PickerChip(modifier = placement, text = timeSignature, onClickLabel = show, onClick = { onFoldChanged(false) })
            PickerChip(
                modifier = placement,
                text = stringResource(Res.string.song_details_tempo, bpm.toString()),
                onClickLabel = show,
                onClick = { onFoldChanged(false) },
            )
        } else {
            PickerChip(
                text = stringResource(Res.string.songs_filters_show_less),
                onClickLabel = stringResource(Res.string.backing_groove_and_tempo_hide),
                onClick = { onFoldChanged(true) },
            )
        }
    }
}
