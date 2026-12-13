/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chart

import androidx.compose.runtime.Immutable
import com.pandulapeter.campfire.chordpro.grid.LyricSection

/**
 * A grid a lyric section's sheet offers to be sung over: the lane's section at [section], the [name] a directive finds it
 * by, the [title] its row shows (as its head is titled, [sectionTitleOf]), and, where the lyric section's chords match
 * it, the fewest times it must play for that ([matchingTimes]), else where they come close to it
 * ([LyricSection.similarGrids]), how many chords differ ([differences]) over the passes coming closest ([closestTimes]).
 * A tab ([isTab], [sungTabChoicesOf]) has no lane section ([section] -1) and its label for its [title].
 */
@Immutable
data class SungChoice(
    val section: Int,
    val environment: Int,
    val name: String,
    val title: String,
    val matchingTimes: Int?,
    val differences: Int?,
    val closestTimes: Int?,
    val isTab: Boolean = false,
) {

    /** What the sheet marks as picked: the environment and its kind, a tab's counting apart from the grids'. */
    val target: SungTarget get() = SungTarget(environment, isTab)
}

/** What a lyric section is sung over: the grid or, where [isTab], the tab of that [environment]. */
@Immutable
data class SungTarget(val environment: Int, val isTab: Boolean)

/**
 * The tabs [lyric] can be sung over where no grid answers to their labels ([tabNames], by environment,
 * `ChordProSungSections.tabNamesOf`): those its chords match first, fewest times through first, then the rest in the
 * order the file writes them.
 */
fun sungTabChoicesOf(lyric: LyricSection, tabNames: Map<Int, String>): List<SungChoice> {
    val matching = lyric.matchingTabs.associate { it.environment to it.times }
    val choices = tabNames.map { (environment, name) ->
        SungChoice(-1, environment, name, name, matching[environment], differences = null, closestTimes = null, isTab = true)
    }
    val order = lyric.matchingTabs.map { it.environment }
    return choices.filter { it.matchingTimes != null }.sortedBy { order.indexOf(it.environment) } + choices.filter { it.matchingTimes == null }
}

/**
 * The grids [lyric] can be sung over on [lane]: those its chords match first, in the order it matches them, then those
 * they come close to, the closest first, then the rest in the lane's order; only a grid found by a name of its own
 * ([names], by environment), so that the directive written plays it, each titled by its label, else the song section
 * holding it ([titles], [gridTitlesOf]), else that name.
 */
fun sungChoicesOf(lyric: LyricSection, lane: ChordLane, names: Map<Int, String>, titles: Map<Int, String>): List<SungChoice> {
    val matching = lyric.matchingGrids.associate { it.environment to it.times }
    val similar = lyric.similarGrids.associateBy { it.environment }
    val choices = lane.sections.mapIndexedNotNull { index, section ->
        names[section.environment]?.let { name ->
            val title = section.label ?: titles[section.environment] ?: name
            val close = similar[section.environment]
            SungChoice(index, section.environment, name, title, matching[section.environment], close?.differences, close?.times)
        }
    }
    val order = lyric.matchingGrids.map { it.environment }
    val similarOrder = lyric.similarGrids.map { it.environment }
    return choices.filter { it.matchingTimes != null }.sortedBy { order.indexOf(it.environment) } +
        choices.filter { it.differences != null }.sortedBy { similarOrder.indexOf(it.environment) } +
        choices.filter { it.matchingTimes == null && it.differences == null }
}
