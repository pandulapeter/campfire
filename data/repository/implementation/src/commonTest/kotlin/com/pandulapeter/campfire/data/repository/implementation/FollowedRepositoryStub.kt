/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.repository.implementation

import com.pandulapeter.campfire.data.model.DataState
import com.pandulapeter.campfire.data.model.follow.FollowedItem
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.importing.StagedFile
import com.pandulapeter.campfire.data.model.library.ExportSink
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.data.repository.api.FollowedRepository
import kotlinx.coroutines.flow.MutableStateFlow

/** What is followed, for a repository that only lists it. */
internal class FollowedRepositoryStub(override val followed: MutableStateFlow<DataState<List<FollowedItem>>>) : FollowedRepository {
    override suspend fun loadIfNeeded(): List<FollowedItem> = throw UnsupportedOperationException()
    override suspend fun follow(link: SharedLink.CloudCopy, file: StagedFile): Boolean = throw UnsupportedOperationException()
    override suspend fun unfollow(key: String) = throw UnsupportedOperationException()
    override suspend fun settle(added: List<SharedLink.CloudCopy>, removedKeys: Set<String>, settledKeys: Set<String>): Unit = throw UnsupportedOperationException()
    override suspend fun check(keys: Set<String>?) = throw UnsupportedOperationException()
    override suspend fun setOpen(keys: Set<String>) = throw UnsupportedOperationException()
    override suspend fun loadSongText(name: FollowedName): String? = throw UnsupportedOperationException()
    override suspend fun loadSetlistDocument(name: FollowedName): String? = throw UnsupportedOperationException()
    override suspend fun loadLibraryFile(fileName: String): ByteArray? = throw UnsupportedOperationException()
    override suspend fun stageCopy(key: String): StagedFile? = throw UnsupportedOperationException()
    override suspend fun writeCopy(key: String, sink: ExportSink): Boolean = throw UnsupportedOperationException()
}
