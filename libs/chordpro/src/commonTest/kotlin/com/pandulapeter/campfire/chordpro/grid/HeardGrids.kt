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

import com.pandulapeter.campfire.chordpro.ChordProParser

/**
 * What every grid of [text] plays, bar by bar: its chords, its cells, and its strokes, where a bar is written left out,
 * so that two writings of the same grid broken into lines otherwise compare equal.
 */
internal fun heardGridsOf(text: String) = ChordProGrids.gridsOf(ChordProParser.parse(text)).map { grid ->
    grid.environment to grid.bars.map { bar -> Triple(bar.chords, bar.cells, bar.strokes) }
}
