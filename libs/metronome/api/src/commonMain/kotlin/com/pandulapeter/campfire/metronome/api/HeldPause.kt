/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.metronome.api

import com.pandulapeter.campfire.metronome.api.model.HeldPauseState
import com.pandulapeter.campfire.metronome.api.model.SessionRequest
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The media session's word about a pause a caller of the [Metronome] holds (a song's backing paused on its screen): the
 * engine keeps no state of a stopped session and plays nothing for it, so this only carries where the holder stands and
 * the session's presses to it. Every function returns at once and never throws.
 */
public interface HeldPause {

    /**
     * Where the holder of pauses stands ([HeldPauseState]), which the platform's media session follows beside the
     * engine's playback ([mediaSessionStateOf]). Set by that holder alone ([setPauseState]), at once with every change, so
     * that a pause is known before the engine's stop that makes it can be seen.
     */
    public val pauseState: StateFlow<HeldPauseState>

    /** Says where the holder stands, see [pauseState]. */
    public fun setPauseState(state: HeldPauseState)

    /**
     * Presses on headphones, the lock screen, or the notification meant for the holder ([request]), one item a press. No
     * replay: a press nobody hears does nothing.
     */
    public val sessionRequests: SharedFlow<SessionRequest>

    /** Hands a press to the holder, see [sessionRequests]; plays and stops nothing by itself. */
    public fun request(request: SessionRequest)
}
