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
 * it, the fewest times it must play for that ([matchingTimes]).
 */
@Immutable
data class SungChoice(val section: Int, val environment: Int, val name: String, val title: String, val matchingTimes: Int?)

/**
 * The grids [lyric] can be sung over on [lane]: those its chords match first, in the order it matches them, then the
 * rest in the lane's order; only a grid found by a name of its own ([names], by environment), so that the directive
 * written plays it, each titled by its label, else the song section holding it ([titles], [gridTitlesOf]), else that name.
 */
fun sungChoicesOf(lyric: LyricSection, lane: ChordLane, names: Map<Int, String>, titles: Map<Int, String>): List<SungChoice> {
    val matching = lyric.matchingGrids.associate { it.environment to it.times }
    val choices = lane.sections.mapIndexedNotNull { index, section ->
        names[section.environment]?.let { name ->
            val title = section.label ?: titles[section.environment] ?: name
            SungChoice(index, section.environment, name, title, matching[section.environment])
        }
    }
    val order = lyric.matchingGrids.map { it.environment }
    return choices.filter { it.matchingTimes != null }.sortedBy { order.indexOf(it.environment) } + choices.filter { it.matchingTimes == null }
}
