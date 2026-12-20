/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.search

import com.pandulapeter.campfire.data.model.song.Song

/** A song with the title, artist and tags the search compares, normalized for searching. */
data class SearchableSong(
    val song: Song,
    val title: String,
    val artist: String,
    val tags: List<String>,
) {
    fun matches(query: String) = title.contains(query) || artist.contains(query) || tags.any { it.contains(query) }
}

/**
 * One library as the search reads it: [filtered] in the order the song list shows it, and the whole library by file
 * name, both as searched ([byFileName]) and as the screens that resolve a song by its name need it ([songsByFileName]).
 */
data class SongSearchSnapshot(
    val filtered: List<SearchableSong>,
    val byFileName: Map<String, SearchableSong>,
    val songsByFileName: Map<String, Song>,
) {
    companion object {
        val Empty = SongSearchSnapshot(emptyList(), emptyMap(), emptyMap())
    }
}

/**
 * Builds a [SongSearchSnapshot] from each library value, folding again only the songs whose title, artist or tags
 * changed. Every entry still carries the latest [Song], since a save that changed only the size or the key is a new
 * model the rows and the details screen have to show; a song that is gone, or renamed, is gone from the index too.
 */
class SongSearchIndex(private val normalize: (String) -> String) {
    private var previous = emptyMap<String, SearchableSong>()

    fun update(allSongs: List<Song>, filteredSongs: List<Song>): SongSearchSnapshot {
        val byFileName = LinkedHashMap<String, SearchableSong>(allSongs.size)
        val songsByFileName = LinkedHashMap<String, Song>(allSongs.size)
        for (song in allSongs) {
            val indexed = index(song, previous[song.fileName])
            byFileName[song.fileName] = indexed
            songsByFileName[song.fileName] = song
        }
        val filtered = filteredSongs.map { song ->
            val indexed = byFileName[song.fileName]
            if (indexed?.song === song) indexed else index(song, indexed)
        }
        previous = byFileName
        return SongSearchSnapshot(filtered, byFileName, songsByFileName)
    }

    private fun index(song: Song, previous: SearchableSong?): SearchableSong = when {
        previous?.song === song -> previous
        previous != null && previous.song.title == song.title && previous.song.artist == song.artist && previous.song.tags == song.tags ->
            previous.copy(song = song)
        else -> SearchableSong(
            song = song,
            title = normalize(song.title),
            artist = normalize(song.artist),
            tags = song.tags.map(normalize),
        )
    }
}

/**
 * The songs that answer [query], best first: a title that starts with it, then an artist that does, then any other
 * title or artist match, and last a song found by one of its tags alone - a tag is shared by a whole shelf of songs, so
 * a query that names one song and also happens to be part of a tag would otherwise have that song buried somewhere in
 * the shelf. Songs that only their [lyrics] answer for come after every one of those, the ones holding the query as a
 * phrase before the ones holding its words in one line. Ties keep the order of the list.
 *
 * Runs on every keystroke over the whole library. The ranks are few ([SEARCH_RANK_COUNT]), so each match is
 * dropped into its bucket as it is found instead of the matches being sorted afterwards.
 */
fun rankSongs(songs: List<SearchableSong>, query: String, lyrics: Map<String, LyricsMatch> = emptyMap()): List<Song> {
    val buckets = Array(SEARCH_RANK_COUNT) { mutableListOf<Song>() }
    for (song in songs) {
        val rank = searchRank(song.title, song.artist, song.tags, query, lyrics[song.song.fileName]) ?: continue
        buckets[rank] += song.song
    }
    return buildList { for (rank in buckets.indices.reversed()) addAll(buckets[rank]) }
}

/**
 * [rankSongs]' bucket for a song with these folded fields, higher being better, or null where [query] does not find
 * it, neither in them nor, as [lyricsMatch], in its lyrics. Shared with the song picker ([songPickerMatches]), so that the same search over the same library answers the
 * same way in both places.
 */
internal fun searchRank(title: String, artist: String, tags: List<String>, query: String, lyricsMatch: LyricsMatch?): Int? {
    val titleHit = title.contains(query)
    val artistHit = artist.contains(query)
    if (!titleHit && !artistHit && tags.none { it.contains(query) }) return lyricsMatch?.let { if (it.isPhrase) 1 else 0 }
    return LYRICS_RANK_COUNT + (if (title.startsWith(query)) 4 else 0) + (if (artist.startsWith(query)) 2 else 0) + (if (titleHit || artistHit) 1 else 0)
}

/** The lowest ranks: a song found by its lyrics alone, by the words in one line and by the phrase. */
private const val LYRICS_RANK_COUNT = 2

/** How many values [searchRank] has: the three keys of what names a song have eight combinations. */
internal const val SEARCH_RANK_COUNT = LYRICS_RANK_COUNT + 8
