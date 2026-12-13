/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

/**
 * A grid whose chord changes come close to a lyric section's chords without matching them
 * ([LyricSection.similarGrids]): its [environment], played [times] passes in a row ([PlayableGrid.pass]), the passes
 * coming closest, and the [differences] left then, the chords added, dropped, or changed (1 or more). Played over it,
 * the section hears the grid's chords, not its own where they differ, so it is offered rather than picked by itself.
 */
public data class SimilarGrid(val environment: Int, val times: Int, val differences: Int)

/**
 * Which grids come close to a section's chords: compared as [ChordProSungBars] compares them (the names in order,
 * neighbours of one name merged, silence before the first chord and after the last left out), by the fewest chords
 * added, dropped, or changed to make one the other. A grid is close where those are at most a quarter of the section's
 * chords, so a section of fewer than four is close to none: one chord of three changed is another song.
 */
internal object SimilarGrids {

    private const val NO_CHORD = "N.C."

    /**
     * The grids of [grids] that come close to the chords [lines] ([LyricSection.lines]) without matching them
     * ([matching], by environment, left out), the closest first, then those playing fewer passes, then in the order the file
     * writes them.
     */
    fun of(grids: List<PlayableGrid>, lines: List<List<String>>, matching: Set<Int>): List<SimilarGrid> {
        val sung = merged(lines.flatten().map { it.trim() })
        val allowed = sung.size / 4
        if (allowed == 0) return emptyList()
        return grids.filter { it.environment !in matching }.mapNotNull { grid ->
            val pass = merged(namesOf(grid.pass)).takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            (1..MatchingGrid.MAX_TIMES)
                .takeWhile { times -> pass.size * times - sung.size <= allowed }
                .map { times -> times to distance(sung, merged(namesOf(grid.passesPlayed(times)))) }
                .minByOrNull { it.second }
                ?.takeIf { (_, differences) -> differences in 1..allowed }
                ?.let { (times, differences) -> SimilarGrid(grid.environment, times, differences) }
        }.sortedWith(compareBy({ it.differences }, { it.times }))
    }

    private fun namesOf(bars: List<GridPlayedBar>) = bars.flatMap { bar -> bar.chords.map { it.name?.trim() ?: NO_CHORD } }
        .dropWhile { it == NO_CHORD }
        .dropLastWhile { it == NO_CHORD }

    private fun merged(names: List<String>) = names.filterIndexed { index, name -> index == 0 || names[index - 1] != name }

    /** The fewest names added, dropped, or changed to make [from] into [to] (their Levenshtein distance). */
    private fun distance(from: List<String>, to: List<String>): Int {
        var previous = IntArray(to.size + 1) { it }
        from.forEachIndexed { i, name ->
            val current = IntArray(to.size + 1)
            current[0] = i + 1
            to.forEachIndexed { j, other ->
                current[j + 1] = minOf(previous[j + 1] + 1, current[j] + 1, previous[j] + if (name == other) 0 else 1)
            }
            previous = current
        }
        return previous[to.size]
    }
}
