/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails.dock

import com.pandulapeter.campfire.presentation.ui.components.drawnLineHeight
import com.pandulapeter.campfire.presentation.ui.components.nameStyle
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.localization.textResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.song_details_key_change
import com.pandulapeter.campfire.presentation.ui.chords.ChordCell
import com.pandulapeter.campfire.presentation.ui.chords.ChordDiagram
import com.pandulapeter.campfire.presentation.ui.chords.chordCellDescription
import com.pandulapeter.campfire.presentation.ui.chords.chordDiagramGeometryOf
import com.pandulapeter.campfire.presentation.ui.chords.emptyChordDiagramGeometryOf
import com.pandulapeter.campfire.presentation.ui.components.animatePlacement
import com.pandulapeter.campfire.presentation.ui.theme.LocalSecondAccentColor

/**
 * The song's chords as diagrams in the dock's row of their own, from the Chords section's data: every chord once, in
 * the order it is first played, each key's chords after a label naming it ("Key: A♭") where the song's chords are in
 * more than one, each under its name and, where degrees or letters gloss the names, a smaller line over them. The
 * diagrams take what [rowHeight] leaves the lines of text, at most the Chords section's size ([isSmall] sets the
 * smaller names), the keyboard's wider and lower; a chord drawn with another shape crossfades to it. A diagram opens the
 * chord's sheet ([onChordClicked], null where shapes are not picked here). Emits nothing for a song without a diagram
 * to draw, whose dock then has no diagram row ([DockRows.forSong]).
 *
 * The chords played on the screen the reader is headed for ([markedChords], `rememberChordsOnScreen`) are drawn as they
 * are and the rest faded back ([DIMMED_ALPHA]), so that the page's chords are found at a glance with no colour spent on
 * them and the others still read as playable, never as disabled. Nothing is faded while no chord is known to be on the
 * screen. [cells] come in the order the dock puts them ([dockCellOrder]: the screen's chords first once it has
 * settled), each gliding to its new place. In the side panel ([isInPanel]) a key's label heads its chords on a line of
 * its own, as wide as the panel ([DockPanelGrid]).
 */
@Composable
internal fun DockDiagramStrip(
    cells: List<ChordCell>,
    isSmall: Boolean,
    isInPanel: Boolean,
    rowHeight: Dp,
    markedChords: Set<String>,
    onChordClicked: ((chordName: String) -> Unit)?,
) {
    val typography = MaterialTheme.typography
    val chordNameStyle = if (isSmall) typography.labelMedium else typography.labelLarge
    val glossStyle = typography.labelSmall
    val hasGlosses = cells.any { (it.letterName ?: it.degree) != null }
    val density = LocalDensity.current
    val glossHeight = if (hasGlosses) with(density) { drawnLineHeight(glossStyle) } + CELL_LINE_GAP else 0.dp
    val diagramHeight = rowHeight - with(density) { drawnLineHeight(chordNameStyle) } - CELL_LINE_GAP - glossHeight
    // A reorder ([dockCellOrder]) carries every cell to its new place rather than dropping it there.
    val placement = Modifier.animatePlacement(MaterialTheme.motionScheme.defaultSpatialSpec())
    cells.forEachIndexed { index, cell ->
        val keyName = cell.keyName
        if (keyName != null && (index == 0 || cells[index - 1].keyName != keyName)) {
            key("key $keyName") {
                Text(
                    modifier = if (isInPanel) placement.layoutId(DOCK_PANEL_HEADER) else placement.keyLabelWidth(),
                    text = textResource(Res.string.song_details_key_change, keyName),
                    style = typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        key(cell.name) {
            DiagramCell(
                modifier = placement,
                cell = cell,
                isDimmed = markedChords.isNotEmpty() && cell.name !in markedChords,
                chordNameStyle = chordNameStyle,
                glossHeight = glossHeight,
                diagramSize = dockDiagramSize(isFretted = cell.tuning.instrument.isFretted, maxHeight = diagramHeight),
                onClick = onChordClicked?.let { { it(cell.name) } },
            )
        }
    }
}

/**
 * No wider than a chord's cell, so that a longer label of a key goes on to a second line, but never narrower than its
 * longest word: it is broken between its words alone, in every language and at every text size.
 */
private fun Modifier.keyLabelWidth() = layout { measurable, constraints ->
    val maxWidth = maxOf(KEY_LABEL_WIDTH.roundToPx(), measurable.minIntrinsicWidth(constraints.maxHeight)).coerceIn(constraints.minWidth, constraints.maxWidth)
    val placeable = measurable.measure(constraints.copy(maxWidth = maxWidth))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

/** One chord of [DockDiagramStrip], faded back where it [isDimmed] as not played on the screen, pressed to open its sheet. */
@Composable
private fun DiagramCell(
    modifier: Modifier = Modifier,
    cell: ChordCell,
    isDimmed: Boolean,
    chordNameStyle: TextStyle,
    glossHeight: Dp,
    diagramSize: DpSize,
    onClick: (() -> Unit)?,
) {
    val alpha by animateFloatAsState(if (isDimmed) DIMMED_ALPHA else 1f)
    Column(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .graphicsLayer { this.alpha = alpha }
            .then(
                if (onClick == null) {
                    Modifier
                } else {
                    Modifier.clickable(role = Role.Button) {
                        println("Dock: chord diagram")
                        onClick()
                    }
                },
            )
            .padding(horizontal = CELL_HORIZONTAL_PADDING),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(CELL_LINE_GAP),
    ) {
        DiagramCellContent(cell = cell, chordNameStyle = chordNameStyle, glossHeight = glossHeight, diagramSize = diagramSize)
    }
}

/** What [DiagramCell] draws: its gloss (or the room for one), its name, and its diagram, crossfading as its shape changes. */
@Composable
private fun DiagramCellContent(
    cell: ChordCell,
    chordNameStyle: TextStyle,
    glossHeight: Dp,
    diagramSize: DpSize,
) {
    val gloss = cell.letterName ?: cell.degree
    if (glossHeight > 0.dp) {
        Box(modifier = Modifier.height(glossHeight - CELL_LINE_GAP), contentAlignment = Alignment.Center) {
            if (gloss != null) {
                Text(
                    text = gloss,
                    style = nameStyle(gloss, MaterialTheme.typography.labelSmall),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
    Text(
        text = cell.name,
        style = nameStyle(cell.name, chordNameStyle),
        color = LocalSecondAccentColor.current,
        maxLines = 1,
    )
    val geometry = remember(cell) {
        cell.selection.shape?.let { chordDiagramGeometryOf(it, cell.tuning, cell.root, cell.capo) } ?: emptyChordDiagramGeometryOf(cell.tuning.instrument)
    }
    val description = chordCellDescription(cell)
    Crossfade(modifier = Modifier.size(diagramSize), targetState = geometry) { shownGeometry ->
        ChordDiagram(
            modifier = Modifier.fillMaxSize(),
            geometry = shownGeometry,
            description = description,
        )
    }
}

/**
 * How large a dock's diagram is drawn: at the Chords section's size where [maxHeight] allows it, else as tall as
 * [maxHeight] and as much narrower, the keyboard's wider than tall either way.
 */
internal fun dockDiagramSize(isFretted: Boolean, maxHeight: Dp): DpSize {
    val full = if (isFretted) DpSize(FRETTED_WIDTH, FRETTED_HEIGHT) else DpSize(KEYBOARD_WIDTH, KEYBOARD_HEIGHT)
    val height = maxHeight.coerceIn(MIN_DIAGRAM_HEIGHT, full.height)
    return DpSize(full.width * (height / full.height), height)
}

private val CELL_LINE_GAP = 2.dp
private val CELL_HORIZONTAL_PADDING = 4.dp

/**
 * How opaque a chord not played on the screen, and a scale chip of a group not on it, is drawn: faded back far enough for
 * the screen's to stand out, and clearly more than a disabled control's 38 %, so that it still reads as one to play.
 */
internal const val DIMMED_ALPHA = 0.6f
private val KEY_LABEL_WIDTH = 56.dp
private val MIN_DIAGRAM_HEIGHT = 24.dp
private val FRETTED_WIDTH = 56.dp
private val FRETTED_HEIGHT = 70.dp

/** How wide a diagram cell of a fretted instrument is at the Chords section's size, its padding included. */
internal val DOCK_DIAGRAM_CELL_WIDTH = FRETTED_WIDTH + CELL_HORIZONTAL_PADDING * 2
private val KEYBOARD_WIDTH = 76.dp
private val KEYBOARD_HEIGHT = 40.dp
