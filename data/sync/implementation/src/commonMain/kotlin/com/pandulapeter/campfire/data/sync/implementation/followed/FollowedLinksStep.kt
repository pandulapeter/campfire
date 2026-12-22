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

import com.pandulapeter.campfire.data.model.library.LibrarySyncSteps
import com.pandulapeter.campfire.data.repository.api.FollowedRepository
import com.pandulapeter.campfire.data.repository.api.UserPreferencesRepository
import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.source.remote.api.sync.SyncFolder
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteSharedFile
import com.pandulapeter.campfire.data.source.remote.api.sync.model.RemoteWriteResult
import com.pandulapeter.campfire.data.sync.implementation.SyncKey
import com.pandulapeter.campfire.data.sync.implementation.downloadFolderDocument
import com.pandulapeter.campfire.data.sync.implementation.SyncIndexEntry
import com.pandulapeter.campfire.data.sync.implementation.scheduling.SyncRunStep
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.koin.core.annotation.Single

/**
 * The links the user follows, kept the same on all of their devices through [FollowedLinksDocument]. What was last settled
 * is kept beside the links themselves (`UserPreferences.settledFollowedKeys`), so that both always change in one write.
 */
@Single
internal class FollowedLinksStep(
    private val followedRepository: FollowedRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val logger: Logger,
) : SyncRunStep {

    override val id = LibrarySyncSteps.FOLLOWED_LINKS

    override val documentNames = setOf(FollowedLinksDocument.FILE_NAME)

    /** A run and the change feed may settle at once. */
    private val settling = Mutex()

    /** The folder's list as this process last left it, by its revision; kept so that most runs download nothing. */
    private var known: Pair<String?, Set<String>>? = null

    override val localChanges: Flow<Unit> = userPreferencesRepository.userPreferences
        .mapNotNull { it.data }
        .map { preferences -> preferences.followedLinks.mapTo(mutableSetOf()) { it.key } to preferences.settledFollowedKeys }
        .distinctUntilChanged()
        .filter { (followed, settled) -> followed != settled }
        .map { }

    override suspend fun run(
        folder: SyncFolder,
        index: Map<SyncKey, SyncIndexEntry>,
        documentRevisions: Map<String, String>,
        sharedFiles: List<RemoteSharedFile>,
    ) = settling.withLock {
        val revision = documentRevisions[FollowedLinksDocument.FILE_NAME]
        val preferences = userPreferencesRepository.loadUserPreferencesIfNeeded() ?: return@withLock false
        val keys = preferences.followedLinks.mapTo(mutableSetOf()) { it.key }
        val isInStep = keys == preferences.settledFollowedKeys && if (revision == null) keys.isEmpty() else known == revision to keys
        isInStep || settle(folder)
    }

    override suspend fun onDocumentChanged(folder: SyncFolder) {
        settling.withLock { settle(folder) }
    }

    /** The links stay followed here: connecting again, to whichever account, brings the two lists together. */
    override suspend fun forget() = settling.withLock {
        known = null
        userPreferencesRepository.updateUserPreferences { it.copy(settledFollowedKeys = emptySet()) }
    }

    private suspend fun settle(folder: SyncFolder): Boolean {
        repeat(MAX_ATTEMPTS) {
            val preferences = userPreferencesRepository.loadUserPreferencesIfNeeded() ?: return false
            val remote = folder.downloadFolderDocument(FollowedLinksDocument.FILE_NAME)
            val document = when (val decoded = remote?.let { FollowedLinksDocument.decode(it.bytes.decodeToString()) }) {
                is FollowedLinksDocument.Decoded.Readable -> decoded.document
                FollowedLinksDocument.Decoded.FromNewerVersion -> {
                    logger.log("Sync: the followed links are of a newer version, left alone")
                    return true
                }

                FollowedLinksDocument.Decoded.Unreadable, null -> null
            }
            val merge = FollowedLinksMerge.of(remote = document, followed = preferences.followedLinks.map { it.link }, settledKeys = preferences.settledFollowedKeys)
            val revision = if (merge.document == (document ?: FollowedLinksDocument())) {
                remote?.revision
            } else {
                when (val written = folder.uploadDocument(FollowedLinksDocument.FILE_NAME, merge.document.encode().encodeToByteArray(), remote?.revision)) {
                    is RemoteWriteResult.Written -> written.revision
                    RemoteWriteResult.Conflict -> return@repeat
                }
            }
            val keys = merge.document.keys
            followedRepository.settle(added = merge.added, removedKeys = merge.removedKeys, settledKeys = keys)
            known = revision to keys
            logger.log("Sync: followed links settled (${keys.size} links, ${merge.added.size} new here, ${merge.removedKeys.size} unfollowed elsewhere)")
            return true
        }
        logger.log("Sync: the followed links kept changing under a settle")
        return false
    }

    private companion object {
        const val MAX_ATTEMPTS = 3
    }
}
