/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.api

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.follow.FollowedItem
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.importing.StagedFile
import com.pandulapeter.campfire.data.model.library.ExportSink
import com.pandulapeter.campfire.data.model.share.SharedLink
import kotlinx.coroutines.flow.Flow

/**
 * The shared links followed on this device and what they hold, kept apart from the library. Nothing here throws but a
 * cancellation, and nothing is asked of the network but by [check].
 */
interface FollowedRepository {

    /**
     * In the order they were followed; [DataState.Loading] until they were read, which the first collection after the
     * preferences were starts by itself. Preferences that cannot be read name no link, so that nothing waits for them.
     */
    val followed: Flow<DataState<List<FollowedItem>>>

    /** Reads the followed links once, putting in place what waited for a restart; empty where the preferences cannot be read. */
    suspend fun loadIfNeeded(): List<FollowedItem>

    /** Follows [link], whose downloaded copy is [file], which stays the caller's. False where it cannot be kept. */
    suspend fun follow(link: SharedLink.CloudCopy, file: StagedFile): Boolean

    /** Forgets the link of [key] and deletes its content. */
    suspend fun unfollow(key: String)

    /**
     * Takes what sync settled with the user's other devices in one change: follows [added], whose content the next [check]
     * downloads, unfollows [removedKeys], and remembers [settledKeys] (`UserPreferences.settledFollowedKeys`). A link being
     * read stays until a later settle finds it closed, and counts as settled so that it is not followed anew elsewhere.
     */
    suspend fun settle(added: List<SharedLink.CloudCopy>, removedKeys: Set<String>, settledKeys: Set<String>)

    /**
     * Asks whether the links of [keys], or every one for null, have changed, and takes the versions that have. A link asked
     * less than a minute ago is passed over, and so is one found gone less than a day ago.
     */
    suspend fun check(keys: Set<String>? = null)

    /**
     * Says which links are being read on screen: a new version of one waits, and is put in place once it is not among
     * [keys] anymore.
     */
    suspend fun setOpen(keys: Set<String>)

    suspend fun loadSongText(name: FollowedName): String?

    /** The stored document of the followed setlist [name], as its copy holds it, or null where it cannot be read. */
    suspend fun loadSetlistDocument(name: FollowedName): String?

    /** The picture or attachment [fileName] (a content name) from any followed link that carries it, or null. */
    suspend fun loadLibraryFile(fileName: String): ByteArray?

    /** The copy of [key] staged for an import, or null where it is not there; the caller settles its staging request. */
    suspend fun stageCopy(key: String): StagedFile?

    /** Writes the zip of [key]'s copy into [sink]; false where it is not there or could not be written whole. */
    suspend fun writeCopy(key: String, sink: ExportSink): Boolean
}
