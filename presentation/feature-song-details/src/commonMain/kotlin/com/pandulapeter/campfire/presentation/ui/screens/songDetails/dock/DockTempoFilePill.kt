/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_attachment_document
import com.pandulapeter.campfire.presentation.resources.song_details_overrides_move
import com.pandulapeter.campfire.presentation.ui.components.CampfireTooltip
import org.jetbrains.compose.resources.painterResource

/**
 * The metronome panel's way to the Tempo sheet and its Move to song file, a round outlined pill [size] across with a
 * file's icon, there only while the tempo is not the file's ([isShown]): the panel's stepper stands where the tempo chip
 * would open the sheet, and nothing else on it says that a tempo set there can become the song's. It opens the sheet
 * ([onClick]) and writes nothing itself: the stepper is set mid-song, and a write stays the sheet's deliberate act.
 *
 * It stands right after the stepper and brings the gap between them along as it comes and goes ([gap]), so the row the
 * two are in puts none there, and the beats beside it glide rather than jump.
 */
@Composable
internal fun RowScope.DockTempoFilePill(
    isShown: Boolean,
    size: Dp,
    gap: Dp,
    onClick: () -> Unit,
) = AnimatedVisibility(
    visible = isShown,
    enter = fadeIn() + expandHorizontally(expandFrom = Alignment.Start),
    exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.Start),
) {
    val label = stringResource(Res.string.song_details_overrides_move)
    CampfireTooltip(modifier = Modifier.padding(start = gap), label = label) {
        DockControlPill(
            modifier = Modifier.size(size),
            onClickLabel = label,
            onClick = {
                println("Dock: tempo sheet")
                onClick()
            },
        ) {
            // Named inside the pill, whose press is taken by a box of its own within its surface: a name on the surface
            // would be a node apart from the one that is pressed.
            Box(modifier = Modifier.semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
                Icon(
                    modifier = Modifier.size(DOCK_END_MARK_SIZE),
                    painter = painterResource(Res.drawable.ic_attachment_document),
                    contentDescription = null,
                )
            }
        }
    }
}
