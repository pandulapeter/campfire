/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.sync.implementation.followed

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.follow.FollowedItem
import com.pandulapeter.campfire.data.model.follow.FollowedLink
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.importing.StagedFile
import com.pandulapeter.campfire.data.model.share.ShareLinks
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.data.model.share.SharedLinkKind
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.repository.api.FollowedRepository
import com.pandulapeter.campfire.data.model.library.ExportSink
import com.pandulapeter.campfire.data.sync.implementation.FakeUserPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

internal val FIRST_LINK = link("k3jq7abcdz2m5x6y", "abc123def456ghi789jkl")
internal val SECOND_LINK = link("k3jq7abcdz2m5x6z", "abc123def456ghi789jkm")

private fun link(shareId: String, fileId: String) =
    checkNotNull(ShareLinks.create(SyncProviderId.DROPBOX, SharedLinkKind.SETLIST, shareId, listOf(fileId, "a1b2c3d4e5f6g7h8i9j0k1l2m"), "Summer"))

internal fun List<SharedLink.CloudCopy>.document() = FollowedLinksDocument(entries = map(FollowedLinksDocument.Entry::of))

/** The links alone, as a device's preferences hold them; [open] is what its screen shows a song of. */
internal class FakeFollowedRepository(private val preferences: FakeUserPreferencesRepository) : FollowedRepository {

    var open = emptySet<SharedLink.CloudCopy>()

    val links get() = preferences.current.followedLinks.map { it.link }

    suspend fun follow(link: SharedLink.CloudCopy) =
        preferences.updateUserPreferences { it.copy(followedLinks = it.followedLinks + FollowedLink(link = link, updatedAtEpochMillis = 0)) }

    suspend fun unfollow(link: SharedLink.CloudCopy) = preferences.updateUserPreferences { preferences ->
        preferences.copy(followedLinks = preferences.followedLinks.filterNot { it.link == link })
    }

    override suspend fun settle(added: List<SharedLink.CloudCopy>, removedKeys: Set<String>, settledKeys: Set<String>) {
        val held = removedKeys intersect open.map(FollowedName::keyOf).toSet()
        preferences.updateUserPreferences { preferences ->
            preferences.copy(
                followedLinks = preferences.followedLinks.filterNot { it.key in removedKeys - held } + added.map { FollowedLink(link = it, updatedAtEpochMillis = 0) },
                settledFollowedKeys = settledKeys + held,
            )
        }
    }

    override val followed: Flow<DataState<List<FollowedItem>>> = emptyFlow()
    override suspend fun loadIfNeeded(): List<FollowedItem> = unexpected()
    override suspend fun follow(link: SharedLink.CloudCopy, file: StagedFile): Boolean = unexpected()
    override suspend fun unfollow(key: String): Unit = unexpected()
    override suspend fun check(keys: Set<String>?): Unit = unexpected()
    override suspend fun setOpen(keys: Set<String>): Unit = unexpected()
    override suspend fun loadSongText(name: FollowedName): String? = unexpected()
    override suspend fun loadSetlistDocument(name: FollowedName): String? = unexpected()
    override suspend fun loadLibraryFile(fileName: String): ByteArray? = unexpected()
    override suspend fun stageCopy(key: String): StagedFile? = unexpected()
    override suspend fun writeCopy(key: String, sink: ExportSink): Boolean = unexpected()

    private fun unexpected(): Nothing = throw NotImplementedError("Not expected to be called by this test.")
}
