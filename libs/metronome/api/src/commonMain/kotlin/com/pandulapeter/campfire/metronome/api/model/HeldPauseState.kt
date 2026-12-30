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

/** Where the holder of a pause stands, see `HeldPause.pauseState`. */
public enum class HeldPauseState {

    /** No pause held, and nothing playing that would keep one. */
    NONE,

    /**
     * A backing plays on a screen that keeps a pause: a stop of the engine's that pauses it is followed
     * by [PAUSED], any other by [NONE], once the holder has seen it.
     */
    KEPT,

    /** A pause is held, which a Play ([SessionRequest.PLAY]) plays again. */
    PAUSED,

    /**
     * A backing is starting, a held pause played again or a loop played in the place of another included: from the press
     * until its first bar is heard, or until the start ends unheard.
     */
    STARTING,
}
