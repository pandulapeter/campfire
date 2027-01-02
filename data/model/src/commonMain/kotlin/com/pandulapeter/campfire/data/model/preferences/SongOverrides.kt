/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.preferences

/** Everything the preferences keep for one song of the library, null where they keep nothing: what a deletion takes and its Undo puts back. */
data class SongOverrides(
    val transposition: Int? = null,
    val tempo: Int? = null,
    val capo: Int? = null,
    val autoScrollSpeed: Int? = null,
    val beatLevels: Map<String, List<String>>? = null,
    val foldedSections: Set<String>? = null,
    val midiNumbers: Map<String, List<Int?>>? = null,
)
