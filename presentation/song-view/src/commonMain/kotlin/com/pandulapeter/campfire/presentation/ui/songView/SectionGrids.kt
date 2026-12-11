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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_grid_numbered
import com.pandulapeter.campfire.presentation.ui.songLayout.FoldableKind
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection

/**
 * A grid of a section of nothing but grids, the [number]-th of the section's (from 1), headed by a row of its own where
 * the section's backing plays several of them ([gridsHeadedOf]): its [environment], and the [label] its `{start_of_grid}`
 * gives it, which names its row; one with none is named by its place, "Intro 1".
 */
@Immutable
internal data class SectionGrid(val environment: Int, val label: String?, val number: Int)

/**
 * The grids of a section of [lines], each headed by a row of its own with its play and groove chips, or null where the
 * section's heading is enough: a section of anything but grids ([wholeKind]), whose runs are headed already where they
 * fold, and one of grids its backing plays ([isPlayed]) fewer than two of, which plays as one part from its heading.
 * Every grid of the section is headed once two are played, so that the rows name them all alike.
 */
internal fun gridsHeadedOf(lines: List<ChordProLine>, wholeKind: FoldableKind?, isPlayed: (environment: Int) -> Boolean): List<SectionGrid>? {
    if (wholeKind != FoldableKind.GRID) return null
    val grids = lines.filterIsInstance<ChordProLine.Grid>()
        .distinctBy { it.environment }
        .mapIndexed { index, grid -> SectionGrid(environment = grid.environment, label = grid.label?.takeIf { it.isNotBlank() }, number = index + 1) }
    return grids.takeIf { it.count { grid -> isPlayed(grid.environment) } >= 2 }
}

/** The grids of this section headed by rows of their own ([gridsHeadedOf]), where the song drawn has a backing. */
@Composable
internal fun RenderSection.Lines.headedGrids(): List<SectionGrid>? {
    val backing = LocalGridBacking.current ?: return null
    return remember(this, backing) {
        gridsHeadedOf(lines, wholeFoldableKind) { backing.grooveOf(BackingPlace.Grids(listOf(it))) != null }
    }
}

/**
 * The name of each of [grids] by its environment, in the section's order: its label, else the section's [sectionName]
 * numbered by its place ("Intro 1"), which reads apart from a label beside it as a part of the section it heads.
 */
@Composable
internal fun gridNamesOf(grids: List<SectionGrid>, sectionName: String): Map<Int, String> = grids.associate { grid ->
    grid.environment to (grid.label ?: textResource(Res.string.song_details_grid_numbered, sectionName, grid.number.toString()))
}
