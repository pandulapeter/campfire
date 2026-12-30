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

import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProChords
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProTransposer
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.domain.api.text.NaturalOrder
import com.pandulapeter.campfire.domain.api.text.nameForSorting
import com.pandulapeter.campfire.domain.api.text.titleForSorting
import com.pandulapeter.campfire.metronome.api.model.TimeSignature

/**
 * A chart the Backing screen's Replace… offers, a song's or a progression Campfire ships ([BuiltInCharts]): its title and
 * artist (none for a progression), its chart (a song's as the scan read it, [Song.backingChart]), how many sections
 * (grids) the chart holds ([sectionCount]), the meters its grids play in ([meters]), and the tempo it plays at, which
 * taking it sets ([tempo]).
 */
class ChartSong(
    val fileName: String,
    val title: String,
    val artist: String,
    val chart: String,
    val sectionCount: Int,
    val meters: Set<TimeSignature>,
    val tempo: Int,
) {

    /** Whether every grid of the chart plays in [timeSignature], so that the style edited, written for it, plays them all. */
    fun fits(timeSignature: TimeSignature) = meters.all { it == timeSignature }
}

/**
 * The songs of [songs] holding a chart (`Song.backingChart`, read by the scan, so no file is read again), by title and then
 * artist as the songs list sorts them, folded by [normalize], each with the meters of its grids as the draft would read them.
 */
fun chartSongsOf(songs: Collection<Song>, normalize: (String) -> String): List<ChartSong> = songs
    .filter { it.backingChart != null }
    .sortedWith(compareBy<Song, String>(NaturalOrder) { normalize(it.titleForSorting) }.thenBy(NaturalOrder) { normalize(it.sortArtist ?: nameForSorting(it.artist)) })
    .mapNotNull { song ->
        song.backingChart?.let { chart -> chartSongOf(fileName = song.fileName, title = song.title, artist = song.artist, chart = chart) }
    }

/** The [ChartSong] of [chart], its sections, meters, and tempo read as the player reads them. */
fun chartSongOf(fileName: String, title: String, artist: String, chart: String): ChartSong {
    val reading = BackingDraftReading(chart)
    return ChartSong(
        fileName = fileName,
        title = title,
        artist = artist,
        chart = chart,
        sectionCount = reading.sectionTimings.size,
        meters = reading.sectionTimings.indices.mapTo(mutableSetOf()) { reading.timeSignatureOf(it) },
        tempo = reading.tempo,
    )
}

/**
 * [song] moved to the tonic of [key], the draft's, as the key stepper moves a chart: a progression has no key of its own,
 * and the player has already chosen theirs. A minor progression keeps its mode on the same tonic (a minor blues taken
 * into a draft in A is in A minor). Unchanged where either key names no note.
 */
fun chartSongInKeyOf(song: ChartSong, key: String?): ChartSong {
    val from = BackingDraftReading(song.chart).key?.let(ChordProChords::parse)?.root ?: return song
    val to = key?.let(ChordProChords::parse)?.root ?: return song
    val semitones = (to - from).mod(SEMITONES_IN_OCTAVE).let { if (it > SEMITONES_IN_OCTAVE / 2) it - SEMITONES_IN_OCTAVE else it }
    if (semitones == 0) return song
    // A chord written in Latin (`Re`) is moved as it is read, written in standard notation first, as the editor writes it.
    val chart = ChordProNotation.convertText(song.chart, ChordNotation.STANDARD, ChordNotation.STANDARD)
    return chartSongOf(fileName = song.fileName, title = song.title, artist = song.artist, chart = ChordProTransposer.transposeText(chart, semitones))
}

fun chartSongsMatching(songs: List<ChartSong>, query: String, normalize: (String) -> String): List<ChartSong> {
    val normalizedQuery = normalize(query)
    if (normalizedQuery.isEmpty()) return songs
    return songs.filter { normalizedQuery in normalize(it.title) || normalizedQuery in normalize(it.artist) }
}

/**
 * What Replace… lists for a search for [query] in a style of [timeSignature]: the songs it can take ([fitting]),
 * then those of one other meter ([others]), shown disabled with their meter, as a time signature changed would take
 * them. A song whose grids mix meters is in neither: no time signature makes it fit. [hasFitting] says whether any song
 * fits at all, the search aside, which tells the sheet's line.
 */
class ChartSongRows(val fitting: List<ChartSong>, val others: List<ChartSong>, val hasFitting: Boolean)

/** The [ChartSongRows] of [songs] for [query] (compared as [normalize] gives it) in a style of [timeSignature]. */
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

private const val SEMITONES_IN_OCTAVE = 12
