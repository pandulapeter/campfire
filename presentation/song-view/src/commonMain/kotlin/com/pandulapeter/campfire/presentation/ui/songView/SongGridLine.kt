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

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.songLayout.GridBarLayout
import com.pandulapeter.campfire.presentation.ui.songLayout.GridLinePlacement
import com.pandulapeter.campfire.presentation.ui.theme.LocalSecondAccentColor
import kotlin.math.ceil

/**
 * One `{start_of_grid}` line drawn as a row of bars ([drawGridLine]), placed by the run's [layout] at the width it is
 * given: its bars stand in the run's columns, and a line too wide for the width breaks after the same bar as every other
 * line of the run. Measured without a bound (how a section's widest line is found), it is one row as wide as its bars.
 *
 * The bar the song's backing plays is lit and filled as it is heard ([heardAs], the line as written, names it;
 * [GridBarProgress]), each bar dimmed once the light has left it ([playedGridBarsOf]), and the line once played
 * ([LocalSectionPlays]).
 *
 * Where a width places the line is only known once it is measured, so the placement is kept from the measurement for the
 * drawing that follows it; it is not state, since a new placement always comes with a new measurement.
 */
@Composable
internal fun SongGridLine(
    layout: GridBarLayout,
    lineIndex: Int,
    styles: RunStyles,
    textMeasurements: SongTextMeasurements,
    heardAs: ChordProLine.Grid?,
) {
    val secondAccent = LocalSecondAccentColor.current
    val scheme = MaterialTheme.colorScheme
    val colors = remember(scheme, secondAccent) {
        GridColors(
            box = scheme.outlineVariant,
            fill = scheme.surfaceContainerLow,
            divider = scheme.surfaceContainerHighest,
            chord = secondAccent,
            hold = secondAccent.copy(alpha = HOLD_ALPHA),
            sign = scheme.outline,
            text = scheme.onSurfaceVariant,
            lit = scheme.secondaryContainer,
        )
    }
    val texts = remember(styles, textMeasurements) {
        val voltaStyle = styles.text.copy(fontSize = styles.text.fontSize * VOLTA_TEXT_SCALE)
        GridTextLayouts(
            chord = { textMeasurements.gridText(it, styles.chord) },
            text = { textMeasurements.gridText(it, styles.text) },
            volta = { textMeasurements.gridText(it, voltaStyle) },
        )
    }
    val change = LocalSongChange.current
    val words = rememberGridLineWords()
    val description = remember(layout, lineIndex, words) { gridLineDescription(layout.lines[lineIndex], words) }
    val placement = remember(layout, lineIndex) { arrayOfNulls<GridLinePlacement>(1) }
    val progress = rememberGridBarProgress(environment = heardAs?.environment, line = heardAs?.line)
    val plays = LocalSectionPlays.current
    val dimming = remember(plays, heardAs) { heardAs?.let { plays?.gridLineDimming(GridLineKey(it.environment, it.line)) } }
    Layout(
        modifier = (dimming?.let { Modifier.dimmedBy(it) } ?: Modifier)
            .semantics { contentDescription = description }
            .drawBehind {
                placement[0]?.let { placed ->
                    val played = progress?.let { playedGridBarsOf(placed, layout.metrics, it.light, dimming) }.orEmpty()
                    // A box's outline is drawn half outside it, so the layer is larger than the line on every side.
                    drawDimmingPlayed(bounds = Rect(-size.width, -size.height, 2 * size.width, 2 * size.height), played = played) {
                        drawGridLine(
                            placement = placed,
                            metrics = layout.metrics,
                            texts = texts,
                            colors = colors,
                            litAlphaOf = { bar -> progress?.light?.alphaOf(bar) ?: 0f },
                            litFillOf = { bar -> progress?.fillOf(bar) ?: 1f },
                            hasChordBackgrounds = styles.hasChordBackgrounds,
                            chordAlphaOf = change::chordBackgroundsAlpha,
                        )
                    }
                }
            },
        content = {},
    ) { _, constraints ->
        val placed = layout.placeLine(lineIndex, if (constraints.hasBoundedWidth) constraints.maxWidth.toFloat() else Float.POSITIVE_INFINITY)
        placement[0] = placed
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else ceil(placed.width).toInt()
        layout(width.coerceAtLeast(constraints.minWidth), ceil(placed.height).toInt().coerceAtLeast(constraints.minHeight)) {}
    }
}

private const val HOLD_ALPHA = 0.35f
/** How large a volta's number is drawn against the grid's text, on the page and in the PDF alike. */
internal const val VOLTA_TEXT_SCALE = 0.6f
