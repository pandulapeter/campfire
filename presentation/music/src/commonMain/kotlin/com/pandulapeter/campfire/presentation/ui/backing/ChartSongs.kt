/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.backing

import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.metronome.api.model.TimeSignature

/**
 * A song the Backing screen's From a song… offers: its title and artist, its chart as the scan read it
 * ([Song.backingChart]), how many sections (grids) the chart holds ([sectionCount]), and the meters its grids play in
 * ([meters]).
 */
class ChartSong(
    val fileName: String,
    val title: String,
    val artist: String,
    val chart: String,
    val sectionCount: Int,
    val meters: Set<TimeSignature>,
) {

    /** Whether every grid of the chart plays in [timeSignature], so that the groove edited, written for it, plays them all. */
    fun fits(timeSignature: TimeSignature) = meters.all { it == timeSignature }
}

/**
 * The songs of [songs] holding a chart (`Song.backingChart`, read by the scan, so no file is read again), by title as
 * [normalize] gives it, each with the meters of its grids as the draft would read them.
 */
fun chartSongsOf(songs: Collection<Song>, normalize: (String) -> String): List<ChartSong> = songs.mapNotNull { song ->
    song.backingChart?.let { chart ->
        val reading = BackingDraftReading(chart)
        ChartSong(
            fileName = song.fileName,
            title = song.title,
            artist = song.artist,
            chart = chart,
            sectionCount = reading.sectionTimings.size,
            meters = reading.sectionTimings.indices.mapTo(mutableSetOf()) { reading.timeSignatureOf(it) },
        )
    }
}.sortedWith(compareBy<ChartSong> { normalize(it.title) }.thenBy { normalize(it.artist) })

/**
 * The [songs] a search for [query] finds: those whose title or artist holds it, both compared as [normalize] gives them,
 * as the groove picker's search compares. A blank query finds every one.
 */
fun chartSongsMatching(songs: List<ChartSong>, query: String, normalize: (String) -> String): List<ChartSong> {
    val normalizedQuery = normalize(query)
    if (normalizedQuery.isEmpty()) return songs
    return songs.filter { normalizedQuery in normalize(it.title) || normalizedQuery in normalize(it.artist) }
}

/**
 * What From a song… lists for a search for [query] in a groove of [timeSignature]: the songs it can take ([fitting]),
 * then those of one other meter ([others]), shown disabled with their meter, as a time signature changed would take
 * them. A song whose grids mix meters is in neither: no time signature makes it fit. [hasFitting] says whether any song
 * fits at all, the search aside, which tells the sheet's line.
 */
class ChartSongRows(val fitting: List<ChartSong>, val others: List<ChartSong>, val hasFitting: Boolean)

/** The [ChartSongRows] of [songs] for [query] (compared as [normalize] gives it) in a groove of [timeSignature]. */
fun chartSongRowsOf(songs: List<ChartSong>, timeSignature: TimeSignature, query: String, normalize: (String) -> String): ChartSongRows {
    val fitting = songs.filter { it.fits(timeSignature) }
    val others = songs.filter { it.meters.size == 1 && !it.fits(timeSignature) }
    return ChartSongRows(
        fitting = chartSongsMatching(fitting, query, normalize),
        others = chartSongsMatching(others, query, normalize),
        hasFitting = fitting.isNotEmpty(),
    )
}

/**
 * [chart] with only the [sections] (grid environments, as [ChordProGridSections.sectionsOf] lists them) it holds, in its
 * order: every other one taken out with the chord lane's own Remove ([ChordProGridSections.withSectionRemoved]), from the
 * last back, so that the environments still to go keep their numbers. Each kept section plays in the tempo and meter it
 * did (a section left opening the chart brings its own into the header). [sections] naming them all gives [chart] as it
 * is; one naming none keeps the first, as Remove never takes the last grid (the picker never passes none).
 */
fun chartWithSectionsOf(chart: String, sections: Set<Int>): String =
    ChordProGridSections.sectionsOf(chart).indices.reversed().filter { it !in sections }
        .fold(chart) { text, environment -> ChordProGridSections.withSectionRemoved(text, environment) }
