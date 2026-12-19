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

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import kotlin.math.ceil

/**
 * The [shownSlots] of a run of grid lines, drawn as bars, as one block moved to the end of the line in a right-to-left song
 * ([isAtEnd]); each grid under a row of its own where the section heads its grids so ([gridNames], [HeadedGridLines]).
 */
@Composable
internal fun SongGridRun(
    modifier: Modifier = Modifier,
    run: List<ChordProLine>,
    shownSlots: IntRange,
    gridNames: Map<Int, String>?,
    isAtEnd: Boolean,
    styles: RunStyles,
    textMeasurements: SongTextMeasurements,
    headerStyle: TextStyle,
    chevronSize: Dp,
) {
    val gridLayout = remember(run, styles, textMeasurements) { textMeasurements.gridLayout(run, styles) }
    val extentAt = remember(gridLayout) { { lineWidth: Int -> ceil(gridLayout.widthAt(lineWidth.toFloat())) } }
    if (gridNames != null) HeadedGridLines(
        modifier = modifier,
        run = run,
        layout = gridLayout,
        shownSlots = shownSlots,
        names = gridNames,
        isAtEnd = isAtEnd,
        extentAt = extentAt,
        styles = styles,
        textMeasurements = textMeasurements,
        headerStyle = headerStyle,
        chevronSize = chevronSize,
    ) else Column(modifier = modifier.atLineEnd(isAtEnd, extentAt)) {
        shownSlots.forEach { slot ->
            if (slot < gridLayout.lines.size) {
                SongGridLine(
                    layout = gridLayout,
                    lineIndex = slot,
                    styles = styles,
                    textMeasurements = textMeasurements,
                    heardAs = run[slot] as? ChordProLine.Grid,
                )
            }
        }
    }
}
