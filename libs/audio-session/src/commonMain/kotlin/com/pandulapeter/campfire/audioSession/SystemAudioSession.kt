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

/** The process's one audio session, as the system offers it. */
internal interface SystemAudioSession {

    /** Sets the session up for [use] and activates it; false where the system refuses either. */
    fun activate(use: AudioSessionUse): Boolean

    /** Gives the session back, which stops everything of the app's still playing or recording through it. */
    fun deactivate()
}
