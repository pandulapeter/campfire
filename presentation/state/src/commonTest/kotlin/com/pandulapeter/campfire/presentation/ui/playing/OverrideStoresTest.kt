/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.playing

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.follow.FollowedLink
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.data.model.setlist.Setlist
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.song.Song
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.domain.api.preferences.UpdateUserPreferencesUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What was just written is what is read next, under the names the screens ask by, while the screens' setlists are the older ones. */
class OverrideStoresTest {

    private val preferences = MutableStateFlow(testPreferences().copy(followedLinks = listOf(FOLLOWED_LINK)))
    private val storedSetlists = MutableStateFlow(listOf(setlist(SETLIST, Setlist.Entry(songFileName = "Song.cho", transposition = 3))))

    private val stores = OverrideStores(
        setlists = MutableStateFlow(
            listOf(
                setlist(SETLIST, Setlist.Entry(songFileName = SONG, transposition = 3)),
                setlist(FOLLOWED_SETLIST, Setlist.Entry(songFileName = FOLLOWED_SONG, transposition = 2)),
            ),
        ),
        songsByFileName = MutableStateFlow(listOf(SONG, FOLLOWED_SONG).associateWith(::song)),
        storedPreferences = preferences.map { DataState.Idle(it) },
        storedSetlists = storedSetlists.map { DataState.Idle(it) },
        updateUserPreferences = object : UpdateUserPreferencesUseCase {
            override suspend fun invoke(update: (UserPreferences) -> UserPreferences) = preferences.update(update)
        },
        updateSetlist = { fileName, transform ->
            storedSetlists.update { all -> all.map { if (it.fileName == fileName) transform(it) else it } }
            storedSetlists.value.firstOrNull { it.fileName == fileName }
        },
    )

    @Test
    fun `a followed song’s transposition is the reader’s over the sender’s and apart in the setlist and by itself`() = runTest {
        val inSetlist = SongPlace(songFileName = FOLLOWED_SONG, setlistFileName = FOLLOWED_SETLIST)
        val alone = inSetlist.copy(setlistFileName = null)
        assertEquals(2, transpositions()[inSetlist])
        assertTrue(stores.writeTransposition(inSetlist) { it + 1 })
        assertEquals(3, transpositions()[inSetlist])
        assertNull(transpositions()[alone])
        assertTrue(stores.writeTransposition(alone) { it - 1 })
        assertEquals(listOf<Int?>(3, -1), listOf(inSetlist, alone).map { transpositions()[it] })
    }

    @Test
    fun `an entry spelled differently from its song’s file is read by the file’s name`() = runTest {
        val place = SongPlace(songFileName = SONG, setlistFileName = SETLIST)
        assertTrue(stores.writeTransposition(place) { it + 1 })
        assertEquals(4, transpositions()[place])
        assertEquals("Song.cho", storedSetlists.value.single().entries.single().songFileName)
    }

    private suspend fun transpositions() = stores.overrides(PlayingOverrideKind.TRANSPOSITION)

    private fun song(fileName: String) = Song(
        fileName = fileName, title = "Song", artist = "", key = "C", transpose = 0, tags = emptyList(), languages = emptyList(),
        coverArtUrl = null, hasChords = true, canUpdateFileName = false, lastModified = 0L, size = 0L, tempo = null,
    )

    private fun setlist(fileName: String, entry: Setlist.Entry) = Setlist(
        fileName = fileName,
        title = "Set",
        description = "",
        date = LocalDate(2026, 1, 1),
        isArchived = false,
        entries = listOf(entry),
        size = 0L,
    )

    private companion object {
        const val SONG = "song.cho"
        const val SETLIST = "set.setlist.json"
        val FOLLOWED_LINK = FollowedLink(
            link = checkNotNull(ShareLinks.create(SyncProviderId.GOOGLE_DRIVE, SharedLinkKind.SETLIST, "k3jq7abcdz2m5x6y", listOf("1AbCdEfGhIjKlMnOpQrStUvWxYz012345"), "Gig")),
            updatedAtEpochMillis = 0,
        )
        val FOLLOWED_SONG = FollowedName(key = FOLLOWED_LINK.key, fileName = "a.cho").toString()
        val FOLLOWED_SETLIST = FollowedName(key = FOLLOWED_LINK.key, fileName = "gig.setlist.json").toString()
    }
}
