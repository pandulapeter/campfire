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
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlin.time.Duration.Companion.days
import kotlin.time.ExperimentalTime
import kotlin.time.Instant

/**
 * Finds the library's folders at the start of every listing, makes those that are missing, and merges duplicates.
 *
 * Layout: a visible `Campfire Sync` folder in My Drive (the name of Dropbox's app folder too), marked
 * `appProperties.campfire = library`, holding one folder per collection (named and marked by its id), `shared` for the
 * shared copies, and the folder documents. Folders are found by their mark, so one the user renamed or moved is still
 * found; two ways, since neither is promised to be current: the ids stored with the credentials, each confirmed by id
 * unless the libraries' listing shows it, and a search by the mark followed by a listing of each library found (a collection's folder neither finds, one moved
 * out of the library, is searched by its mark too before one is made). A trashed library is no library: a new one is
 * made, its empty listing makes the engine ask before following, and the old one, restored, is a duplicate.
 *
 * Duplicates (two devices connecting to an empty Drive at once, a search that missed a new folder) are one folder: all
 * are read, the oldest is written into, and [tidy] moves the others' children into it and trashes one only once it is
 * empty and a day older than the newest file in the library, so a device still writing into it under an id it found
 * before the merge is still read meanwhile.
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

    /**
     * The id each role's folder is made under, kept until a folder made under it is gone: a run's listing and a folder
     * document's read both find the folders on a fresh connection, and two looks at once on an empty Drive would each
     * make a library. Under one id the second create meets a 409, which reads the first one's folder. Not a lock held over
     * the requests, which a look started from inside another of this device's requests would wait on for ever.
     */
    private val reserved = mutableMapOf<DriveRole, String>()
    private val reservedMutex = Mutex()

    /** Forgets the reserved ids, which Drive generated for the account before. */
    suspend fun forget() = reservedMutex.withLock { reserved.clear() }

    suspend fun find(): DriveLibrary = coroutineScope {
        val stored = storedIds()
        val confirmedLibrary = stored.filter { it.first == DriveRole.Documents }.map { (role, id) -> async { confirmed(role, id) } }
        val searched = async { requests.foldersMarked(LIBRARY_MARK) }
        var libraries = (confirmedLibrary.awaitAll().filterNotNull().map { it.second } + searched.await()).distinctBy { it.id }
        if (libraries.isEmpty()) {
            libraries = listOf(createFolder(DriveRole.Documents, name = LIBRARY_NAME, parentId = null))
        }
        val libraryChildren = libraries.map { library -> async { requests.children(library.id, trashed = false) } }.awaitAll().flatten()
        // A stored folder the libraries' listing shows needs no request of its own: only one it lacks (moved out of the
        // library, or a new folder a listing missed) is asked by id.
        val listed = libraryChildren.mapTo(mutableSetOf()) { it.id }
        val found = stored.filter { (role, id) -> role != DriveRole.Documents && id !in listed }
            .map { (role, id) -> async { confirmed(role, id) } }
            .awaitAll()
            .filterNotNull()
        val folders = mutableMapOf<DriveRole, List<DriveFileResource>>(DriveRole.Documents to libraries.sortedWith(CREATION_ORDER))
        roles.map { role ->
            async {
                // A folder the user moved out of the library is still the role's: searched by its mark before one is made,
                // or a device without its id would make another and sync without what it holds, and [tidy] moves it back.
                role to (found.filter { it.first == role }.map { it.second } + libraryChildren.filter { it.isLiveFolder && it.mark == markOf(role) })
                    .distinctBy { it.id }
                    .ifEmpty { requests.foldersMarked(markOf(role)) }
            }
        }.awaitAll().forEach { (role, ofRole) ->
            folders[role] = ofRole.ifEmpty {
                listOf(createFolder(role, name = markOf(role), parentId = folders.getValue(DriveRole.Documents).first().id))
            }.sortedWith(CREATION_ORDER)
        }
        DriveLibrary(folders = folders, documents = libraryChildren.filterNot { it.isFolder }).also { store(it) }
    }

    /** The folder stored for [role] under [id], where Drive still holds it live and marked as the role's. */
    private suspend fun confirmed(role: DriveRole, id: String) = requests.get(id)?.takeIf { it.isLiveFolder && it.mark == markOf(role) }?.let { role to it }

    /**
     * Moves the children of every duplicate of a role into its oldest folder ([children] are the duplicates' listings, by
     * folder id), and a collection's folder that is written into but is not in the library written into back into it:
     * one left in a duplicate library, or that library would never empty, and one the user moved elsewhere, which a
     * device finds only by its mark. A library's duplicates hand over their documents only: their collection folders are
     * each role's duplicates, merged by role. A few changes at once, as deletions go.
     *
     * A duplicate is trashed only where this listing already showed it empty (so never in the pass that moves its
     * children out), where nothing is live in it when asked again just before, and once [newest], the latest creation
     * time this listing saw, is a day past its own: Drive's times decide, never this device's clock, and a device still
     * writing into it under an id it found before the merge has a day to be read meanwhile. Best effort, and logged: what
     * fails is tried again by the next listing, and the duplicates are read meanwhile.
     */
    suspend fun tidy(library: DriveLibrary, children: Map<String, List<DriveFileResource>>, newest: String) = coroutineScope {
        val permits = Semaphore(PARALLEL_CHANGES)
        val libraryTarget = library.target(DriveRole.Documents)
        val moves = library.folders.flatMap { (role, folders) ->
            val target = folders.first()
            val fromDuplicates = folders.drop(1).flatMap { duplicate ->
                children[duplicate.id].orEmpty().filter { role != DriveRole.Documents || !it.isFolder }.map { Move(id = it.id, from = duplicate.id, to = target.id) }
            }
            val outOfLibrary = if (role == DriveRole.Documents || libraryTarget.id in target.parents) {
                emptyList()
            } else {
                listOf(Move(id = target.id, from = target.parents.joinToString(",").ifEmpty { null }, to = libraryTarget.id))
            }
            fromDuplicates + outOfLibrary
        }
        moves.map { move ->
            async { permits.withPermit { bestEffort { requests.update(id = move.id, addParent = move.to, removeParent = move.from) } } }
        }.awaitAll()
        val emptyDuplicates = library.folders.values.flatMap { it.drop(1) }.filter { children[it.id].orEmpty().isEmpty() && it.isADayBefore(newest) }
        emptyDuplicates.map { duplicate ->
            async {
                permits.withPermit {
                    bestEffort { if (requests.children(duplicate.id, trashed = false).isEmpty()) requests.update(id = duplicate.id, trashed = true) }
                }
            }
        }.awaitAll()
    }

    private suspend fun bestEffort(change: suspend () -> Unit) = try {
        change()
    } catch (exception: CancellationException) {
        throw exception
    } catch (exception: Exception) {
        logger.log("Could not merge a duplicate Google Drive folder: ${exception.message}")
    }

    private class Move(val id: String, val from: String?, val to: String)

    private suspend fun createFolder(role: DriveRole, name: String, parentId: String?): DriveFileResource {
        val id = reservedId(role)
        val made = try {
            requests.createFolder(id = id, name = name, parentId = parentId, mark = markOf(role))
        } catch (exception: DriveApiException) {
            // The id names a folder made before and deleted for good since (the user emptying Drive's trash): Drive
            // refuses a spent id with a 400 rather than the 409 (measured), and would refuse it on every later look.
            if (exception.statusCode != HttpStatusCode.BadRequest.value || exception.reason != INVALID_VALUE) throw exception
            null
        }
        if (made?.isLiveFolder == true) return made
        // Either way, or the id naming a folder made before and trashed since, read back by the 409, the new one takes
        // a new id.
        reservedMutex.withLock { if (reserved[role] == id) reserved.remove(role) }
        return requests.createFolder(id = reservedId(role), name = name, parentId = parentId, mark = markOf(role))
    }

    private suspend fun reservedId(role: DriveRole): String {
        reservedMutex.withLock { reserved[role] }?.let { return it }
        val generated = ids.next()
        return reservedMutex.withLock { reserved.getOrPut(role) { generated } }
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

    private fun DriveFileResource.isADayBefore(time: String): Boolean {
        val created = runCatching { Instant.parse(createdTime) }.getOrNull() ?: return false
        val later = runCatching { Instant.parse(time) }.getOrNull() ?: return false
        return later - created > DUPLICATE_GRACE
    }

    companion object {
        const val LIBRARY_NAME = "Campfire Sync"
        const val LIBRARY_MARK = "library"
        const val SHARED_MARK = "shared"
        const val EXTRAS_PREFIX = "googleDrive.folder."

        /** The `reason` of Drive's 400 for a parameter it refuses, a spent id among them. */
        const val INVALID_VALUE = "invalid"
        val DUPLICATE_GRACE = 1.days

        /** Changes sent at once, as `DriveDeletions` sends its trashes. */
        const val PARALLEL_CHANGES = 6
        val CREATION_ORDER = compareBy<DriveFileResource>({ it.createdTime }, { it.id })
    }
}
