/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.song

/**
 * The song this device was showing, for a start soon after to open again.
 *
 * @param path Its address as the web build writes it, which names the setlist it was read from too.
 * @param atEpochMillis When it was last known to be on screen.
 */
data class SongOnScreen(
    val path: String,
    val atEpochMillis: Long,
)
