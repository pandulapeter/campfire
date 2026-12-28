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
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.notation.AbcTune
import com.pandulapeter.campfire.presentation.ui.songLayout.FoldableKind
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine

/** A grid line as the backing names it (`SongHeardBar`): its grid environment and its line there. */
data class GridLineKey(val environment: Int, val line: Int)

/** Where a grid line is drawn: the index of the section among those laid out, and its item there (a run's slot). */
data class GridLinePlace(val section: Int, val item: Int)

/**
 * Where each grid line of [sections] is drawn, a grid run's slot being its line of that index. A line drawn twice (a
 * chorus recalled) is named by its first place, the one the song's backing plays: a recall is not heard again.
 */
internal fun gridLinePlacesOf(sections: List<RenderSection>): Map<GridLineKey, GridLinePlace> {
    val places = mutableMapOf<GridLineKey, GridLinePlace>()
    sections.forEachIndexed { section, rendered ->
        if (rendered !is RenderSection.Lines) return@forEachIndexed
        rendered.sectionItems.forEachIndexed { item, sectionItem ->
            val slot = sectionItem as? SectionItem.RunSlot
            if (slot == null || slot.kind != FoldableKind.GRID) return@forEachIndexed
            val line = slot.run.filterIsInstance<ChordProLine.Grid>().getOrNull(slot.slot) ?: return@forEachIndexed
            val key = GridLineKey(line.environment, line.line)
            if (key !in places) places[key] = GridLinePlace(section, item)
        }
    }
    return places
}

/**
 * Where each line of a lyric section sung over a grid ([SungLine]) of [sections] is drawn, every place in the order they
 * are drawn: a recalled chorus draws its lines again, and is heard again ([SongRows.pieceOfSungLine]).
 */
internal fun sungLinePlacesOf(sections: List<RenderSection>): Map<SungLine, List<GridLinePlace>> {
    val places = mutableMapOf<SungLine, MutableList<GridLinePlace>>()
    sections.forEachIndexed { section, rendered ->
        if (rendered !is RenderSection.Lines) return@forEachIndexed
        rendered.sectionItems.forEachIndexed { item, sectionItem ->
            val sung = (sectionItem as? SectionItem.Line)?.sung ?: return@forEachIndexed
            places.getOrPut(sung) { mutableListOf() } += GridLinePlace(section, item)
        }
    }
    return places
}

/**
 * [onRowsPlaced] handed the rows with the [sections] laid out in them and where their grid lines, lines sung over a grid,
 * tab systems, and tunes' staff systems are drawn ([SongRows.sections], [SongRows.gridLines], [SongRows.sungLines],
 * [SongRows.tabSystems], [SongRows.tunes], the last by the notes each of their systems writes, [systemNotes]), worked
 * out once per sections and rendering, and with how its tabs are drawn ([SongRows.tabLayout]).
 */
@Composable
internal fun rememberRowsWithSections(
    sections: List<RenderSection>,
    systemNotes: Map<AbcTune, List<Set<Int>>>,
    tabDrawing: TabDrawing,
    onRowsPlaced: ((SongRows) -> Unit)?,
): (SongRows) -> Unit {
    val gridLines = remember(sections) { gridLinePlacesOf(sections) }
    val sungLines = remember(sections) { sungLinePlacesOf(sections) }
    val tabSystems = remember(sections) { tabRunPlacesOf(sections).systems }
    val tunes = remember(sections, systemNotes) { tunePlacesOf(sections, systemNotes) }
    return { rows -> onRowsPlaced?.invoke(rows.copy(gridLines = gridLines, sungLines = sungLines, tabSystems = tabSystems, tunes = tunes, tabLayout = rows.tabLayout.drawnAs(tabDrawing), sections = sections)) }
}
