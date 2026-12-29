/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.style

/**
 * The Backing screen's draft as it is kept on the device: its ChordPro [text], where its style came from, if known, and
 * what else of it the text has no word for.
 *
 * @param styleOrigins Where each style a section plays other than the song's came from, by the name the text names it.
 * @param trackVolumes How loud each track of a style plays (0 to 1), by the style's name and in the order of its tracks,
 *   for the styles with one turned down; a track past the end of its list plays in full.
 * @param takenChart The chart as it was last taken from a song or a progression, which tells whether it was changed since,
 *   or null where none was.
 */
data class StoredBackingDraft(
    val text: String,
    val origin: StyleOrigin?,
    val styleOrigins: Map<String, StyleOrigin> = emptyMap(),
    val trackVolumes: Map<String, List<Float>> = emptyMap(),
    val takenChart: String? = null,
)
