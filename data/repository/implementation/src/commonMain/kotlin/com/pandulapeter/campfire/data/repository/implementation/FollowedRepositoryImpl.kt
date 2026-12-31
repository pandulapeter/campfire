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
import com.pandulapeter.campfire.data.model.follow.FollowedBundle
import com.pandulapeter.campfire.data.model.follow.FollowedItem
import com.pandulapeter.campfire.data.model.follow.FollowedLink
import com.pandulapeter.campfire.data.model.follow.FollowedName
import com.pandulapeter.campfire.data.model.follow.SharedCopyCheck
import com.pandulapeter.campfire.data.model.importing.ImportDownload
import com.pandulapeter.campfire.data.model.importing.ImportLimits
import com.pandulapeter.campfire.data.model.importing.StagedFile
import com.pandulapeter.campfire.data.model.library.ExportSink
import com.pandulapeter.campfire.data.model.recovering
import com.pandulapeter.campfire.data.model.share.SharedLink
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.repository.api.FollowedRepository
import com.pandulapeter.campfire.data.repository.api.ImportDownloadRepository
import com.pandulapeter.campfire.data.repository.api.ImportStagingRepository
import com.pandulapeter.campfire.data.repository.api.UserPreferencesRepository
import com.pandulapeter.campfire.data.repository.implementation.base.RepositoryEnvironment
import com.pandulapeter.campfire.data.source.local.api.FollowedLocalSource
import com.pandulapeter.campfire.data.source.local.api.FollowedTake
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.koin.core.annotation.Single
import kotlin.time.ExperimentalTime

/**
 * The list of links is a preference of this device and the content a file per link, so one may be there without the other:
 * a link without its file downloads it at its next check, and a file no link names goes at launch, only once the
 * preferences were read.
 */
@OptIn(ExperimentalTime::class)
@Single
internal class FollowedRepositoryImpl(
    private val followedLocalSource: FollowedLocalSource,
    private val importDownloadRepository: ImportDownloadRepository,
    private val importStagingRepository: ImportStagingRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
    environment: RepositoryEnvironment,
) : FollowedRepository {

    private val clock = environment.clock
    private val logger = environment.logger

    /** Held while a link's record, file, and [bundles] change together, never across a request. */
    private val changes = Mutex()

    /** What each link's copy in place holds, null until they were all read. */
    private val bundles = MutableStateFlow<Map<String, FollowedBundle>?>(null)

    private val openKeys = MutableStateFlow(emptySet<String>())

    /** When each link was last asked about, and which were downloaded again for a version this Campfire once could not read: this process's only. */
    private val checkedAt = MutableStateFlow(emptyMap<String, Long>())
    private val retriedKeys = MutableStateFlow(emptySet<String>())
    private val runningKeys = MutableStateFlow(emptySet<String>())

    /** The version last refused of each link: where no copy is kept, only this tells it from content that went missing. */
    private val refusedVersions = MutableStateFlow(emptyMap<String, String>())

    override val followed: Flow<DataState<List<FollowedItem>>> = combine(userPreferencesRepository.userPreferences, bundles) { preferences, bundles ->
        if (bundles == null && preferences !is DataState.Failure) {
            // Preferences that could not be read at launch may be by now, with nobody left to ask for the links.
            if (preferences is DataState.Idle) loadIfNeeded()
            DataState.Loading<List<FollowedItem>>(null)
        } else {
            DataState.Idle(preferences.data?.followedLinks.orEmpty().map { FollowedItem(link = it, bundle = bundles?.get(it.key)) })
        }
    }.distinctUntilChanged()

    override suspend fun loadIfNeeded(): List<FollowedItem> = changes.withLock {
        // Unreadable preferences say nothing of the links, so nothing is taken as read and the next call asks again.
        val links = userPreferencesRepository.loadUserPreferencesIfNeeded()?.followedLinks ?: return@withLock emptyList()
        val read = bundles.value ?: links.mapNotNull { link ->
            quietly("read a followed link") {
                if (link.key !in openKeys.value) followedLocalSource.promote(link.key)
                followedLocalSource.load(link.key)
            }?.let { link.key to it }
        }.toMap().also { loaded ->
            bundles.value = loaded
            quietly("remove what no followed link names") { followedLocalSource.deleteAllBut(links.mapTo(mutableSetOf()) { it.key }) }
        }
        links.map { FollowedItem(link = it, bundle = read[it.key]) }
    }

    override suspend fun follow(link: SharedLink.CloudCopy, file: StagedFile): Boolean {
        loadIfNeeded()
        return changes.withLock {
            val key = FollowedName.keyOf(link)
            if (linkOf(key) != null) return@withLock true
            quietly("follow a link") {
                val taken = followedLocalSource.take(key = key, kind = link.kind, file = file, isWaiting = false)
                // The same bytes are a file an unfollowing could not delete.
                val bundle = (taken as? FollowedTake.Taken)?.bundle ?: if (taken == FollowedTake.Same) followedLocalSource.load(key) else null
                if (bundle == null) return@quietly false
                val followed = FollowedLink(link = link, updatedAtEpochMillis = now(), version = keptVersionOf(link, key, answered = null))
                putInPlace(key, bundle)
                userPreferencesRepository.updateUserPreferences { preferences ->
                    preferences.copy(followedLinks = preferences.followedLinks.filterNot { it.key == key } + followed)
                }
                true
            } == true
        }
    }

    override suspend fun unfollow(key: String) = withContext(NonCancellable) {
        changes.withLock {
            userPreferencesRepository.updateUserPreferences { preferences ->
                preferences.copy(followedLinks = preferences.followedLinks.filterNot { it.key == key })
            }
            deleteContentOf(key)
        }
    }

    override suspend fun settle(added: List<SharedLink.CloudCopy>, removedKeys: Set<String>, settledKeys: Set<String>) {
        // What is read first deletes the content no link names, which is never to meet a list half settled.
        loadIfNeeded()
        withContext(NonCancellable) {
            changes.withLock {
                val held = removedKeys.filterTo(mutableSetOf()) { it in openKeys.value }
                val gone = removedKeys - held
                userPreferencesRepository.updateUserPreferences { preferences ->
                    val kept = preferences.followedLinks.filterNot { it.key in gone }
                    val keys = kept.mapTo(mutableSetOf()) { it.key }
                    preferences.copy(
                        followedLinks = kept + added.map { FollowedLink(link = it, updatedAtEpochMillis = now()) }.filter { it.key !in keys },
                        settledFollowedKeys = settledKeys + held,
                    )
                }
                gone.forEach { deleteContentOf(it) }
            }
        }
    }

    private suspend fun deleteContentOf(key: String) {
        bundles.update { it?.minus(key) }
        quietly("delete a followed link") { followedLocalSource.delete(key) }
        checkedAt.update { it - key }
        refusedVersions.update { it - key }
    }

    override suspend fun check(keys: Set<String>?) {
        val due = loadIfNeeded().map { it.link }.filter { (keys == null || it.key in keys) && it.key !in runningKeys.value && isDue(it) }
        val requests = Semaphore(MAX_REQUESTS)
        coroutineScope { due.map { link -> async { requests.withPermit { checkUnlessRunning(link) } } }.awaitAll() }
    }

    private fun isDue(link: FollowedLink): Boolean {
        val now = now()
        // Taken at once, so that two occasions arriving together ask once.
        var isTaken = false
        checkedAt.update { checks ->
            isTaken = link.mayBeCheckedAt(now) && checks[link.key].let { it == null || now - it !in 0 until MIN_CHECK_INTERVAL_MILLIS }
            if (isTaken) checks + (link.key to now) else checks
        }
        return isTaken
    }

    /** A download may take longer than the minute between two checks: the next one then leaves the link to it. */
    private suspend fun checkUnlessRunning(link: FollowedLink) {
        if (link.key in runningKeys.getAndUpdate { it + link.key }) return
        try {
            quietly("check a followed link") { check(link) }
        } finally {
            runningKeys.update { it - link.key }
        }
    }

    private suspend fun check(link: FollowedLink) {
        val end = quietly("read a followed link’s end") { followedLocalSource.endOf(link.key) }
        when (val answer = importDownloadRepository.checkSharedCopy(link.link, endSize = end?.size ?: DEFAULT_END_SIZE)) {
            SharedCopyCheck.Unreachable -> logger.log("A followed link could not be checked.")
            SharedCopyCheck.Gone -> updateLink(link.key) { it.failedAt(now()) }
            is SharedCopyCheck.Version -> {
                val isRetried = link.needsNewerCampfire && link.key !in retriedKeys.value
                val isSettled = end != null || refusedVersions.value[link.key] == answer.value
                if (isSettled && answer.value == link.version && !isRetried) {
                    if (link.failingSinceEpochMillis != null) updateLink(link.key) { it.answered() }
                } else {
                    retriedKeys.update { it + link.key }
                    download(link, answer)
                }
            }
        }
    }

    private suspend fun download(link: FollowedLink, answer: SharedCopyCheck.Version) {
        val download = importDownloadRepository.downloadSharedLink(
            link = link.link,
            maxSizeBytes = ImportLimits.MAX_SHARED_COPY_SIZE + ImportLimits.MAX_SHARED_ATTACHMENTS_SIZE,
            onProgress = { _, _ -> },
        )
        val file = when (download) {
            ImportDownload.Unreachable -> return logger.log("A followed link’s new version could not be downloaded.")
            ImportDownload.Missing -> return updateLink(link.key) { it.failedAt(now()) }
            ImportDownload.TooLarge -> null
            is ImportDownload.File -> download.staged
        }
        try {
            changes.withLock {
                // Unfollowed while its new version was arriving.
                if (linkOf(link.key) == null) return@withLock
                // Whole once it begins, or a screen that let go of the link meanwhile would leave the new version in its file
                // and the one before on every screen, with nothing left to download.
                withContext(NonCancellable) {
                    val isWaiting = link.key in openKeys.value
                    val taken = file?.let { followedLocalSource.take(key = link.key, kind = link.link.kind, file = it, isWaiting = isWaiting) } ?: FollowedTake.Unreadable
                    logger.log("A followed link’s new version: ${taken::class.simpleName}.")
                    val isKept = taken is FollowedTake.Taken || taken == FollowedTake.Same
                    val version = if (isKept) keptVersionOf(link.link, link.key, answered = answer) else answer.value
                    if (!isKept) refusedVersions.update { it + (link.key to answer.value) }
                    if (taken is FollowedTake.Taken && !isWaiting) putInPlace(link.key, taken.bundle)
                    updateLink(link.key) {
                        it.answered().copy(
                            version = version,
                            updatedAtEpochMillis = if (taken is FollowedTake.Taken) now() else it.updatedAtEpochMillis,
                            needsNewerCampfire = taken == FollowedTake.FromNewerVersion,
                        )
                    }
                }
            }
        } finally {
            withContext(NonCancellable) { file?.let { importStagingRepository.deleteRequestsOf(listOf(it)) } }
        }
    }

    /**
     * The version of the copy just kept, which for Dropbox is read from the copy itself: what was answered may be of the
     * version before, replaced between the check and the download, and was made of as much of the end as the old copy's
     * directory took. Null where only the service can name it.
     */
    private suspend fun keptVersionOf(link: SharedLink.CloudCopy, key: String, answered: SharedCopyCheck.Version?) =
        if (link.provider == SyncProviderId.DROPBOX) followedLocalSource.endOf(key)?.version else answered?.value

    override suspend fun setOpen(keys: Set<String>) {
        val closed = openKeys.value - keys
        openKeys.value = keys
        if (closed.isEmpty()) return
        // To its end from here on, the wait for its turn included, as nothing asks for these links' versions again: a
        // version put in place and not shown is not waiting any more, and one read as open is shown by nobody else.
        withContext(NonCancellable) {
            changes.withLock {
                // Not read yet, which puts what waits in place itself.
                if (bundles.value == null) return@withLock
                closed.filterNot { it in openKeys.value }.forEach { key ->
                    quietly("put a followed link’s new version in place") {
                        if (linkOf(key) != null && followedLocalSource.promote(key)) {
                            followedLocalSource.load(key)?.let { putInPlace(key, it) }
                        }
                    }
                }
            }
        }
    }

    /** Before the others were read it is left to [loadIfNeeded]: the file is in place, and one alone would pass for them all. */
    private fun putInPlace(key: String, bundle: FollowedBundle) = bundles.update { it?.plus(key to bundle) }

    override suspend fun loadSongText(name: FollowedName): String? {
        loadIfNeeded()
        return quietly("read a followed song") { followedLocalSource.readSong(name) }
    }

    override suspend fun loadSetlistDocument(name: FollowedName): String? {
        loadIfNeeded()
        return quietly("read a followed setlist") { followedLocalSource.readSetlistDocument(name) }
    }

    override suspend fun loadLibraryFile(fileName: String): ByteArray? = loadIfNeeded()
        .filter { item -> item.bundle?.songs.orEmpty().any { fileName in it.libraryFileNames } }
        .map { it.link.key }
        .firstNotNullOfOrNull { key -> quietly("read a followed song’s file") { followedLocalSource.readLibraryFile(key, fileName) } }

    override suspend fun stageCopy(key: String) = quietly("copy a followed link for an import") { followedLocalSource.stage(key) }

    override suspend fun writeCopy(key: String, sink: ExportSink) = quietly("export a followed link") { followedLocalSource.write(key, sink) } == true

    private suspend fun linkOf(key: String) = userPreferencesRepository.loadUserPreferencesIfNeeded()?.followedLinks?.firstOrNull { it.key == key }

    private suspend fun updateLink(key: String, transform: (FollowedLink) -> FollowedLink) = userPreferencesRepository.updateUserPreferences { preferences ->
        preferences.copy(followedLinks = preferences.followedLinks.map { if (it.key == key) transform(it) else it })
    }

    private fun now() = clock.now().toEpochMilliseconds()

    private suspend fun <T> quietly(action: String, block: suspend () -> T): T? =
        logger.recovering(describe = { "Could not $action: ${it.message}" }, fallback = { null }) { block() }

    private companion object {
        const val MIN_CHECK_INTERVAL_MILLIS = 60_000L
        const val MAX_REQUESTS = 3

        /** How much of a copy's end is asked for where none is kept, whatever the answer then downloading it whole. */
        const val DEFAULT_END_SIZE = 1024
    }
}
