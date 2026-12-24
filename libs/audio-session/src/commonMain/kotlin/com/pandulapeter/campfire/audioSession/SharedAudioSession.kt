/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.audioSession

/**
 * Who holds the [system]'s session. Deactivating it stops whatever still runs through it, whoever started that, so it is
 * given back only by its last holder; and it is set up for the most any of its holders needs, so that a tone joining the
 * microphone does not take the recording away.
 *
 * An interruption or a reset of the media services takes the session from under its holders, each of which gives its hold
 * back in its own time. So nothing is remembered of how the system's session was left: every [acquire] sets it up and
 * activates it again.
 *
 * Not thread-safe: the caller confines it.
 */
internal class SharedAudioSession(private val system: SystemAudioSession) {

    private val holds = mutableListOf<AudioSessionHold>()

    /** Null where the session would not activate; nothing is then held, and the holders before keep theirs. */
    fun acquire(use: AudioSessionUse): AudioSessionHold? {
        val hold = AudioSessionHold(use)
        if (!system.activate((holds + hold).maxOf(AudioSessionHold::use))) return null
        holds += hold
        return hold
    }

    /** Gives [hold] back; one given back already is ignored. */
    fun release(hold: AudioSessionHold) {
        if (holds.remove(hold) && holds.isEmpty()) system.deactivate()
    }
}
