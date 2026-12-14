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

import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.presentation.ui.backing.SongHeardBar
import com.pandulapeter.campfire.presentation.ui.chart.ChordLane
import com.pandulapeter.campfire.presentation.ui.chart.SongPart
import com.pandulapeter.campfire.presentation.ui.chart.sungBackingOf
import com.pandulapeter.campfire.presentation.ui.songView.GridLineKey
import com.pandulapeter.campfire.presentation.ui.songView.SongPlayOrder
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine

/**
 * The order song details dims what the backing has played by ([SongPlayOrder]), for the Visual pane's [parts], each
 * named by its block: a block of grids holds the lines of its grids' bars on [lane], and a lyric section sung over a grid,
 * a tab, or an ABC tune (found among [tuneNames])
 * its lines as the backing names them (`sungLineIndicesOf`), a recall drawing none. Null where nothing is [heard].
 */
internal fun visualPlayOrderOf(
    parts: List<SongPart>,
    lane: ChordLane?,
    song: ChordProSong,
    heard: List<SongHeardBar>,
    tuneNames: Map<Int, String> = emptyMap(),
): SongPlayOrder? {
    if (lane == null || heard.isEmpty()) return null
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
    return SongPlayOrder(gridLineSections = gridLines, sungLineSections = sungLines, heard = heard)
}
