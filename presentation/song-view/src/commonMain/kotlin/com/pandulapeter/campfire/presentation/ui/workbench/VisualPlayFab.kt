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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.backingPlayStateOf
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut

/**
 * The song editor's Visual pane's play and stop ([BackingPlayFab], the Preview's too) on the pane's own [session]: the
 * song's backing from its first bar, looping as the pane's does, or the stop of whatever plays, a part's head's play
 * included. M presses it while the pane is shown (`MetronomeController.toggleMetronomeByKey`).
 */
@Composable
internal fun VisualPlayFab(
    modifier: Modifier = Modifier,
    session: BackingSession,
    contentPadding: PaddingValues,
) {
    val isPlaying = session.player.isPlaying.collectAsStateWithLifecycle()
    val heardBeat = session.player.heardBeat.collectAsStateWithLifecycle()
    // Derived, so that a beat recomposes the button only while it changes the mark (the count-in).
    val playState by remember(session) { derivedStateOf { backingPlayStateOf(isPlaying.value, heardBeat.value) } }
    BackingPlayFab(
        modifier = modifier,
        playState = playState,
        onPlayStop = remember(session) {
            {
                println(if (session.player.isPlaying.value) "Visual backing stopped" else "Visual backing played from the top")
                session.toggle()
            }
        },
        shortcut = KeyShortcut.METRONOME,
        contentPadding = contentPadding,
    )
}
