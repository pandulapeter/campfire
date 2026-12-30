/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome.api.model

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/** What the platform's media session shows, see [mediaSessionStateOf]. */
public enum class MediaSessionState {

    /** Playing, or starting to play: the session is up as playing, and the process kept as media playback. */
    PLAYING,

    /** A held pause: the session is up as paused, with Play. */
    PAUSED,

    /** The engine stopped and the holder of pauses has yet to say whether that was a pause: what is shown stays. */
    WAITING,

    /** Nothing plays and no pause is held: the session ends. */
    ENDED,
}

/**
 * What the media session shows for the engine's [playback] and the holder's [pause]. A start shows as playing from the
 * press, whatever its arranging takes and whatever it stops first, and a stop of a backing that keeps its pause is waited on until the holder has
 * seen it ([HeldPauseState.KEPT]), never on a timer.
 */
public fun mediaSessionStateOf(playback: MetronomePlayback, pause: HeldPauseState): MediaSessionState = when {
    playback is MetronomePlayback.Playing || pause == HeldPauseState.STARTING -> MediaSessionState.PLAYING
    pause == HeldPauseState.PAUSED -> MediaSessionState.PAUSED
    pause == HeldPauseState.KEPT -> MediaSessionState.WAITING
    else -> MediaSessionState.ENDED
}

/**
 * What the media session shows ([mediaSessionStateOf]) as the engine's [playback] and the holder's [pause] change, the one
 * flow every platform's session follows. A state is passed on only when it differs from the one before, since the engine
 * hands over a new playing state for every change of its mix (a fader dragged, a part muted, a backing edited) and each
 * would draw the whole session again (on Android its notification, posted at a rate the system limits); an end alone is
 * passed on every time, as a stop is what ends a session that may have been started again since the last one.
 */
public fun mediaSessionStates(playback: Flow<MetronomePlayback>, pause: Flow<HeldPauseState>): Flow<MediaSessionState> =
    combine(playback, pause, ::mediaSessionStateOf).distinctUntilChanged { old, new -> old == new && new != MediaSessionState.ENDED }
