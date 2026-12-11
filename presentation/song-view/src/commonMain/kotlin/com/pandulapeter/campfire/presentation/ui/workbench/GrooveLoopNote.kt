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

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_songs_groove_automatic
import com.pandulapeter.campfire.presentation.resources.groove_loop_end
import com.pandulapeter.campfire.presentation.resources.groove_loop_status
import com.pandulapeter.campfire.presentation.resources.ic_clear
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftReading
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.components.CampfireIconButton
import com.pandulapeter.campfire.presentation.ui.components.FloatingControlVisibility
import org.jetbrains.compose.resources.painterResource

/**
 * The note floating beside the Visual pane's play button while the backing plays one groove alone ([GrooveLoopSwitch]),
 * naming it ("Only “Shuffle” plays"), where play is pressed, so that a loop of one groove is never taken for the song;
 * its button ends the loop. Centred on the button, at its start side.
 */
@Composable
internal fun GrooveLoopNote(
    modifier: Modifier = Modifier,
    session: BackingSession,
    reading: BackingDraftReading,
    contentPadding: PaddingValues,
) {
    val isLooped by session.isEditedLooped.collectAsStateWithLifecycle()
    val edited by session.editedGroove.collectAsStateWithLifecycle()
    FloatingControlVisibility(
        modifier = modifier.padding(
            end = contentPadding.calculateEndPadding(LocalLayoutDirection.current) + FAB_MARGIN + FAB_SIZE + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + FAB_MARGIN + (FAB_SIZE - NOTE_HEIGHT) / 2,
        ),
        isVisible = isLooped,
        shape = CircleShape,
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
            Row(modifier = Modifier.widthIn(max = NOTE_MAX_WIDTH), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    modifier = Modifier.weight(1f, fill = false).padding(start = 20.dp),
                    text = textResource(Res.string.groove_loop_status, reading.grooveNamed(edited)?.name ?: stringResource(Res.string.backing_songs_groove_automatic)),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                CampfireIconButton(
                    icon = painterResource(Res.drawable.ic_clear),
                    label = stringResource(Res.string.groove_loop_end),
                    onClick = { session.loopEdited(false) },
                )
            }
        }
    }
}

private val NOTE_HEIGHT = 48.dp
private val NOTE_MAX_WIDTH = 320.dp
