/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.presentation.ui.chart.ChordLane
import com.pandulapeter.campfire.presentation.ui.chart.SongPart
import com.pandulapeter.campfire.presentation.ui.chart.sungBackingOf
import com.pandulapeter.campfire.presentation.ui.songView.GridLineKey
import com.pandulapeter.campfire.presentation.ui.songView.SongPlayOrder
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine

/**
 * Where the Visual pane draws the lines the backing plays, each part named by its block ([visualPlayedPlacesOf]), by which
 * it dims what was played in the order song details dims it ([SongPlayOrder]): [tabs] and [tunes] by their environments,
 * the part first drawing each.
 */
@Immutable
internal data class VisualPlayedPlaces(
    val gridLines: Map<GridLineKey, Int>,
    val sungLines: Map<SungLine, List<Int>>,
    val tabs: Map<Int, Int>,
    val tunes: Map<Int, Int>,
)

/**
 * The [VisualPlayedPlaces] of the Visual pane's [parts]: a block of grids holds the lines of its grids' bars on [lane], a
 * lyric section sung over a grid, a tab, or an ABC tune (found among [tuneNames]) its lines as the backing names them
 * (`sungLineIndicesOf`), a recall drawing none, and a part drawing a tab or a tune ([drawnContents]) that run.
 */
internal fun visualPlayedPlacesOf(
    parts: List<SongPart>,
    lane: ChordLane,
    song: ChordProSong,
    tuneNames: Map<Int, String>,
    drawnContents: VisualDrawnContents?,
): VisualPlayedPlaces {
    val gridLines = mutableMapOf<GridLineKey, Int>()
    val sungLines = mutableMapOf<SungLine, MutableList<Int>>()
    parts.forEach { part ->
        when (part) {
            is SongPart.Grids -> part.sections.mapNotNull(lane.sections::getOrNull).forEach { section ->
                section.bars.forEach { bar ->
                    val key = GridLineKey(section.environment, bar.line)
                    if (key !in gridLines) gridLines[key] = part.block
                }
            }
            is SongPart.Lyrics -> {
                val backing = part.lyric?.let { sungBackingOf(it, lane, tuneNames) }
                val ordinal = backing?.ordinal ?: return@forEach
                sungLineIndicesOf(part.songBlock, song).filterNotNull().distinct().forEach { line ->
                    sungLines.getOrPut(SungLine(ordinal, line)) { mutableListOf() } += part.block
                }
            }
        }
    }
    val tabs = mutableMapOf<Int, Int>()
    val tunes = mutableMapOf<Int, Int>()
    drawnContents?.forEachDrawnRun(parts) { block, tab, tune ->
        tab?.let { if (it !in tabs) tabs[it] = block }
        tune?.environment?.let { if (it !in tunes) tunes[it] = block }
    }
    return VisualPlayedPlaces(gridLines = gridLines, sungLines = sungLines, tabs = tabs, tunes = tunes)
}
