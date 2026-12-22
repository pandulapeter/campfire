/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.domain.implementation

import com.pandulapeter.campfire.data.model.follow.FollowedBundle
import com.pandulapeter.campfire.data.model.follow.FollowedItem
import com.pandulapeter.campfire.data.model.follow.FollowedLink
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.preferences.MatchMode
import com.pandulapeter.campfire.data.model.preferences.UiMode
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.preferences.AppLanguage
import com.pandulapeter.campfire.data.model.preferences.SetlistSortingMode
import com.pandulapeter.campfire.data.model.preferences.LabelSortingMode
import com.pandulapeter.campfire.data.model.preferences.SortingMode
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import kotlinx.datetime.LocalDate

/** A song as the scan lists it, titled after its file name unless the test cares about the title. */
internal fun testSong(
    fileName: String,
    title: String = fileName.substringBeforeLast('.'),
    artist: String = "",
    tags: List<String> = emptyList(),
    languages: List<String> = emptyList(),
) = Song(
    fileName = fileName,
    title = title,
    artist = artist,
    key = null,
    transpose = 0,
    tags = tags,
    languages = languages,
    coverArtUrl = null,
    hasChords = true,
    canUpdateFileName = false,
    lastModified = 0L,
    size = 0L,
)

/** A setlist naming [entries] by their file names, titled after its own file name unless the test cares about the title. */
internal fun testSetlist(
    fileName: String,
    title: String = fileName.removeSuffix(".setlist.json"),
    entries: List<String> = emptyList(),
    date: LocalDate = LocalDate(2026, 1, 1),
    isArchived: Boolean = false,
) = Setlist(
    fileName = fileName,
    title = title,
    description = "",
    date = date,
    isArchived = isArchived,
    entries = entries.map { Setlist.Entry(songFileName = it) },
    size = 0L,
)

/** Preferences with nothing saved for any song, sorted by title. */
internal val TEST_PREFERENCES = UserPreferences(
    isPerformanceModeEnabled = false,
    shouldShowArchivedSetlists = false,
    areChordsEnabled = true,
    areSetlistsEnabled = true,
    isMetronomeEnabled = true,
    fontScale = 1f,
    sortingMode = SortingMode.BY_TITLE,
    setlistSortingMode = SetlistSortingMode.BY_DATE,
    uiMode = UiMode.SYSTEM_DEFAULT,
    themeColor = UserPreferences.ThemeColor.CAMPFIRE,
    isAppIconThemed = true,
    isCoverArtEnabled = true,
    shouldNumberSections = true,
    language = AppLanguage.SYSTEM_DEFAULT,
    chordSpelling = UserPreferences.ChordSpelling.Default,
    transpositions = emptyMap(),
    foldedSections = emptyMap(),
    tagMatchMode = MatchMode.ANY,
    languageMatchMode = MatchMode.ANY,
    tagSortingMode = LabelSortingMode.BY_USAGE,
    languageSortingMode = LabelSortingMode.BY_USAGE,
)

/** A followed link that brought [setlist] and [songs], whose file names are given as they are inside the shared copy. */
internal fun testFollowedItem(songs: List<Song>, setlist: Setlist? = null): FollowedItem {
    val link = checkNotNull(
        ShareLinks.create(
            provider = SyncProviderId.GOOGLE_DRIVE,
            kind = if (setlist == null) SharedLinkKind.SONG else SharedLinkKind.SETLIST,
            shareId = "k3jq7abcdz2m5x6y",
            parts = listOf("1AbCdEfGhIjKlMnOpQrStUvWxYz012345"),
            title = "Followed",
        ),
    )
    val nameOf = { fileName: String -> FollowedName(key = FollowedName.keyOf(link), fileName = fileName).toString() }
    return FollowedItem(
        link = FollowedLink(link = link, updatedAtEpochMillis = 0),
        bundle = FollowedBundle(
            setlist = setlist?.copy(fileName = nameOf(setlist.fileName)),
            songs = songs.map { it.copy(fileName = nameOf(it.fileName)) },
        ),
    )
}
