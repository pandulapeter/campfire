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
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.backing.BackingPlayState
import com.pandulapeter.campfire.presentation.ui.backing.SongGridGroove
import com.pandulapeter.campfire.presentation.ui.backing.SongHeardBar
import com.pandulapeter.campfire.presentation.ui.songLayout.FoldableKind
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem

/**
 * A song's backing as its grids show it on song details: each grid's head plays the song's backing from there (or stops
 * it where that section is the one heard) and names the groove it plays, and the bar heard is lit. Song details provides one ([LocalGridBacking]) for a song with a grid
 * that has a chord; the editor's preview and the PDF have none.
 *
 * [playStateOf] and [litBar] read state, and are read only where they are drawn (the play mark, a grid line's drawing),
 * so a beat or a bar heard recomposes nothing else.
 *
 * @param playStateOf What the play chip of a heading standing for the grids it is handed shows (`songSectionPlayStateOf`).
 * @param grooveOf The groove the grid of an environment plays, or null for a grid that has no bar.
 * @param onPlayStop Plays the song from the first bar of the grids it is handed, or stops it where their chip shows stop.
 * @param onGrooveSelected Opens the groove picker of the grids a heading stands for (one grid, or every lone row of a
 *   section, [headedGridEnvironments]), the pick written to each; null where the file is not to be written (read only
 *   mode), which takes the groove chips away.
 */
@Stable
class GridBacking(
    val playStateOf: (environments: List<Int>) -> BackingPlayState,
    val litBar: () -> SongHeardBar?,
    val grooveOf: (environment: Int) -> SongGridGroove?,
    val onPlayStop: (environments: List<Int>) -> Unit,
    val onGrooveSelected: ((environments: List<Int>) -> Unit)?,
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

/**
 * The grids a section's heading plays and picks the groove of, where the song drawn has a backing that plays them: the
 * section's own grid where it is nothing but one, else every lone unnamed row among its lyrics ([SectionItem.RunSlot.isFoldable]
 * false), which has no heading of its own and would otherwise have no play button. The heading is the section's, so a
 * verse written as a grid row over each of its lines plays and grooves as one verse. A run of a grid with a heading of
 * its own is not the section's: its heading plays it.
 */
@Composable
internal fun RenderSection.Lines.headedGridEnvironments(): List<Int> {
    val backing = LocalGridBacking.current ?: return emptyList()
    return remember(this, backing) {
        val environments = when (wholeFoldableKind) {
            FoldableKind.GRID -> listOfNotNull(lines.firstNotNullOfOrNull { (it as? ChordProLine.Grid)?.environment })
            null -> sectionItems.asSequence()
                .filterIsInstance<SectionItem.RunSlot>()
                .filter { it.kind == FoldableKind.GRID && !it.isFoldable }
                .mapNotNull { slot -> slot.run.firstNotNullOfOrNull { (it as? ChordProLine.Grid)?.environment } }
                .distinct()
                .toList()
            else -> emptyList()
        }
        environments.filter { backing.grooveOf(it) != null }
    }
}
