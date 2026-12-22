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

import com.pandulapeter.campfire.data.model.follow.FollowedItem
import com.pandulapeter.campfire.data.model.follow.FollowedLink
import com.pandulapeter.campfire.data.model.follow.FollowedMark
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.song.Song

/**
 * What the followed links bring to the screens.
 *
 * @param songs Every song of every link.
 * @param listed The ones of [songs] the songs screen lists beside the library's, see [FollowedSongVersions].
 */
internal class FollowedContent(
    val links: Map<String, FollowedLink>,
    val setlists: List<Setlist>,
    val songs: List<Song>,
    val listed: List<Song>,
) {

    /** The tag a followed song is marked with, null for one of the library. */
    fun markOf(song: Song): String? = FollowedMark.of(song.fileName, links)?.tagName

    companion object {
        val Empty = FollowedContent(links = emptyMap(), setlists = emptyList(), songs = emptyList(), listed = emptyList())
    }
}

/**
 * Leaves one of several songs that are the same version: the library's own before any followed one, and one of a link that
 * works before one of a link that does not, so that the song listed is marked by the best of them.
 *
 * Only songs alike in title and artist are read and compared, and each pair once.
 */
internal class FollowedSongVersions(
    private val normalize: (String) -> String,
    private val readText: suspend (fileName: String) -> String?,
    private val comparable: (text: String) -> String,
) {

    /** The comparable text of each song read, by the very song it was read for: another version of it is another [Song]. */
    private var texts = emptyMap<Song, String?>()

    suspend fun contentOf(items: List<FollowedItem>, library: List<Song>, instrument: UserPreferences.Instrument): FollowedContent {
        if (items.isEmpty()) return FollowedContent.Empty
        val songs = items.sortedBy { it.link.isNoLongerUpdated }.flatMap { it.bundle?.songs.orEmpty() }.map { it.readBy(instrument) }
        val followedIdentities = songs.mapTo(hashSetOf(), ::identityOf)
        val kept = library.filter { identityOf(it) in followedIdentities }.groupByTo(hashMapOf(), ::identityOf)
        val read = mutableMapOf<Song, String?>()
        suspend fun textOf(song: Song) = read.getOrPut(song) { if (song in texts) texts[song] else readText(song.fileName)?.let(comparable) }
        val listed = songs.filter { song ->
            val alike = kept.getOrPut(identityOf(song)) { mutableListOf() }
            val isNew = alike.isEmpty() || textOf(song).let { text -> text == null || alike.none { textOf(it) == text } }
            if (isNew) alike += song
            isNew
        }
        // One that could not be read is tried again with the next change.
        texts = read.filterValues { it != null }
        return FollowedContent(
            links = items.associate { it.link.key to it.link },
            setlists = items.mapNotNull { it.bundle?.setlist },
            songs = songs,
            listed = listed,
        )
    }

    private fun identityOf(song: Song) = normalize(song.title) to normalize(song.artist)
}
