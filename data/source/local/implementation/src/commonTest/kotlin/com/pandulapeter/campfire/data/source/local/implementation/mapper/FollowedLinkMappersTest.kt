/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.local.implementation.mapper

import com.pandulapeter.campfire.data.model.follow.FollowedLink
import com.pandulapeter.campfire.data.model.follow.FollowedOverride
import com.pandulapeter.campfire.data.model.follow.FollowedPlaying
import com.pandulapeter.campfire.data.model.follow.FollowedSongSettings
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.source.local.implementation.model.FollowedLinkDocument
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FollowedLinkMappersTest {

    @Test
    fun `a followed link of either service is stored and read back whole`() {
        listOf(
            ShareLinks.create(SyncProviderId.DROPBOX, SharedLinkKind.SETLIST, "k3jq7abcdz2m5x6y", listOf("abc123def456ghi789jkl", "a1b2c3d4e5f6g7h8i9j0k1l2m"), "Karácsony"),
            ShareLinks.create(SyncProviderId.GOOGLE_DRIVE, SharedLinkKind.SONG, "k3jq7abcdz2m5x6y", listOf("1AbCdEfGhIjKlMnOpQrStUvWxYz012345"), "Song"),
        ).forEach { link ->
            val followed = FollowedLink(
                link = checkNotNull(link),
                updatedAtEpochMillis = 5,
                version = "500:abc",
                failingSinceEpochMillis = 6,
                lastFailedAtEpochMillis = 7,
                needsNewerCampfire = true,
                songSettings = mapOf(
                    "a.cho" to FollowedSongSettings(
                        alone = FollowedPlaying(capo = FollowedOverride(value = 3, over = "null")),
                        inSetlist = FollowedPlaying(transposition = FollowedOverride(value = null, over = "2 0 C"), tempo = FollowedOverride(value = 140, over = "90")),
                        autoScrollSpeed = 150,
                        beatLevels = mapOf("3/4" to listOf("accent", "muted", "muted")),
                        foldedSections = setOf("chorus"),
                    ),
                ),
            )
            assertEquals(followed, followed.toDocument().toModel())
        }
    }

    @Test
    fun `a link this version cannot open is not followed`() {
        assertNull(FollowedLinkDocument(link = "https://example.com").toModel())
        assertNull(FollowedLinkDocument().toModel())
    }
}
