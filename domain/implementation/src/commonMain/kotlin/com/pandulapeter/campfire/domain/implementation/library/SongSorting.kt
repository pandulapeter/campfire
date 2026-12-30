/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation.library

import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.preferences.SortingMode
import com.pandulapeter.campfire.domain.api.library.SongSection
import com.pandulapeter.campfire.domain.api.text.NaturalOrder
import com.pandulapeter.campfire.domain.api.text.nameForSorting
import com.pandulapeter.campfire.domain.api.text.titleForSorting

/**
 * The whole library in the order [sortingMode] asks for. The keys are computed once per song, since the selector of a
 * comparator runs on every comparison.
 */
internal fun List<Song>.sortedFor(sortingMode: SortingMode, normalize: (String) -> String): SortMemo {
    val writtenSortNames = artistSortNames(normalize) { it.sortArtist }
    val automaticSortNames = artistSortNames(normalize) { nameForSorting(it.filedArtist) }
    val sortable = map { song ->
        val artist = normalize(song.filedArtist)
        SortableSong(
            song = song,
            sortingMode = sortingMode,
            artist = artist,
            artistSortName = writtenSortNames[artist] ?: automaticSortNames[artist] ?: artist,
            title = normalize(song.titleForSorting),
        )
    }
        .sortedWith(SortableSong.ORDER)
    return SortMemo(input = this, sortingMode = sortingMode, songs = sortable.map { it.song }, byFileName = sortable.associateBy { it.song.fileName })
}

/**
 * What each artist, by their normalized name, is sorted by among the names [nameOf] gives their songs. One artist is one
 * section of the list, so a name any of their songs has is the one they all sort by; of several, the first in the
 * alphabet, whatever order the library is read in. The songs that name no artist are no artist's, so one of them names a
 * sort name for nobody.
 */
private fun List<Song>.artistSortNames(normalize: (String) -> String, nameOf: (Song) -> String?): Map<String, String> {
    val sortNames = mutableMapOf<String, String>()
    forEach { song ->
        val sortName = nameOf(song)?.let(normalize)?.takeIf { it.isNotEmpty() } ?: return@forEach
        val artist = normalize(song.filedArtist).takeIf { it.isNotEmpty() } ?: return@forEach
        sortNames[artist] = sortNames[artist]?.let { minOf(it, sortName, NaturalOrder) } ?: sortName
    }
    return sortNames
}

/**
 * The library [input] sorted by [sortingMode]: [songs] in that order, and the sort keys of each song by its file
 * name, which is unique in the library.
 */
internal class SortMemo(
    val input: List<Song>,
    val sortingMode: SortingMode,
    val songs: List<Song>,
    val byFileName: Map<String, SortableSong>,
)

/**
 * Songs already in the order [sortingMode] asks for, cut into the sections that order is listed under.
 *
 * Both come from [SortableSong.sectionKey]: it is what the songs are ordered by before anything else and the only
 * thing they are filed by, so a section is one run of the list, and collecting the runs in a map keyed by it means
 * that no header can come up twice whatever a title starts with.
 */
internal fun List<SortableSong>.cutIntoSections(sortingMode: SortingMode): List<SongSection> {
    val sections = linkedMapOf<String, MutableList<SortableSong>>()
    forEach { sections.getOrPut(it.sectionKey) { mutableListOf() } += it }
    return sections.map { (key, songs) ->
        val first = songs.first()
        SongSection(
            header = when (sortingMode) {
                SortingMode.BY_ARTIST -> SongSection.Header.Artist(name = first.song.filedArtist, initial = first.initial, key = key)
                SortingMode.BY_TITLE -> first.initial?.let { SongSection.Header.Letter(it) } ?: SongSection.Header.Symbols
            },
            songs = songs.map { it.song },
        )
    }
}

/**
 * @param artist Normalized, like the others.
 * @param artistSortName What [artist] is sorted by, the same for every song of theirs.
 * @param title What the song is sorted by, see [titleForSorting].
 */
internal class SortableSong(
    val song: Song,
    sortingMode: SortingMode,
    artist: String,
    artistSortName: String,
    title: String,
) {
    /** The text the list is sorted by, and the one that orders the songs the first one ties. */
    val primaryText = if (sortingMode == SortingMode.BY_ARTIST) artistSortName else title
    val secondaryText = if (sortingMode == SortingMode.BY_ARTIST) title else artistSortName

    /** The upper case first character of [primaryText] where that is a letter, of any script. */
    val initial = primaryText.firstOrNull()?.takeIf { it.isLetter() }?.uppercaseChar()

    /**
     * By artist a section is an artist; by title it is an initial, the empty key standing for every title that
     * has none. The upper case initial rather than the first character: two lower case letters can share an
     * upper case one (`ı` and `i`), and they share a header then.
     */
    val sectionKey = if (sortingMode == SortingMode.BY_ARTIST) artist else initial?.toString().orEmpty()

    /** Where the section stands among the others: by its artist's sort name, or by the initial itself. */
    private val sectionOrder = if (sortingMode == SortingMode.BY_ARTIST) artistSortName else sectionKey

    companion object {

        /**
         * Whatever starts with something other than a letter comes first, in either order. Left to the order of
         * the strings those texts land on both sides of the alphabet - a digit sorts before `a`, while `¿`, `…`,
         * a curly quote and every emoji sort after `z` - which is two runs under one header.
         *
         * The file name comes last because it is the one thing two songs cannot share: two arrangements of a
         * song tie on everything before it, and would otherwise be listed in the order of the repository's
         * list, where a song moves to the end every time it is saved. The texts are compared by [NaturalOrder], numbers
         * by value; the file name only breaks ties, as plain text.
         */
        val ORDER = compareBy<SortableSong> { it.initial != null }
            .thenBy(NaturalOrder) { it.sectionOrder }
            .thenBy(NaturalOrder) { it.sectionKey }
            .thenBy(NaturalOrder) { it.primaryText }
            .thenBy(NaturalOrder) { it.secondaryText }
            .thenBy { it.song.fileName }
    }
}
