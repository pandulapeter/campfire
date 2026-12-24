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

/** A session as the system keeps it, taken away by the system itself with [interrupt] and [resetMediaServices]. */
internal class FakeSystemAudioSession : SystemAudioSession {

    /** What the session is set up for; null for the system's own default, which neither plays over the switch nor records. */
    var use: AudioSessionUse? = null
        private set
    var isActive = false
        private set
    var deactivations = 0
        private set
    var isRefusing = false

    override fun activate(use: AudioSessionUse): Boolean {
        if (isRefusing) return false
        this.use = use
        isActive = true
        return true
    }

    override fun deactivate() {
        isActive = false
        deactivations++
    }

    fun interrupt() {
        isActive = false
    }

    fun resetMediaServices() {
        isActive = false
        use = null
    }
}
