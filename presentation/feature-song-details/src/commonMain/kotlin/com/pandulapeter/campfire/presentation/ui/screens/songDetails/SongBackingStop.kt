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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.stateDescription
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_style_heard
import com.pandulapeter.campfire.presentation.resources.song_details_backing_heard_part
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayState
import com.pandulapeter.campfire.presentation.ui.backing.backingPlayStateOf
import com.pandulapeter.campfire.presentation.ui.songBacking.SongBackingControls

/**
 * A song's backing sounding on song details (playing, counting in, or being arranged), which the backing's button pauses
 * while it does ([rememberBackingButtonState]): what its mark shows ([state]), its press ([pause], or [stop] for a tab
 * looping alone), and the part heard ([heardPart], null during the count-in or for a part with no name), which a screen reader
 * hears as its state. That state is announced as the backing starts, politely, but not again as the backing moves on to
 * another part ([isAnnounced]): a song plays through its parts, and a reader would hear one every few seconds.
 */
@Immutable
internal data class SongBackingStop(
    val state: BackingPlayState,
    val heardPart: String?,
    val isAnnounced: Boolean,
    val pause: () -> Unit,
    val stop: () -> Unit,
)

/** The [SongBackingStop] of [controls]' backing while one sounds, else null; recomposing only as its mark or its part changes. */
@Composable
internal fun rememberSongBackingStop(controls: SongBackingControls?): SongBackingStop? {
    controls ?: return null
    val song by controls.playback.song.collectAsStateWithLifecycle()
    val isPlaying = controls.player.isPlaying.collectAsStateWithLifecycle()
    val heardBeat = controls.player.heardBeat.collectAsStateWithLifecycle()
    // Derived, so that a beat recomposes the button only while it changes the mark (the count-in) or the part.
    val state by remember { derivedStateOf { backingPlayStateOf(isPlaying.value, heardBeat.value) } }
    val playing = song ?: return null
    val heardPart by remember(controls, playing) { derivedStateOf { controls.heardParts[playing]?.invoke() } }
    // The first part heard since this backing started, the one the announcement names; remembered only while it plays,
    // so a backing started again is announced again.
    val firstPart = remember(controls, playing) { FirstHeardPart() }
    val part = heardPart
    if (firstPart.name == null) firstPart.name = part
    val isAnnounced = part == null || part == firstPart.name
    return remember(playing, state, part, isAnnounced) {
        // Until the player is under way the song is still being arranged: Pause is offered from the press on.
        SongBackingStop(
            state = state.takeIf { it.isStoppable } ?: BackingPlayState.Starting,
            heardPart = part,
            isAnnounced = isAnnounced,
            pause = { controls.playback.pause(playing) },
            stop = {
                println("Dock: backing stopped")
                controls.playback.stop(playing)
            },
        )
    }
}

/**
 * What a screen reader hears of [stop] besides its label: "Playing: Verse 1", the part heard, as the button's state, in a
 * polite live region while [SongBackingStop.isAnnounced]. Nothing during the count-in, so the announcement waits for
 * the part it names.
 */
@Composable
internal fun songBackingStopSemantics(stop: SongBackingStop): SemanticsPropertyReceiver.() -> Unit {
    val description = when {
        stop.state != BackingPlayState.Playing -> null
        stop.heardPart != null -> textResource(Res.string.song_details_backing_heard_part, stop.heardPart)
        else -> stringResource(Res.string.backing_style_heard)
    }
    return {
        if (description != null) stateDescription = description
        if (stop.isAnnounced) liveRegion = LiveRegionMode.Polite
    }
}

/** The first part a backing was heard in, see [rememberSongBackingStop]. Not a state: it is written and read in the same composition. */
private class FirstHeardPart(var name: String? = null)
