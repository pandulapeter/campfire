/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.preferences

/**
 * The bars of clicks a backing started from silence is counted in with on this device ([UserPreferences.backingCountInBars]):
 * none, one (the default: the play button counts its beats, so a player sees and hears where the first bar falls), or
 * two, the counts players come in with. A backing joining a playing click is never counted in, whatever this says, since
 * the click already counted.
 */
object BackingCountIn {
    const val DEFAULT_BARS = 1
    val BARS = 0..2
}
