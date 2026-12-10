/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.syntax

import com.pandulapeter.campfire.chordpro.model.ChordProSong

/**
 * A text read as written ([com.pandulapeter.campfire.chordpro.ChordProParser.readAsWritten]): its [song], its sections as
 * the file writes each once ([SectionGroup], empty where the parse recorded none), and the index of every
 * `{x_campfire_groove}` line that is the song's own rather than a section's ([SectionBuilder.readGroove]), and for each
 * `{chorus}` that repeats one the block index of the first section of the chorus it repeats
 * ([ChordProChorusRecalls.Recalled.recalledFrom]), both indexes of [song]'s blocks.
 */
internal data class SongReading(
    val song: ChordProSong,
    val groups: List<SectionGroup>,
    val songGrooveLines: List<Int>,
    val recalledFrom: Map<Int, Int>,
)
