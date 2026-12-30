/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.songs

import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.presentation.ui.search.LyricsMatch

/**
 * The song list with the filter, the sort and the query it was built for: two equal lists for two filters are two
 * values. The song list keeps a tapped row in place once the list built for [filterKey] arrives, and with the key read
 * from anywhere else a filter that left every song where it was would never deliver that list, leaving the row to be
 * put back in place by whatever changed the list next.
 *
 * @param filterKey Null until the library's first songs arrived, as [orderKey] is: no list was built yet.
 * @param orderKey The sort and the query alone, which put different songs at the top of the list and so send it back
 * there; a filter only takes songs out or puts them back, and the list stays where it was reading.
 * @param isLibraryRead Whether these are the songs of the whole library rather than of a read still under way, carried
 * with them because the songs are put together on another dispatcher and arrive after `LibraryState.screenData` says
 * the read is over: a list told it was loaded by that would animate the songs landing in it.
 * @param areRandomPicksAwaited Whether the random picks are still to lead this list: they are drawn only from the whole
 * library, so a list of a read still under way leaves them out, and the launch screen stays up over it until the read
 * ends (`LaunchState.hasLibraryToShow`). False with the picks or Songs switched off and while a search is open.
 * @param librarySongCount The songs in the library the list was built from, and [filteredSongCount] those of them the
 * filters let through, before the search: counted in the same pass as [groups], so that the placeholder tells its empty
 * states apart by the list alone and never pairs it with a library that is newer.
 * @param lyricsMatches What the songs found by their lyrics alone were found by, which their cards show.
 * @param areLyricsAwaited Whether nothing is listed for a query whose search through the lyrics has not answered yet.
 */
data class SongGroups(
    val filterKey: String?,
    val orderKey: String?,
    val groups: List<SongGroup>,
    val isLibraryRead: Boolean,
    val areRandomPicksAwaited: Boolean,
    val librarySongCount: Int,
    val filteredSongCount: Int,
    val lyricsMatches: Map<String, LyricsMatch> = emptyMap(),
    val areLyricsAwaited: Boolean = false,
) {

    /** The songs listed, by file name, in the list's order and each once: what Select all ticks. */
    val listedFileNames get() = groups.filterNot { it.isRandomPicks }.flatMap { group -> group.songs.map { it.fileName } }

    /** What Select all ticks: the library's songs among the listed, since a followed one is only its sender's to change. */
    val selectableFileNames get() = listedFileNames.filterNot(FollowedName::isFollowed)
}
