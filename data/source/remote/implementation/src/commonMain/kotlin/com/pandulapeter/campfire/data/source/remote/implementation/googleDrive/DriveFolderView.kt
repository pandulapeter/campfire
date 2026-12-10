/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.data.source.remote.implementation.googleDrive

import com.pandulapeter.campfire.data.model.Logger
import com.pandulapeter.campfire.data.model.library.LibraryFiles
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit

/**
 * The folder as this process last read it, and how it is read: every role's folders listed one parent at a time (never
 * an `or` of parents, which Drive has answered with nothing), this process's own writes laid over that
 * ([DriveOverlay]), and [DriveListing]'s unique names, its repairs made best effort. The names are kept, by their folded
 * form, for the calls that address a file by name; a role never read is read on its own when one asks.
 */
internal class DriveFolderView(
    private val requests: DriveRequests,
    private val folders: DriveFolders,
    private val overlay: DriveOverlay,
    private val merger: DriveDocumentMerger,
    private val logger: Logger,
) {

    private val mutex = Mutex()
    private var library: DriveLibrary? = null
    private val named = mutableMapOf<DriveRole, MutableMap<String, DriveFile>>()

    /**
     * Per folder document with a merge, by its folded name, the other live versions the last look at the documents kept
     * apart from the one listed, which no listing has merged into it yet ([versionsApart]).
     */
    private var apart = emptyMap<String, List<String>>()

    /**
     * Every file this process has listed or written, kept after it is gone: Drive reports a file deleted for good by its id
     * alone, and the change feed has to tell a library file's deletion from a shared copy's.
     */
    private val seen = mutableMapOf<String, Pair<DriveRole, String>>()

    /** The whole folder, every role resolved, with the folders it was found in. */
    suspend fun list(): Listed = coroutineScope {
        val found = folders.find()
        val folderChildren = found.folders.filterKeys { it != DriveRole.Documents }.values.flatten()
            .map { folder -> async { folder.id to requests.children(folder.id, trashed = false) } }.awaitAll().toMap()
        // A library's own children are its documents and its collection folders: one holding either is not empty.
        val libraryChildren = found.folderIds(DriveRole.Documents).associateWith { libraryId ->
            (found.documents + found.folders.filterKeys { it != DriveRole.Documents }.values.flatten()).filter { libraryId in it.parents }
        }
        val newest = (found.folders.values.flatten() + found.documents + folderChildren.values.flatten()).maxOf { it.createdTime }
        folders.tidy(found, folderChildren + libraryChildren, newest)
        val children = found.folders.mapValues { (role, roleFolders) ->
            if (role == DriveRole.Documents) found.documents else roleFolders.flatMap { folderChildren[it.id].orEmpty() }
        }
        val resolved = resolve(found, children, isMerging = true)
        val listed = resolved.files
        mutex.withLock {
            library = found
            named.clear()
            apart = resolved.apart
            listed.forEach { (role, files) -> remember(role, files.associateByTo(mutableMapOf()) { LibraryFiles.identityKey(it.name) }) }
        }
        Listed(library = found, files = listed)
    }

    /**
     * Forgets the folders, the names, the ids seen, the overlay, and the folder ids reserved, for a connection made or ended: kept, a call before
     * the next listing would address the previous account's files by their ids.
     */
    suspend fun forget() {
        mutex.withLock {
            library = null
            named.clear()
            apart = emptyMap()
            seen.clear()
        }
        overlay.forget()
        folders.forget()
    }

    /** The folders the last look found, looking now where none has. */
    suspend fun library(): DriveLibrary = mutex.withLock { library } ?: list().library

    /** The file listed under [name] in [role], by its folded form; a role this process never read is read first. */
    suspend fun fileNamed(role: DriveRole, name: String): DriveFile? {
        val key = LibraryFiles.identityKey(name)
        // Read under the lock: transfers running at once change the names as they write.
        val known = mutex.withLock { named[role]?.let { files -> files[key] to true } }
        return if (known != null) known.first else listRole(role)[key]
    }

    /** Re-reads one role alone: a document's writer looks again with it. The names as read, a copy of this process's. */
    suspend fun listRole(role: DriveRole): Map<String, DriveFile> = look(role).files

    /**
     * Re-reads the documents alone, as [listRole] does, answering with the names the versions this look kept apart
     * ([versionsApart]): taken from the same look, which a listing finishing meanwhile cannot change.
     */
    suspend fun lookAtDocuments(): RoleLook = look(DriveRole.Documents)

    private suspend fun look(role: DriveRole): RoleLook {
        val found = library()
        val raw = if (role == DriveRole.Documents) {
            found.folderIds(DriveRole.Documents).flatMap { requests.children(it, trashed = false) }.filterNot { it.isFolder }
        } else {
            found.folderIds(role).flatMap { requests.children(it, trashed = false) }
        }
        // No merge here: a writer looking again must first withdraw a version that lost a race (DriveUploads), which a merge
        // would otherwise take in.
        val resolved = resolve(found, mapOf(role to raw), isMerging = false)
        val files = resolved.files.getValue(role).associateByTo(mutableMapOf()) { LibraryFiles.identityKey(it.name) }
        mutex.withLock {
            remember(role, files)
            if (role == DriveRole.Documents) apart = resolved.apart
        }
        return RoleLook(files = files.toMap(), apart = if (role == DriveRole.Documents) resolved.apart else emptyMap())
    }

    /**
     * The other live versions of the folder document [name] the last look at the documents found beside the one it
     * listed, each holding what that one may lack: two lineages of a document with a merge, which only a full [list]
     * merges. Empty where it found the one, or where the document has no merge.
     */
    suspend fun versionsApart(name: String): List<String> = mutex.withLock { apart[LibraryFiles.identityKey(name)].orEmpty() }

    /** The role and name a listing or a write of this process last knew the file [id] under, gone since or not. */
    suspend fun knownFile(id: String): Pair<DriveRole, String>? = mutex.withLock {
        seen[id]
    }

    /** Every file this process has listed or written under [name] in [role], gone since or not. */
    suspend fun idsSeen(role: DriveRole, name: String): List<String> = mutex.withLock {
        seen.filterValues { (seenRole, seenName) -> seenRole == role && LibraryFiles.isSameLibraryName(seenName, name) }.keys.toList()
    }

    /** The id the name leads to in [role] as this process last listed or wrote it, without a request. */
    suspend fun namedId(role: DriveRole, name: String): String? = mutex.withLock { named[role]?.get(LibraryFiles.identityKey(name))?.id }

    /**
     * A newer version of a listed file, reached by following its versions: the name leads to it from now on, under the
     * name it was listed by, where it still led to [from].
     */
    suspend fun followed(role: DriveRole, from: String, to: DriveFile) = mutex.withLock {
        val names = named[role] ?: return@withLock
        val (key, listed) = names.entries.firstOrNull { it.value.id == from } ?: return@withLock
        names[key] = to.copy(name = listed.name)
        seen[to.id] = role to listed.name
    }

    /** What this process wrote, at once in the names and in the overlay. */
    suspend fun written(role: DriveRole, file: DriveFile) {
        overlay.written(role, file)
        mutex.withLock {
            named[role]?.set(LibraryFiles.identityKey(file.name), file)
            seen[file.id] = role to file.name
        }
    }

    private fun remember(role: DriveRole, files: MutableMap<String, DriveFile>) {
        named[role] = files
        files.values.forEach { seen[it.id] = role to it.name }
    }

    /** What this process trashed, at once in the names (where the name still led to it) and in the overlay. */
    suspend fun trashed(role: DriveRole, id: String) {
        overlay.trashed(role, id)
        mutex.withLock { named[role]?.values?.removeAll { it.id == id } }
    }

    private suspend fun resolve(found: DriveLibrary, children: Map<DriveRole, List<DriveFileResource>>, isMerging: Boolean): Resolved {
        val files = children.mapValues { (_, resources) -> resources.mapNotNull { it.toDriveFile() }.associateByTo(LinkedHashMap()) { it.id } }
        // A few at once, here and for the repeated names below: a run's writes of the last ten minutes may be hundreds.
        val permits = Semaphore(DriveFolders.PARALLEL_CHANGES)
        val recent = overlay.recent().filter { it.role in files }
        val overlaid = coroutineScope {
            recent.map { entry ->
                async {
                    val listed = files.getValue(entry.role)[entry.id]
                    when {
                        entry.written == null -> Overlaid(file = null)
                        listed == null || listed.headRevisionId != entry.written.headRevisionId || listed.name != entry.written.name -> {
                            val current = permits.withPermit { requests.get(entry.id) }
                            Overlaid(current?.takeIf { !it.trashed && it.parents.any { parent -> parent in found.folderIds(entry.role) } }?.toDriveFile())
                        }
                        else -> null
                    }
                }
            }.awaitAll()
        }
        recent.zip(overlaid).forEach { (entry, outcome) ->
            val roleFiles = files.getValue(entry.role)
            val file = outcome?.file
            when {
                outcome == null -> Unit
                file == null -> roleFiles.remove(entry.id)
                else -> roleFiles[entry.id] = file
            }
        }
        // A name listed more than once may be a file trashed seconds ago that the listing still shows as it was (S6),
        // which would keep the name from the version that stands, or number that one aside for good: each is asked by id.
        // Two devices that connected with one library list every name twice. A file a deletion marked is left out whether it
        // is live or not, so it is not asked about: a restored folder holds hundreds.
        files.forEach { (role, roleFiles) ->
            val repeated = roleFiles.values.filterNot { it.isDeleted }.groupBy { LibraryFiles.identityKey(it.name) }.values.filter { it.size > 1 }.flatten()
            val confirmed = coroutineScope {
                repeated.map { listed ->
                    async {
                        val current = permits.withPermit { requests.get(listed.id) }
                        listed.id to current?.takeIf { !it.trashed && it.parents.any { parent -> parent in found.folderIds(role) } }?.toDriveFile()
                    }
                }.awaitAll()
            }
            confirmed.forEach { (id, current) -> if (current == null) roleFiles.remove(id) else roleFiles[id] = current }
        }
        val libraries = found.folders[DriveRole.Documents].orEmpty()
        val superseded = supersededTrashed(files.values.flatMap { it.values })
        val resolution = DriveListing.resolve(
            children = files.mapValues { it.value.values.toList() },
            supersededTrashed = superseded.trashed,
            deletedTrashed = superseded.deleted,
            newestLibraryCreated = libraries.takeIf { it.size > 1 }?.maxOf { it.createdTime },
            mergedNames = merger.mergedNames,
        )
        val roles = files.flatMap { (role, roleFiles) -> roleFiles.keys.map { it to role } }.toMap()
        repair(resolution.repairs.filter { isMerging || it !is DriveRepair.Merge }, roles, found)
        // Kept apart whether or not this look merges them: a merge written stands only once a later listing finds it kept.
        val documentKeys = resolution.listed[DriveRole.Documents].orEmpty().associate { it.file.id to LibraryFiles.identityKey(it.name) }
        return Resolved(
            files = resolution.listed.mapValues { (_, listed) -> listed.map { it.file.copy(name = it.name) } },
            apart = resolution.repairs.filterIsInstance<DriveRepair.Merge>().mapNotNull { merge -> documentKeys[merge.id]?.let { it to merge.others } }.toMap(),
        )
    }

    /** What a write of this process's makes of the listing: the file as it is now, or null where it is no longer there. */
    private class Overlaid(val file: DriveFile?)

    private class Resolved(
        val files: Map<DriveRole, List<DriveFile>>,
        val apart: Map<String, List<String>>,
    )

    /**
     * The trashed versions between a live file carrying `supersededBy` and the live file its chain leads to, asked by id
     * where the listing does not show its replacement live: a version the user took back out of the trash whose
     * replacement was edited since ([DriveListing]), or one a restored folder brought back whose deleted head a repair
     * has put back into the trash already. Costs a request per listing for each version restored by hand whose chain
     * leads to nothing live, which stays an ordinary file.
     */
    private suspend fun supersededTrashed(listed: List<DriveFile>): Superseded = coroutineScope {
        val liveIds = listed.mapTo(hashSetOf()) { it.id }
        val permits = Semaphore(DriveFolders.PARALLEL_CHANGES)
        val chains = listed.filter { !it.isKeptBeside }.mapNotNull { it.supersededBy }.filter { it !in liveIds }.distinct().map { start ->
            async {
                val found = mutableListOf<Pair<String, String>>()
                var id = start
                repeat(SupersededChains.MAXIMUM_VERSIONS_FOLLOWED) {
                    if (id in liveIds) return@async found to null
                    val version = permits.withPermit { requests.get(id) } ?: return@async found to null
                    // A deletion's mark ends the chain, live or trashed: the listing may not show it live any more.
                    if (version.appProperties[DriveRequests.DELETED] != null) return@async found to id
                    if (!version.trashed) return@async found to null
                    val next = version.appProperties[DriveRequests.SUPERSEDED_BY] ?: return@async found to null
                    found += id to next
                    id = next
                }
                found to null
            }
        }.awaitAll()
        Superseded(trashed = chains.flatMap { it.first }.toMap(), deleted = chains.mapNotNullTo(hashSetOf()) { it.second })
    }

    /** What [supersededTrashed] found: the trashed versions, each with its replacement, and the deleted versions reached. */
    private class Superseded(
        val trashed: Map<String, String>,
        val deleted: Set<String>,
    )

    /**
     * Each repair made is recorded as this process's own write, so that its next listing, inside Drive's lag, does not
     * read the file it just trashed as live (and trash the newer version in its favour) or find a renamed one under its
     * old name. A file is trashed in favour of another only while that other one is live: a listing may show a version
     * that is in fact trashed as live, and trashing the live one for it would leave no version of the name standing.
     */
    private suspend fun repair(repairs: List<DriveRepair>, roles: Map<String, DriveRole>, found: DriveLibrary) = coroutineScope {
        val permits = Semaphore(DriveFolders.PARALLEL_CHANGES)
        repairs.map { repair -> async { permits.withPermit { repairOne(repair, roles[repair.id], found) } } }.awaitAll()
    }

    private suspend fun repairOne(repair: DriveRepair, role: DriveRole?, found: DriveLibrary) {
        try {
            when (repair) {
                is DriveRepair.Trash -> {
                    if (requests.get(repair.supersededBy)?.trashed != false) return
                    requests.update(id = repair.id, trashed = true, appProperties = mapOf(DriveRequests.SUPERSEDED_BY to repair.supersededBy))
                    if (role != null) trashed(role, repair.id)
                }
                is DriveRepair.TrashDeleted -> {
                    requests.update(id = repair.id, trashed = true)
                    if (role != null) trashed(role, repair.id)
                }
                is DriveRepair.Rename -> {
                    val renamed = requests.update(id = repair.id, name = repair.name)?.toDriveFile()
                    if (role != null && renamed != null) written(role, renamed)
                }
                is DriveRepair.Merge -> {
                    val merged = merger.merge(repair, parentId = found.target(DriveRole.Documents).id)
                    merged.written?.let { written(DriveRole.Documents, it) }
                    merged.trashed.forEach { trashed(DriveRole.Documents, it) }
                }
            }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            logger.log("Could not repair a Google Drive file (${repair::class.simpleName}): ${exception.message}")
        }
    }

    /**
     * One look at a role: its names, by their folded form, and, for the documents, the other live versions it kept apart
     * from each one listed, by the same key.
     */
    class RoleLook(
        val files: Map<String, DriveFile>,
        val apart: Map<String, List<String>>,
    )

    /** One look at the whole folder: per role, every name once, under the name a repair gives it. */
    class Listed(
        val library: DriveLibrary,
        val files: Map<DriveRole, List<DriveFile>>,
    )
}
