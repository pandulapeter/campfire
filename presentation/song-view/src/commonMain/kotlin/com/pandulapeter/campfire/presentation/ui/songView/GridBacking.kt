/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayState
import com.pandulapeter.campfire.presentation.ui.backing.SongGridGroove
import com.pandulapeter.campfire.presentation.ui.backing.SongHeardBar

/**
 * A song's backing as its grids show it on song details: each grid's head plays and stops the song's backing and names
 * the groove it plays, and the bar heard is lit. Song details provides one ([LocalGridBacking]) for a song with a grid
 * that has a chord; the editor's preview and the PDF have none.
 *
 * [playState] and [litBar] read state, and are read only where they are drawn (the play mark, a grid line's drawing),
 * so a beat or a bar heard recomposes nothing else.
 *
 * @param grooveOf The groove the grid of an environment plays, or null for a grid that has no bar.
 * @param onGrooveSelected Opens the groove picker of a grid's section; null where the file is not to be written (read only
 *   mode), which takes the groove chips away.
 */
@Stable
class GridBacking(
    val playState: () -> BackingPlayState,
    val litBar: () -> SongHeardBar?,
    val grooveOf: (environment: Int) -> SongGridGroove?,
    val onPlayStop: () -> Unit,
    val onGrooveSelected: ((environment: Int) -> Unit)?,
)

/** The backing of the song drawn, see [GridBacking]. */
val LocalGridBacking = compositionLocalOf<GridBacking?> { null }

/**
 * The grid environment these lines start in, where the song drawn has a backing that plays it ([LocalGridBacking]);
 * null for lines of no grid, and wherever no backing is drawn.
 */
@Composable
internal fun List<ChordProLine>.backedGridEnvironment(): Int? {
    val environment = firstNotNullOfOrNull { (it as? ChordProLine.Grid)?.environment } ?: return null
    return environment.takeIf { LocalGridBacking.current?.grooveOf(it) != null }
}
