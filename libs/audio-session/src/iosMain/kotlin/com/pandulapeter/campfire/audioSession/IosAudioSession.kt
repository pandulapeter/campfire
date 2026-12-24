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

import org.koin.core.annotation.Single
import platform.Foundation.NSLock

/**
 * The app's only way to activate or deactivate its audio session, by the rules of [SharedAudioSession]. The holders take
 * and give it back from threads of their own (an engine's coroutine, a tone's feed thread, a system notification), so it
 * is kept under a lock.
 */
@Single
class IosAudioSession {

    private val lock = NSLock()
    private val session = SharedAudioSession(IosSystemAudioSession())

    /** Null where the session would not activate. */
    fun acquire(use: AudioSessionUse): AudioSessionHold? = locked { session.acquire(use) }

    fun release(hold: AudioSessionHold) = locked { session.release(hold) }

    private inline fun <T> locked(action: () -> T): T {
        lock.lock()
        try {
            return action()
        } finally {
            lock.unlock()
        }
    }
}
