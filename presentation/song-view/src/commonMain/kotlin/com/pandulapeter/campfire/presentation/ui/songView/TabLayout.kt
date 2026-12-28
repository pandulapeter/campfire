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
import androidx.compose.ui.platform.LocalDensity
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.presentation.ui.songLayout.monospaceText
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem

/**
 * What a layout knows of which lines of a tab each slot of its run draws: a system wider than its column is cut into rows,
 * which the slots are given in order. Nothing is worked out until it is asked for ([SongRows.tabLinesAt]), and then once a
 * run, since laying a song out makes one of these on every frame of a moving dock or window, and only the audience screen
 * asks. On the main thread only, as the lines are measured (see `NotationPainting.newPainter`).
 *
 * Any two are equal, so that a page laid out where it was is not taken for a new layout because its columns are a pixel
 * wider: the rows of a tab only change along with the heights of its pieces, which [SongRows] compares.
 *
 * @param pieceWidths How wide each of the [SongRows.pieces] is, its padding included.
 */
class TabLayout internal constructor(internal val pieceWidths: IntArray = IntArray(0), private val drawing: TabDrawing? = null) {

    private val linesOfRuns = mutableMapOf<GridLinePlace, List<Set<Int>>>()

    internal fun drawnAs(drawing: TabDrawing) = TabLayout(pieceWidths, drawing)

    /** See [SongRows.tabLinesAt]. */
    internal fun linesAt(place: GridLinePlace, rows: SongRows): List<Set<Int>> = linesOfRuns.getOrPut(place) {
        val slot = (rows.sections.getOrNull(place.section) as? RenderSection.Lines)?.sectionItems?.getOrNull(place.item) as? SectionItem.RunSlot
        if (drawing == null || slot == null) return@getOrPut emptyList()
        val widths = mutableMapOf<Int, Int>()
        rows.pieces.forEachIndexed { index, piece ->
            if (piece.section == place.section) piece.items.forEach { widths[it] = pieceWidths[index] - drawing.padding }
        }
        val tabRows = drawing.rowsOf(slot.run.map { it.monospaceText.orEmpty() })
        List(slot.slotCount) { index ->
            val width = widths[place.item + index] ?: return@List emptySet()
            tabRows.ofSlot(index, isLastSlot = index == slot.slotCount - 1, width).flatMapTo(mutableSetOf()) { row -> row.source.map { it.line } }
        }
    }

    override fun equals(other: Any?) = other is TabLayout

    override fun hashCode() = 0
}

/** How a page draws the lines of a tab's run ([rowsOf]), and what stands on both sides of them in their piece, together. */
internal class TabDrawing(val padding: Int, val rowsOf: (lines: List<String>) -> TabRows)

/**
 * The [TabDrawing] of a page set in [styles] with its chords named in [notation]. Its rows are not the ones the page draws,
 * which are kept for a few runs only ([SongTextMeasurements.tabRows]) and are not to be pushed out by a reading.
 */
@Composable
internal fun rememberTabDrawing(styles: RunStyles, textMeasurements: SongTextMeasurements, notation: ChordNotation): TabDrawing {
    val padding = with(LocalDensity.current) { CARD_PADDING.roundToPx() * 2 }
    return remember(styles, textMeasurements, notation, padding) {
        TabDrawing(padding) { lines -> TabRows(lines, styles, textMeasurements.textMeasurer, notation, isPreformatted = false) }
    }
}
