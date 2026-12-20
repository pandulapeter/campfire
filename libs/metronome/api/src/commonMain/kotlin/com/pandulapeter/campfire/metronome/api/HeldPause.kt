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

import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The media session's word about a pause a caller of the [Metronome] holds (a song's backing paused on its screen): the
 * engine keeps no state of a stopped session and plays nothing for it, so this only carries whether one is held and the
 * session's Play to whoever holds it. Every function returns at once and never throws.
 */
public interface HeldPause {

    /**
     * Whether a caller holds a pause that [requestPlay] plays again, which the platform's media session then shows as
     * paused, with Play, while the click is stopped. Set by that caller alone ([setResumable]).
     */
    public val isResumable: StateFlow<Boolean>

    /** Says whether a pause is held, see [isResumable]: set as one is made, and cleared as it is forgotten or played. */
    public fun setResumable(isResumable: Boolean)

    /**
     * Play pressed on headphones, the lock screen, or the notification ([requestPlay]), one item a press, for the holder
     * of the pause ([isResumable]) to play it again. No replay: a press nobody hears does nothing.
     */
    public val playRequests: SharedFlow<Unit>

    /** Asks for the held pause to be played again, see [playRequests]; plays nothing by itself. */
    public fun requestPlay()
}
