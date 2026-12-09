/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

/**
 * The tempo and the time signature one grid of a text plays in ([ChordProSectionTimings.timingsOf]), both as the file
 * writes them.
 *
 * @param tempo The `{tempo}` in force at the grid's first line, null where the song names none.
 * @param time The `{time}` in force there, null where the song names none.
 * @param hasOwnTempo Whether a `{tempo}` line stands directly before its start line, which goes wherever the section goes.
 * @param hasOwnTime Whether a `{time}` line stands there.
 * @param isOpening Whether the grid opens the song's body: a line before it would be the header's, so its tempo and time
 *   signature are the song's own, and it has none of its own.
 */
public data class GridSectionTiming(
    val tempo: String?,
    val time: String?,
    val hasOwnTempo: Boolean,
    val hasOwnTime: Boolean,
    val isOpening: Boolean,
)
