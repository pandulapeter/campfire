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

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.metronome_stop
import com.pandulapeter.campfire.presentation.resources.style_play
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayMark
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayState
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.backingPlayStateOf
import com.pandulapeter.campfire.presentation.ui.backing.withStopPreviewed
import com.pandulapeter.campfire.presentation.ui.components.controls.SelectableChip
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter

/**
 * The side panel's "Play this style on repeat", the style sheet's play button for the style the panel shows: a press plays it
 * alone ([BackingSession.loopEdited]), from the next beat where the song already plays, and while it plays the chip is
 * filled and stops it. The loop of one style lasts while the backing plays, so the floating play button, pressed after
 * any stop, plays the whole song again; the note beside it ([StyleLoopNote]) names the style while it plays alone. The
 * loop also ends as the panel leaves (the pane changed, the window narrowed), since nothing would show it any more.
 */
@Composable
internal fun StylePlayButton(
    modifier: Modifier = Modifier,
    session: BackingSession,
) {
    val isLooped by session.isEditedLooped.collectAsStateWithLifecycle()
    val isPlaying by session.player.isPlaying.collectAsStateWithLifecycle()
    val heardBeat by session.player.heardBeat.collectAsStateWithLifecycle()
    DisposableEffect(session) { onDispose { session.loopEdited(false) } }
    LaunchedEffect(session) {
        // Only a stop ends the loop, never the state the panel opens on, so a press is not undone before the start is heard.
        session.player.isPlaying.drop(1).filter { !it }.collect { session.loopEdited(false) }
    }
    val state = (if (isLooped) backingPlayStateOf(isPlaying, heardBeat) else BackingPlayState.Stopped).withStopPreviewed()
    SelectableChip(
        modifier = modifier,
        isSelected = state.isStoppable,
        role = Role.Button,
        onClick = {
            if (state.isStoppable) {
                session.player.stop()
            } else {
                session.loopEdited(true)
                if (!isPlaying) session.toggle()
            }
        },
    ) { contentColor ->
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            BackingPlayMark(modifier = Modifier.padding(end = 8.dp), state = state, size = 18.dp)
        }
        Text(
            text = stringResource(if (state.isStoppable) Res.string.metronome_stop else Res.string.style_play),
            style = MaterialTheme.typography.labelLarge,
            color = contentColor,
        )
    }
}
