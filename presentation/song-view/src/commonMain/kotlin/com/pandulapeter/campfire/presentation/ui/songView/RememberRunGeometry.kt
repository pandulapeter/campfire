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
import com.pandulapeter.campfire.presentation.ui.drawing.PiecePlaces
import com.pandulapeter.campfire.presentation.ui.drawing.RunGeometry
import com.pandulapeter.campfire.presentation.ui.drawing.RunLayout
import com.pandulapeter.campfire.presentation.ui.notation.SongNotations
import com.pandulapeter.campfire.presentation.ui.notation.asRunSystem
import com.pandulapeter.campfire.presentation.ui.notation.notationRunLayout
import com.pandulapeter.campfire.presentation.ui.songLayout.FoldableKind
import com.pandulapeter.campfire.presentation.ui.songLayout.gridRunLayout
import com.pandulapeter.campfire.presentation.ui.songLayout.monospaceText
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem
import kotlin.math.ceil

/**
 * Where the strokes drawn on the run of [item] are, laid out as its slots are drawn, at the end of the line in a right-to-left
 * song ([isAtEnd]). A tune is drawn on only once [notations] has it engraved: until then, and where it cannot be, its
 * strokes have no notes to be on.
 */
@Composable
internal fun rememberRunGeometry(
    item: SectionItem.RunSlot,
    isAtEnd: Boolean,
    styles: RunStyles,
    textMeasurements: SongTextMeasurements,
    notations: SongNotations,
    notation: ChordNotation,
): RunGeometry {
    val density = LocalDensity.current
    val engraved = if (item.kind == FoldableKind.VERBATIM) notations.of(item.tune) else null
    return remember(item.run, item.pieces, isAtEnd, styles, textMeasurements, notation, density, engraved?.systems, engraved?.unitSize) {
        RunGeometry(pieces = item.pieces, fontSize = with(density) { styles.text.fontSize.toPx() }, slotCount = item.slotCount) { width ->
            val pieces = item.pieces.map { it.lines }
            when {
                item.tune != null -> if (engraved == null) unplaced(item) else {
                    val scale = scaleAt(width, engraved.systems.pageWidth(), engraved.unitSize)
                    val left = runShiftAtLineEnd(isAtEnd, width.toFloat(), engraved.systems.pageWidth() * scale)
                    notationRunLayout(item.tune.text, engraved.systems.map { it.asRunSystem }, scale, left)
                }
                item.kind == FoldableKind.GRID -> textMeasurements.gridLayout(item.run, styles).let { grid ->
                    val lines = grid.lines.indices.map { grid.placeLine(it, width.toFloat()) }
                    val left = runShiftAtLineEnd(isAtEnd, width.toFloat(), ceil(grid.widthAt(width.toFloat())))
                    gridRunLayout(lines, pieces, blockHeights = lines.map { it.height }, boxHeight = grid.metrics.boxHeight, left = left)
                }
                else -> {
                    val lines = item.run.map { it.monospaceText.orEmpty() }
                    val tab = textMeasurements.tabRows(lines, styles, notation, isPreformatted = item.kind == FoldableKind.VERBATIM)
                    val rows = tab.at(width).let { all ->
                        all.mapIndexed { index, row -> TabRunRow(row.source, row.lines.map { it.height.toFloat() }, gap = if (index < all.lastIndex) tab.rowGap.toFloat() else 0f) }
                    }
                    val left = runShiftAtLineEnd(isAtEnd, width.toFloat(), if (isAtEnd) tab.extentAt(width) else 0f)
                    tabRunLayout(lines, pieces, rows, blockHeights = rows.map { it.heights.sum() + it.gap }, columnWidth = tab.columnWidth, left = left)
                }
            }
        }
    }
}

private fun unplaced(item: SectionItem.RunSlot) = RunLayout(blockHeights = List(item.slotCount) { 0f }, rows = emptyList(), pieces = item.pieces.map { PiecePlaces() })
