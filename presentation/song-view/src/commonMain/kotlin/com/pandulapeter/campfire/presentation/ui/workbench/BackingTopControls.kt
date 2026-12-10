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
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.ui.backing.BackingSession
import com.pandulapeter.campfire.presentation.ui.backing.backingPlayStateOf
import com.pandulapeter.campfire.presentation.ui.components.appBar.NEW_ITEM_BUTTON_TOP_INSET
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeController
import com.pandulapeter.campfire.presentation.ui.metronome.MetronomeIconBeat
import com.pandulapeter.campfire.presentation.ui.metronome.rememberMetronomeIconBeat

/**
 * The click toggle's mark, moved by the engine's beats as the Metronome tab's and the dock's are, where the visual beat
 * is on; only while the clicks sound under the backing, since a silenced click still runs the engine's beats.
 */
@Composable
internal fun rememberClickBeat(controller: MetronomeController, isClickSounding: Boolean): MetronomeIconBeat {
    val metronomeSettings = controller.metronomeSettings.collectAsStateWithLifecycle()
    val isVisualBeatEnabled by remember(metronomeSettings) { derivedStateOf { metronomeSettings.value.isVisualBeatEnabled } }
    return rememberMetronomeIconBeat(
        playback = controller.metronomePlayback,
        beats = controller.metronomeBeats,
        isEnabled = isClickSounding && isVisualBeatEnabled,
    )
}

/**
 * The pinned transport: the [viewToggle], then the pill of Undo and Redo (where [isHistoryShown]), the click, and the
 * [menu], and play and stop: the workbench's, and song details' groove sheet's, which has neither a toggle nor a menu.
 */
@Composable
internal fun BackingTopControls(
    session: BackingSession,
    isPlaying: Boolean,
    isClickSounding: Boolean,
    clickBeat: MetronomeIconBeat,
    contentPadding: PaddingValues,
    isHistoryShown: Boolean,
    menu: @Composable () -> Unit,
    viewToggle: @Composable () -> Unit,
) {
    val canUndo by session.draft.canUndo.collectAsStateWithLifecycle()
    val canRedo by session.draft.canRedo.collectAsStateWithLifecycle()
    val heardBeat = session.player.heardBeat.collectAsStateWithLifecycle()
    // Derived, so that a beat recomposes the controls only while it changes what the play button shows (the count-in).
    val playState by remember(isPlaying) { derivedStateOf { backingPlayStateOf(isPlaying, heardBeat.value) } }
    BackingControls(
        modifier = Modifier.padding(top = NEW_ITEM_BUTTON_TOP_INSET),
        playState = playState,
        isClickSounding = isClickSounding,
        clickBeat = clickBeat,
        canUndo = canUndo,
        canRedo = canRedo,
        onUndo = if (isHistoryShown) ({ session.undo() }) else null,
        onRedo = { session.redo() },
        onClickToggled = session.player::toggleClick,
        onPlayStop = session::toggle,
        contentPadding = contentPadding,
        menu = menu,
        viewToggle = viewToggle,
    )
}
