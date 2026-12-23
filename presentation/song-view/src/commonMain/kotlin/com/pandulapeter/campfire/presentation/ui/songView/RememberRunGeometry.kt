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
import com.pandulapeter.campfire.presentation.ui.drawing.RunGeometry
import com.pandulapeter.campfire.presentation.ui.drawing.RunPiece
import com.pandulapeter.campfire.presentation.ui.drawing.RunRows
import com.pandulapeter.campfire.presentation.ui.notation.SongNotations
import com.pandulapeter.campfire.presentation.ui.songLayout.FoldableKind
import com.pandulapeter.campfire.presentation.ui.songLayout.monospaceText
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem

/** Where the strokes drawn on the run of [item] are, laid out as its slots are drawn: engraved once [notations] has its tune. */
@Composable
internal fun rememberRunGeometry(
    item: SectionItem.RunSlot,
    styles: RunStyles,
    textMeasurements: SongTextMeasurements,
    notations: SongNotations,
    notation: ChordNotation,
): RunGeometry {
    val density = LocalDensity.current
    val engraved = if (item.kind == FoldableKind.VERBATIM) notations.of(item.tune) else null
    return remember(item.run, item.pieces, styles, textMeasurements, notation, density, engraved?.systems, engraved?.unitSize) {
        RunGeometry(
            pieces = item.pieces,
            fontSize = with(density) { styles.text.fontSize.toPx() },
            slotCount = item.slotCount,
            whole = RunPiece.Place(item.run, item.kind, item.tune),
            // Only a tab or a grid is in more runs than one, so what is engraved is always this one.
            rowsOf = { place, width -> engraved?.systems?.heightsAt(width, engraved.unitSize)?.let(::RunRows) ?: textMeasurements.runRows(place, width, styles, notation) },
        )
    }
}

private fun SongTextMeasurements.runRows(place: RunPiece.Place, width: Int, styles: RunStyles, notation: ChordNotation): RunRows = when (place.kind) {
    FoldableKind.GRID -> gridLayout(place.run, styles).let { grid -> RunRows(grid.lines.indices.map { grid.placeLine(it, width.toFloat()).height }, grid.lines.indices.toList()) }
    FoldableKind.TAB, FoldableKind.VERBATIM -> tabRows(place.run.map { it.monospaceText.orEmpty() }, styles, notation, isPreformatted = place.kind == FoldableKind.VERBATIM).let { tab ->
        val rows = tab.at(width)
        RunRows(
            heights = rows.mapIndexed { index, row -> row.lines.sumOf { it.height }.toFloat() + if (index < rows.lastIndex) tab.rowGap else 0 },
            lines = rows.map { it.source.firstOrNull()?.line ?: 0 },
        )
    }
}
