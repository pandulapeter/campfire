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

import com.pandulapeter.campfire.metronome.api.model.MetronomePlayback
import com.pandulapeter.campfire.metronome.api.model.SessionRequest

/** Play pressed on a platform's media session: plays the held pause again, and nothing where none is held. */
public fun Metronome.playFromSession(): Unit = request(SessionRequest.PLAY)

/**
 * Pause pressed on a platform's media session: what the engine plays is paused on the engine ([Metronome.pause]), which a
 * song's backing keeps its place on and a plain click ends at, and a backing still starting (a first press or a resume,
 * its loop still being arranged) through its holder, the engine having nothing yet to pause.
 */
public fun Metronome.pauseFromSession() {
    if (playback.value is MetronomePlayback.Playing) pause() else request(SessionRequest.PAUSE)
}

/**
 * Stop pressed on a platform's media session: ends the engine and the holder's pause with it, as the app's own Stop
 * would, so that a pause held, or a resume of it still starting, is forgotten rather than left for the page to resume.
 */
public fun Metronome.stopFromSession() {
    stop()
    request(SessionRequest.STOP)
}
