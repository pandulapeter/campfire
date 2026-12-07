/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalTime::class)

package com.pandulapeter.campfire.data.source.remote.implementation.googleDrive

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.library.SyncCollections
import com.pandulapeter.campfire.data.model.sync.SyncProviderId
import com.pandulapeter.campfire.data.source.remote.implementation.auth.SyncCredentialsStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * Finds the library's folders at the start of every listing, makes those that are missing, and merges duplicates.
 *
 * Layout: a visible `Campfire` folder in My Drive, marked `appProperties.campfire = library`, holding one folder per
 * collection (named and marked by its id), `shared` for the shared copies, and the folder documents. Folders are
 * found by their mark, so one the user renamed or moved is still found; two ways, since neither is promised to be
 * current: the ids stored with the credentials, each confirmed by id, and a search by the mark followed by a listing of
 * each library found. A trashed library is no library: a new one is made, its empty listing makes the engine ask before
 * following, and the old one, restored, is a duplicate.
 *
 * Duplicates (two devices connecting to an empty Drive at once, a search that missed a new folder) are one folder: all
 * are read, the oldest is written into, and [tidy] moves the others' children into it and trashes one only once it is
 * empty and a day old, so a device still writing into it under an id it found before the merge is still read meanwhile.
 */
internal class DriveFolders(
    private val requests: DriveRequests,
    private val ids: DriveIds,
    private val credentialsStore: SyncCredentialsStore,
    private val providerId: SyncProviderId,
    collections: SyncCollections,
    private val logger: Logger,
) {

    private val roles = collections.map { DriveRole.Collection(it) } + DriveRole.Shared

    suspend fun find(): DriveLibrary = coroutineScope {
        val stored = storedIds()
        val confirmed = stored.map { (role, id) -> async { requests.get(id)?.takeIf { it.isLiveFolder && it.mark == markOf(role) }?.let { role to it } } }
        val searched = async { requests.foldersMarked(LIBRARY_MARK) }
        val found = confirmed.awaitAll().filterNotNull()
        var libraries = (found.filter { it.first == DriveRole.Documents }.map { it.second } + searched.await()).distinctBy { it.id }
        if (libraries.isEmpty()) {
            libraries = listOf(requests.createFolder(id = ids.next(), name = LIBRARY_NAME, parentId = null, mark = LIBRARY_MARK))
        }
        val libraryChildren = libraries.map { library -> async { requests.children(library.id, trashed = false) } }.awaitAll().flatten()
        val folders = mutableMapOf<DriveRole, List<DriveFileResource>>(DriveRole.Documents to libraries.sortedWith(CREATION_ORDER))
        roles.forEach { role ->
            val ofRole = (found.filter { it.first == role }.map { it.second } + libraryChildren.filter { it.isLiveFolder && it.mark == markOf(role) })
                .distinctBy { it.id }
            folders[role] = ofRole.ifEmpty {
                listOf(requests.createFolder(id = ids.next(), name = markOf(role), parentId = folders.getValue(DriveRole.Documents).first().id, mark = markOf(role)))
            }.sortedWith(CREATION_ORDER)
        }
        DriveLibrary(folders = folders, documents = libraryChildren.filterNot { it.isFolder }).also { store(it) }
    }

    /**
     * Moves the children of every duplicate of a role into its oldest folder ([children] are the duplicates' listings, by
     * folder id), and trashes a duplicate that held nothing once it is a day old. A library's duplicates hand over their
     * documents only: their collection folders are each role's duplicates, merged by role. Best effort, and logged: what
     * fails is tried again by the next listing, and the duplicates are read meanwhile.
     */
    suspend fun tidy(library: DriveLibrary, children: Map<String, List<DriveFileResource>>) {
        library.folders.forEach { (role, folders) ->
            val target = folders.first()
            folders.drop(1).forEach { duplicate ->
                try {
                    val held = children[duplicate.id].orEmpty().filter { role != DriveRole.Documents || !it.isFolder }
                    held.forEach { child -> requests.update(id = child.id, addParent = target.id, removeParent = duplicate.id) }
                    val isEmpty = children[duplicate.id].orEmpty().all { it in held }
                    if (isEmpty && duplicate.isOlderThan(DUPLICATE_GRACE)) requests.update(id = duplicate.id, trashed = true)
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: Exception) {
                    logger.log("Could not merge a duplicate Google Drive folder: ${exception.message}")
                }
            }
        }
    }

    private suspend fun storedIds(): List<Pair<DriveRole, String>> {
        val extras = credentialsStore.load()?.takeIf { it.providerId == providerId.id }?.extras.orEmpty()
        return (listOf(DriveRole.Documents) + roles).mapNotNull { role -> extras[EXTRAS_PREFIX + markOf(role)]?.let { role to it } }
    }

    /** The folders written into, kept for the next look; nothing is stored for credentials gone meanwhile. */
    private suspend fun store(library: DriveLibrary) {
        val ids = library.folders.map { (role, _) -> EXTRAS_PREFIX + markOf(role) to library.target(role).id }.toMap()
        credentialsStore.update { current ->
            val updated = current?.takeIf { it.providerId == providerId.id && it.extras + ids != it.extras }?.let { it.copy(extras = it.extras + ids) }
            (updated ?: current) to Unit
        }
    }

    private fun markOf(role: DriveRole) = when (role) {
        is DriveRole.Collection -> role.collection.id
        DriveRole.Documents -> LIBRARY_MARK
        DriveRole.Shared -> SHARED_MARK
    }

    private val DriveFileResource.isLiveFolder get() = isFolder && !trashed

    private val DriveFileResource.mark get() = appProperties[DriveRequests.CAMPFIRE_MARK]

    private fun DriveFileResource.isOlderThan(age: kotlin.time.Duration) =
        runCatching { Instant.parse(createdTime) }.getOrNull()?.let { Clock.System.now() - it > age } == true

    companion object {
        const val LIBRARY_NAME = "Campfire"
        const val LIBRARY_MARK = "library"
        const val SHARED_MARK = "shared"
        const val EXTRAS_PREFIX = "googleDrive.folder."
        val DUPLICATE_GRACE = 1.days
        val CREATION_ORDER = compareBy<DriveFileResource>({ it.createdTime }, { it.id })
    }
}
