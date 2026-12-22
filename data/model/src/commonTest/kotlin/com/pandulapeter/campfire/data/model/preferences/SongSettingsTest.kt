/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.model.preferences

import com.pandulapeter.campfire.data.model.follow.FollowedLink
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SongSettingsTest {

    private val link = FollowedLink(
        link = checkNotNull(ShareLinks.create(SyncProviderId.GOOGLE_DRIVE, SharedLinkKind.SETLIST, "k3jq7abcdz2m5x6y", listOf("1AbCdEfGhIjKlMnOpQrStUvWxYz012345"), "Gig")),
        updatedAtEpochMillis = 0,
    )
    private val followed = FollowedName(key = link.key, fileName = "a.cho").toString()
    private val accents = mapOf("3/4" to listOf("accent", "muted", "muted"))

    @Test
    fun `what the reader sets for a followed song is kept with its link and leaves the maps of the library alone`() {
        val preferences = testUserPreferences().copy(followedLinks = listOf(link))

        val set = preferences.withAutoScrollSpeed(followed, 150).withFoldedSections(followed, setOf("chorus")).withSongBeatLevels(followed, accents)

        assertEquals(150, set.autoScrollSpeedOf(followed))
        assertEquals(setOf("chorus"), set.foldedSectionsOf(followed))
        assertEquals(accents, set.songBeatLevels[followed])
        assertEquals(preferences, set.copy(followedLinks = listOf(link)))
        // Set back to what the song came with, nothing is kept.
        assertEquals(preferences, set.withAutoScrollSpeed(followed, null).withFoldedSections(followed, emptySet()).withSongBeatLevels(followed, emptyMap()))
    }

    @Test
    fun `a song of the library keeps its own in the maps`() {
        val set = testUserPreferences().withAutoScrollSpeed("a.cho", 150).withFoldedSections("a.cho", setOf("chorus")).withSongBeatLevels("a.cho", accents)

        assertEquals(mapOf("a.cho" to 150), set.autoScrollSpeeds)
        assertEquals(mapOf("a.cho" to setOf("chorus")), set.foldedSections)
        assertEquals(mapOf("a.cho" to accents), set.songBeatLevels)
        assertNull(set.followedSettingsOf("a.cho"))
    }

    @Test
    fun `a song whose link was unfollowed keeps nothing`() {
        val preferences = testUserPreferences()
        assertEquals(preferences, preferences.withAutoScrollSpeed(followed, 150))
    }
}
