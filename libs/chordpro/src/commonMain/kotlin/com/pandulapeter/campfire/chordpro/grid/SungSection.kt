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

import com.pandulapeter.campfire.chordpro.model.SectionType

/** A section of a song as it is sung ([ChordProChartFromChords.sungSectionsOf]): what it is, and the chords of its lines. */
public data class SungSection(
    /** Its kind: a recalled chorus's is the chorus. */
    val type: SectionType,
    /** The label the song gives it, or null where it gives none. */
    val label: String?,
    /** Whether it is a chorus recalled by `{chorus}`, sung again. */
    val isRecall: Boolean,
    /** The chords of each of its lines that have any, in order, as written. */
    val lines: List<List<String>>,
)
