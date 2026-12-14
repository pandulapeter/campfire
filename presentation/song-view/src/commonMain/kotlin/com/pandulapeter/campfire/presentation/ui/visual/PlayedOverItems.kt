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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.presentation.ui.chart.ChordLane
import com.pandulapeter.campfire.presentation.ui.chart.PartJump
import com.pandulapeter.campfire.presentation.ui.chart.SongChartParts
import com.pandulapeter.campfire.presentation.ui.chart.SongPart
import com.pandulapeter.campfire.presentation.ui.chart.sungBackingOf
import com.pandulapeter.campfire.presentation.ui.chart.sungPartTitleOf

/**
 * Which part of the Visual pane holds the tab or ABC tune each lyric part is played over ([itemOf], by the lyric part's
 * block), and the lyric sections heard over each such part ([heardUnder], by the item's block, in the song's order), so
 * that the two link to each other as a grid and its parts do.
 */
@Immutable
internal class PlayedOverItems(
    val itemOf: Map<Int, Int> = emptyMap(),
    val heardUnder: Map<Int, List<Int>> = emptyMap(),
)

/**
 * The [PlayedOverItems] of [parts] on [lane], the tabs found by their environment and the tunes by the name a directive
 * finds them by (trimmed, in any case, as `sungBackingOf` compares them), each drawn as [drawnContents] says.
 */
internal fun playedOverItemsOf(parts: SongChartParts, lane: ChordLane, drawnContents: VisualDrawnContents): PlayedOverItems {
    val tabs = mutableMapOf<Int, Int>()
    val tunes = mutableMapOf<String, Int>()
    parts.parts.forEach { part ->
        part.songBlock.contents.filterIsInstance<SongBlockContent.Other>().forEach { content ->
            drawnContents.tabEnvironmentOf(content)?.let { if (it !in tabs) tabs[it] = part.block }
            drawnContents.tuneOf(content)?.name?.trim()?.lowercase()?.let { if (it !in tunes) tunes[it] = part.block }
        }
    }
    val itemOf = mutableMapOf<Int, Int>()
    val heardUnder = mutableMapOf<Int, MutableList<Int>>()
    parts.parts.forEach { part ->
        val lyric = (part as? SongPart.Lyrics)?.lyric?.takeIf { part.songBlock.isLyricSection } ?: return@forEach
        val backing = sungBackingOf(lyric, lane, parts.tuneNames)
        val item = backing.tab?.let(tabs::get) ?: backing.tune?.let { parts.tuneNames[it]?.trim()?.lowercase() }?.let(tunes::get)
        if (item != null && item != part.block) {
            itemOf[part.block] = item
            heardUnder.getOrPut(item) { mutableListOf() }.let { if (lyric.section !in it) it += lyric.section }
        }
    }
    return PlayedOverItems(itemOf = itemOf, heardUnder = heardUnder)
}

/**
 * A lyric part's link to the part holding the tab or tune it is played over ([sungOver]), and an item's to the parts
 * heard over it, by their titles ([heardUnder], null where none is), as a [PlayedOverItems] names them.
 */
@Immutable
internal data class PlayedOverLinks(val sungOver: PartJump?, val heardUnder: List<Pair<String, PartJump?>>?)

/** The [PlayedOverItems] of [parts] on [lane] (null where the backing is not shown), as the drawn contents name them. */
@Composable
internal fun rememberPlayedOverItems(parts: SongChartParts, lane: ChordLane?): PlayedOverItems {
    val drawnContents = LocalVisualDrawnContents.current
    return remember(parts, lane, drawnContents) {
        if (lane != null && drawnContents != null) playedOverItemsOf(parts, lane, drawnContents) else PlayedOverItems()
    }
}

/** The [PlayedOverLinks] of the part at [block] among [parts]. */
@Composable
internal fun playedOverLinksOf(items: PlayedOverItems, parts: SongChartParts, block: Int) = PlayedOverLinks(
    sungOver = items.itemOf[block]?.let(PartJump::Lyrics),
    heardUnder = items.heardUnder[block]?.map { sungPartTitleOf(parts, it) to parts.blockOf(it)?.let(PartJump::Lyrics) },
)
