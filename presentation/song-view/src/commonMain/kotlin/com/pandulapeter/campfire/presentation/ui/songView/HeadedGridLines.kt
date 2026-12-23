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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.drawing.RunGeometry
import com.pandulapeter.campfire.presentation.ui.drawing.runMarks
import com.pandulapeter.campfire.presentation.ui.songLayout.FoldableKind
import com.pandulapeter.campfire.presentation.ui.songLayout.GridBarLayout

/**
 * The [shownSlots] of a run of grid lines, which strokes are drawn on where [geometry] says. In a section whose grids are
 * headed by rows of their own ([headedGrids]), each grid's first line is under its row, its name ([names], by environment) filling with its bars as they are heard ([sectionProgress]),
 * then its play chip ([GridBackingControls]). The rows fold with the section, having no fold of their own;
 * each is drawn with its grid's first line, so a section cut there takes it along. Laid out left to right as the music
 * is, the rows in the song's direction ([isAtEnd] for a right-to-left song, whose lines move to its end by the run's
 * [extentAt] their width).
 */
@Composable
internal fun HeadedGridLines(
    modifier: Modifier = Modifier,
    run: List<ChordProLine>,
    layout: GridBarLayout,
    shownSlots: IntRange,
    names: Map<Int, String>,
    geometry: RunGeometry,
    isAtEnd: Boolean,
    extentAt: (lineWidth: Int) -> Float,
    styles: RunStyles,
    textMeasurements: SongTextMeasurements,
    headerStyle: TextStyle,
    chevronSize: Dp,
) = Column(modifier = modifier) {
    val firstGrid = names.keys.firstOrNull()
    shownSlots.forEach { slot ->
        if (slot >= layout.lines.size) return@forEach
        val line = run[slot] as? ChordProLine.Grid
        val environment = line?.environment
        val name = environment?.let(names::get)
        if (name != null && (run.getOrNull(slot - 1) as? ChordProLine.Grid)?.environment != environment) {
            CompositionLocalProvider(LocalLayoutDirection provides if (isAtEnd) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                GridHeadingRow(
                    modifier = Modifier.padding(top = if (environment == firstGrid) 0.dp else GRID_HEADING_GAP),
                    environment = environment,
                    name = name,
                    style = headerStyle,
                    chevronSize = chevronSize,
                )
            }
        }
        Box(modifier = Modifier.fillMaxWidth().runMarks(geometry, slot, isAtEnd).atLineEnd(isAtEnd, extentAt)) {
            SongGridLine(layout = layout, lineIndex = slot, styles = styles, textMeasurements = textMeasurements, heardAs = line)
        }
    }
}

@Composable
private fun GridHeadingRow(
    modifier: Modifier = Modifier,
    environment: Int,
    name: String,
    style: TextStyle,
    chevronSize: Dp,
) {
    val place = BackingPlace.Grids(listOf(environment))
    HeadingWithPartPicker(
        modifier = modifier,
        picker = null,
        style = style,
        headingOverhang = FOLD_TOGGLE_HORIZONTAL_PADDING,
        backingPlace = place,
    ) {
        FoldToggleRow(kind = FoldableKind.GRID, label = name, toggle = null, style = style, chevronSize = chevronSize, backingPlace = place)
    }
}

/** Above every grid's row but the section's first, which the section's heading already stands above. */
private val GRID_HEADING_GAP = 8.dp
