/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_backing_pause
import com.pandulapeter.campfire.presentation.resources.song_details_backing_play_from_start
import com.pandulapeter.campfire.presentation.resources.song_details_backing_resume
import com.pandulapeter.campfire.presentation.resources.song_details_backing_stop
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayState
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.songBacking.SongBackingControls

/**
 * What the button playing and pausing a song's backing beside the step buttons (`SongBackingButton`) shows and does: its
 * [label], the [shortcut] it names (Space, but not while the song scrolls by itself and no backing plays or is paused,
 * when Space is auto scroll's), its mark's [state], whether its mark is play and pause rather than play and stop
 * ([isPausing]), whether the backing sounds ([isActive]), its press, and what a screen reader hears of it besides the
 * label ([stateSemantics]).
 */
internal class BackingButtonState(
    val label: String,
    val shortcut: KeyShortcut?,
    val state: BackingPlayState,
    val isPausing: Boolean,
    val isActive: Boolean,
    val onClick: () -> Unit,
    val stateSemantics: SemanticsPropertyReceiver.() -> Unit,
)

/**
 * The [BackingButtonState] of a button playing the backing of the song [fileName] from where it was paused, else from the
 * loop's first bar, as Space does, and pausing it while it plays ([rememberSongBackingStop]; a tab looping alone, which
 * has no place to come back to, stops); a press that plays leaves the [breadcrumb]. Its play names the start or the
 * resume, so that a screen reader tells it from a section's chip, which plays from its section.
 */
@Composable
internal fun rememberBackingButtonState(backing: SongBackingControls, fileName: String, breadcrumb: String): BackingButtonState {
    val stop = rememberSongBackingStop(backing)
    val isPaused = backing.playback.paused.collectAsStateWithLifecycle().value?.fileName == fileName
    val isTabAlone = backing.playback.tab.collectAsStateWithLifecycle().value != null
    val isPausing = stop == null || !isTabAlone
    val play: () -> Unit = {
        println(breadcrumb)
        backing.starts[fileName]?.invoke()
    }
    return BackingButtonState(
        label = stringResource(
            when {
                stop != null -> if (isPausing) Res.string.song_details_backing_pause else Res.string.song_details_backing_stop
                isPaused -> Res.string.song_details_backing_resume
                else -> Res.string.song_details_backing_play_from_start
            },
        ),
        shortcut = KeyShortcut.PLAY.takeIf { stop != null || isPaused || !backing.isAutoScrollTaking() },
        state = stop?.state ?: BackingPlayState.Stopped,
        isPausing = isPausing,
        isActive = stop != null,
        onClick = stop?.let { if (isPausing) it.pause else it.stop } ?: play,
        stateSemantics = stop?.let { songBackingStopSemantics(it) } ?: {},
    )
}
