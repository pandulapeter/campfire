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

/** A press of the platform's media session meant for the holder of a pause, see `HeldPause.sessionRequests`. */
public enum class SessionRequest {

    /** Play the held pause again. */
    PLAY,

    /** Pause a resume still starting, which the engine has nothing yet to pause for. */
    PAUSE,

    /** Stop: forget the held pause, and end its resume where one is starting, as the app's own Stop does. */
    STOP,
}
