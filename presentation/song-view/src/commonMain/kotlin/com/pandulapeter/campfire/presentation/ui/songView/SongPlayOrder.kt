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

import com.pandulapeter.campfire.presentation.ui.backing.SongHeardBar
import com.pandulapeter.campfire.presentation.ui.backing.SungHeard
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SungLine

/**
 * Which lines of a page's sections (by their index: [gridLineSections] where each grid line is drawn, [sungLineSections]
 * where each line sung over a grid is) the song's backing has played, so the page can dim them: a line is played once
 * the loop is past its last bar ([heard], in the order the loop hears them), so a part played again later (a grid a
 * section repeats, a chorus recalled and sung again) is not played while it is still ahead. A grid line is heard only at
 * its first place (on song details [gridLinePlacesOf]; the song editor's Visual pane names its parts' own), and a line
 * sung over a grid at the place of its play ([sungLinePlacesOf], the n-th place its n-th play); what the backing plays
 * nowhere (plain lyrics, tabs, a recalled grid) is never played by itself, but a section of nothing else is skipped, and
 * so played with the section before it ([isSectionPlayed]).
 */
internal class SongPlayOrder(
    private val gridLineSections: Map<GridLineKey, Int>,
    private val sungLineSections: Map<SungLine, List<Int>>,
    heard: List<SongHeardBar>,
) {
    /**
     * The order of the song as a page lays it out, its sections by their index: each grid line in the section it is first
     * drawn in, and each sung line in every section that draws it, in order.
     */
    constructor(sections: List<RenderSection>, heard: List<SongHeardBar>) : this(
        gridLineSections = gridLinePlacesOf(sections).mapValues { it.value.section },
        sungLineSections = sungLinePlacesOf(sections).mapValues { (_, places) -> places.map { it.section } },
        heard = heard,
    )

    private val loopLength = heard.size
    private val lastOfGridLine = heard.withIndex().filter { it.value.isGridAtPlace }
        .associate { (index, bar) -> GridLineKey(bar.environment, bar.line) to index }
    private val sungPlays: Map<Pair<Int, Int>, IntRange> = heard.withIndex()
        .mapNotNull { (index, bar) -> bar.sung?.let { (it to bar.occurrence) to index } }
        .groupBy({ it.first }, { it.second })
        .mapValues { (_, indices) -> indices.min()..indices.max() }
    private val sectionLines: Map<Int, List<PlayedLine>> = buildMap<Int, MutableList<PlayedLine>> {
        gridLineSections.forEach { (key, section) -> if (key in lastOfGridLine) getOrPut(section) { mutableListOf() } += PlayedLine.Grid(key) }
        sungLineSections.forEach { (line, places) ->
            places.forEach { section -> if (playOf(line, section) != null) getOrPut(section) { mutableListOf() } += PlayedLine.Sung(line) }
        }
    }

    /**
     * Where the page has played to while the loop's bar [accompanimentBar] is heard ([indexOf]), or null while the tab
     * [heardTab] loops alone ([TabHeard.isAlone]): its loop counts bars of its own, none of the song's order, so nothing
     * is dimmed by them.
     */
    fun playedTo(accompanimentBar: Int?, heardTab: TabHeard?): Int? = if (heardTab?.isAlone == true) null else indexOf(accompanimentBar)

    /** The loop's bar [accompanimentBar] (`MetronomeBeat.accompanimentBar`) as an index of the bars heard, or null for none. */
    fun indexOf(accompanimentBar: Int?): Int? = accompanimentBar?.takeIf { loopLength > 0 }?.mod(loopLength)

    /** Whether the grid line [key] drawn in [section] has been played when the bar of index [at] is heard. */
    fun isGridLinePlayed(section: Int, key: GridLineKey, at: Int): Boolean =
        gridLineSections[key] == section && (lastOfGridLine[key] ?: Int.MAX_VALUE) < at

    /**
     * Whether [line] drawn in [section] has been sung when the bar of index [at] is heard, with [sung] what is heard in it:
     * its play over, or, while its play is heard, a line before the one followed.
     */
    fun isSungLinePlayed(section: Int, line: SungLine, at: Int, sung: SungHeard?): Boolean {
        val play = playOf(line, section) ?: return false
        return when {
            play.second.last < at -> true
            at in play.second -> sung != null && sung.sung == line.ordinal && sung.occurrence == play.first && line.line < sung.line
            else -> false
        }
    }

    /**
     * Whether every line of [section] the backing plays has been played. A section of none is skipped by the backing, so
     * it is played the moment the loop passes it: once the nearest section before it that the backing plays is, and from
     * the first bar heard where there is none.
     */
    fun isSectionPlayed(section: Int, at: Int, sung: SungHeard?): Boolean {
        val lines = sectionLines[section]
            ?: return (section - 1 downTo 0).firstOrNull { it in sectionLines }?.let { isSectionPlayed(it, at, sung) } != false
        return lines.all { line ->
            when (line) {
                is PlayedLine.Grid -> isGridLinePlayed(section, line.key, at)
                is PlayedLine.Sung -> isSungLinePlayed(section, line.line, at, sung)
            }
        }
    }

    /** The occurrence of [line]'s section the place in [section] draws, and the bars that play of it heard over. */
    private fun playOf(line: SungLine, section: Int): Pair<Int, IntRange>? {
        val occurrence = sungLineSections[line]?.indexOf(section)?.takeIf { it >= 0 } ?: return null
        return sungPlays[line.ordinal to occurrence]?.let { occurrence to it }
    }

    private sealed interface PlayedLine {
        data class Grid(val key: GridLineKey) : PlayedLine
        data class Sung(val line: SungLine) : PlayedLine
    }
}
