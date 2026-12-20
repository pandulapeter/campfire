/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.dialogs.playing

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_attachment_document
import com.pandulapeter.campfire.presentation.resources.song_details_overrides_move
import org.jetbrains.compose.resources.painterResource

/**
 * The end of the Playing and Tempo sheets while the song plays otherwise than its file says: a quiet status naming where
 * the change is already kept ([status], the words Song defaults uses: a setlist's entry or the library's preferences,
 * which sync), and Move to song file, a secondary pill with a file's icon, for making it the file's instead
 * ([onMoveToSongFile], null where the file cannot take it). A state and a move rather than a hint and a Save, so that
 * nothing reads as unsaved: doing nothing keeps the change too. Both leave once the song plays as its file says, the move
 * included. It scrolls with the steppers, costing nothing of the sheet's pinned height, and the pill wraps under the
 * status where the two do not fit on one line (a long language at a large text size).
 */
@Composable
internal fun OverridesNote(
    modifier: Modifier = Modifier,
    status: String?,
    onMoveToSongFile: (() -> Unit)?,
) {
    // The last status and action stay while the row slides away, so it never leaves empty.
    val last = remember { LastState() }
    status?.let { last.status = it }
    onMoveToSongFile?.let { last.action = it }
    AnimatedVisibility(
        modifier = modifier,
        visible = status != null,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                modifier = Modifier.padding(end = 8.dp),
                text = last.status.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AnimatedVisibility(
                visible = onMoveToSongFile != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                FilledTonalButton(
                    onClick = { last.action?.invoke() },
                    // The tone of the dock's outlined pills: a tonal button's own hides the outline in the dark themes, and then
                    // reads as the sheet's button to press.
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                ) {
                    Icon(modifier = Modifier.size(ButtonDefaults.IconSize), painter = painterResource(Res.drawable.ic_attachment_document), contentDescription = null)
                    Spacer(modifier = Modifier.size(ButtonDefaults.IconSpacing))
                    Text(stringResource(Res.string.song_details_overrides_move))
                }
            }
        }
    }
}

private class LastState(var status: String? = null, var action: (() -> Unit)? = null)
