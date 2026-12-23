/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.print

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabWrapper
import com.pandulapeter.campfire.presentation.ui.drawing.PiecePlaces
import com.pandulapeter.campfire.presentation.ui.drawing.RunLayout
import com.pandulapeter.campfire.presentation.ui.drawing.RunPiece
import com.pandulapeter.campfire.presentation.ui.notation.abcTune
import com.pandulapeter.campfire.presentation.ui.notation.asRunSystem
import com.pandulapeter.campfire.presentation.ui.notation.notationRunLayout
import com.pandulapeter.campfire.presentation.ui.songLayout.FoldableKind
import com.pandulapeter.campfire.presentation.ui.songLayout.gridRunLayout
import com.pandulapeter.campfire.presentation.ui.songLayout.monospaceText
import com.pandulapeter.campfire.presentation.ui.songView.TabRunRow
import com.pandulapeter.campfire.presentation.ui.songView.tabRunLayout

/**
 * Where what strokes hang from stands in the printed rows of a tab, a grid, or notation in a column [lineWidth] wide, its text
 * in lyrics of [fontSize], its preformatted lines in characters [characterWidth] wide.
 */
internal class PrintRunLayouts(
    private val tabEngraver: PrintTabEngraver,
    private val lineWidth: Float,
    private val fontSize: Float,
    private val characterWidth: Float,
    private val notation: ChordNotation,
    private val measure: (String, PrintStyle) -> Float,
) {

    /** The layout of [place], printed as [rows]. */
    fun of(place: RunPiece.Place, pieces: List<IntRange>, rows: List<Row>): RunLayout {
        val heights = rows.map { it.height }
        val engraved = rows.flatMap { it.notations }
        // Everything of a run is moved to the end of the line together, its lines as written among it, which start where it does.
        val left = rows.flatMap { it.parts }.filter { !it.isDrawn }.ifEmpty { rows.flatMap { it.parts } }.minOfOrNull { it.x } ?: 0f
        return when (place.kind) {
            FoldableKind.GRID -> printGridLayout(place.run.filterIsInstance<ChordProLine.Grid>(), fontSize, measure).let { grid ->
                gridRunLayout(grid.lines.indices.map { grid.placeLine(it, lineWidth) }, pieces, heights, grid.metrics.boxHeight, left)
            }
            FoldableKind.TAB, FoldableKind.VERBATIM -> {
                val lines = place.run.map { it.monospaceText.orEmpty() }
                val tune = place.run.abcTune()
                when {
                    tune != null && engraved.isEmpty() -> RunLayout(heights, rows = emptyList(), pieces = pieces.map { PiecePlaces() })
                    tune != null -> notationRunLayout(tune, engraved.map { it.drawing.systems[it.system].asRunSystem }, engraved.first().scale, engraved.first().x)
                    place.kind == FoldableKind.TAB && ChordProTabWrapper.isTablature(lines) ->
                        tabRunLayout(lines, pieces, tabEngraver.runRows(lines, lineWidth), heights, tabEngraver.columnWidth, left)
                    else -> {
                        val wrapped = ChordProTabWrapper.wrapPreformatted(lines, (lineWidth / characterWidth).toInt().coerceAtLeast(1), notation)
                        val lineHeight = heights.sum() / wrapped.sumOf { it.size }.coerceAtLeast(1)
                        tabRunLayout(lines, pieces, wrapped.map { row -> TabRunRow(row, row.map { lineHeight }) }, heights, characterWidth, left)
                    }
                }
            }
        }
    }
}
